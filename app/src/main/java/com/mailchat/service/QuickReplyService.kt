package com.mailchat.service

import android.content.Context
import com.mailchat.R
import com.mailchat.data.model.Message
import com.mailchat.data.repository.AccountRepository
import com.mailchat.data.repository.ChatRepository
import com.mailchat.data.repository.MessageRepository
import com.mailchat.network.SmtpService
import com.mailchat.util.EmailGrouping
import com.mailchat.util.NotificationHelper
import com.mailchat.util.SettingsUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sends quick replies that originate from a notification action (Wear OS / Garmin notification
 * replies). The reply is sent in the background (no UI) using the same encryption + local-copy
 * logic as the normal send flow, so it appears in the chat and is threaded to the original mail.
 *
 * Replies to chats where replying is prohibited ("Antwortverbot": explicit no-reply setting,
 * a no-reply address, or a phishing email in the chat) are NOT sent — instead a pink sticky
 * note is left in the chat telling the user that the quick reply was not delivered.
 */
@Singleton
class QuickReplyService @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val smtpService: SmtpService,
    private val messageRepository: MessageRepository,
    private val chatRepository: ChatRepository,
    private val accountRepository: AccountRepository
) {

    /**
     * Sends [text] as a reply in the chat with [chatId]. Returns true if the reply was sent.
     * Returns false when the chat does not allow replies (a pink sticky note is left in the
     * chat instead) or the chat / account / recipients cannot be resolved.
     */
    suspend fun sendQuickReply(chatId: Long, text: String): Boolean = withContext(Dispatchers.IO) {
        val chat = chatRepository.getChatById(chatId)
        if (chat == null) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: chat $chatId not found — discarded")
            return@withContext false
        }
        val messages = messageRepository.getMessagesByChatSync(chatId)
        // "Antwortverbot": the chat does not allow replies — explicit no-reply setting, a
        // no-reply address, or a phishing email in the chat (same rule that hides the compose
        // area in the chat detail view). The reply is not sent; instead a pink sticky note is
        // left in the chat so the user sees that the quick reply was not delivered.
        val hasPhishing = messages.any { it.isIncoming && it.spamCategory == "phishing" }
        if (EmailGrouping.isNoReply(chat) || hasPhishing) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: replies prohibited for chat $chatId — pink note added")
            try {
                val noteText = appContext.getString(R.string.quick_reply_blocked_note, text)
                val note = Message(
                    chatId = chatId,
                    accountId = chat.accountId,
                    from = "Notizzettel",
                    subject = "",
                    body = noteText,
                    bodyFull = noteText,
                    timestamp = System.currentTimeMillis(),
                    isRead = false,
                    isIncoming = false,
                    isProcessed = true,
                    messageId = "sticky-${System.currentTimeMillis()}",
                    isStickyNote = true,
                    stickyNoteColor = com.mailchat.util.StickyNoteColors.PINK
                )
                messageRepository.insertMessage(note)
                // Mark the chat unread so the note shows a badge in the chat list. The note is an
                // outgoing message, so the unread badge would not appear on its own.
                chatRepository.updateChat(chat.copy(unreadCount = chat.unreadCount + 1))
            } catch (e: Exception) {
                com.mailchat.ai.AppLogger.log(appContext, "QuickReply: blocked-note save failed: ${e.message}")
            }
            NotificationHelper.cancelChatNotification(appContext, chatId)
            return@withContext false
        }
        val account = accountRepository.getAccountById(chat.accountId)
        if (account == null) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: account ${chat.accountId} not found — discarded")
            return@withContext false
        }
        // Recipients: 1:1 → the participant; group → all participants (reply-all).
        val recipients = if (EmailGrouping.isGroupKey(chat.participantEmail)) {
            chat.participantEmail.split(";").map { it.trim() }
                .filter { it.isNotBlank() && it.lowercase() != EmailGrouping.normalize(account.emailAddress) }
        } else {
            listOf(chat.participantEmail.trim()).filter { it.isNotBlank() }
        }
        if (recipients.isEmpty()) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: no recipients — discarded")
            return@withContext false
        }
        val to = recipients.joinToString(", ")
        // Threading: reply to the most recent incoming message.
        val latestIncoming = messages.lastOrNull { it.isIncoming }
        val extraHeaders = mutableMapOf<String, String>()
        if (latestIncoming != null && latestIncoming.messageId.isNotBlank()) {
            extraHeaders["In-Reply-To"] = latestIncoming.messageId
            extraHeaders["References"] = latestIncoming.messageId
        }
        // Subject: "Re: <original subject>" (avoid a double Re:); fall back to the chat name.
        val baseSubject = latestIncoming?.subject?.takeIf { it.isNotBlank() } ?: chat.participantName
        val subject = if (baseSubject.startsWith("Re:", ignoreCase = true) ||
            baseSubject.startsWith("Aw:", ignoreCase = true)
        ) baseSubject else "Re: $baseSubject"

        // Quick replies are fail-closed: no legacy or plaintext fallback.
        val encryptionMethod = SettingsUtils.getEncryptionMethod(appContext)
        val signOnly = SettingsUtils.isSignOnlyEnabled(appContext)
        if ((signOnly || encryptionMethod != SettingsUtils.ENCRYPTION_SMIME) &&
            !com.mailchat.crypto.OpenPgpKeyService.hasIdentity(appContext)
        ) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply skipped: no OpenPGP identity")
            return@withContext false
        }
        val pubKeys = if (signOnly || encryptionMethod == SettingsUtils.ENCRYPTION_SMIME) emptyList() else try {
            recipients.mapNotNull { com.mailchat.crypto.OpenPgpKeyService.currentPeerKey(appContext, it) }
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: key lookup failed: ${e.message}")
            return@withContext false
        }
        if (!signOnly && encryptionMethod != SettingsUtils.ENCRYPTION_SMIME &&
            (pubKeys.isEmpty() || pubKeys.size != recipients.size)
        ) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply skipped: not all recipients have verified OpenPGP keys")
            return@withContext false
        }
        var finalBody = text
        var finalSubject = subject
        var isEncryptedMsg = false
        try {
            if (signOnly) {
                val result = com.mailchat.crypto.EncryptionHelper.signOnlyIfRequested(
                    appContext, text, account.emailAddress
                ) ?: throw IllegalStateException("Sign-only was not prepared")
                finalBody = result.body
                extraHeaders.putAll(result.headers)
            } else if (encryptionMethod == SettingsUtils.ENCRYPTION_SMIME) {
                finalBody = com.mailchat.crypto.SmimeService.encryptForRecipients(
                    context = appContext,
                    account = account,
                    to = to,
                    subject = subject,
                    body = text,
                    extraHeaders = extraHeaders,
                    bodyFormat = com.mailchat.network.BodyFormat.PLAIN
                )
                extraHeaders["X-MailChat-Encryption"] = "S/MIME"
            } else {
                val keySig = SettingsUtils.getEncryptedKeySignatureText(appContext, account.emailAddress)
                val bodyToEncrypt = if (keySig.isNotBlank()) "$text\n\n$keySig" else text
                finalBody = if (pubKeys.size > 1) {
                    com.mailchat.crypto.OpenPgpKeyService.signAndEncryptForRecipients(
                        appContext, bodyToEncrypt, pubKeys, account.emailAddress
                    )
                } else {
                    com.mailchat.crypto.OpenPgpKeyService.signAndEncryptForRecipient(
                        appContext, bodyToEncrypt, pubKeys.first(), account.emailAddress
                    )
                }
                extraHeaders["X-MailChat-Encryption"] = "OpenPGP"
                if (com.mailchat.crypto.OpenPgpKeyService.isEncryptSubjectEnabled(appContext)) {
                    finalSubject = com.mailchat.crypto.OpenPgpKeyService.encryptSubject(appContext, subject, pubKeys)
                        ?: throw IllegalStateException("Subject encryption failed")
                }
            }
            if (!signOnly) isEncryptedMsg = true
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: encryption failed: ${e.message}")
            return@withContext false
        }

        return@withContext try {
            val sentMessageId = smtpService.sendEmail(
                account = account,
                to = to,
                subject = finalSubject,
                body = finalBody,
                attachments = emptyList(),
                extraHeaders = extraHeaders,
                bodyFormat = if (isEncryptedMsg || signOnly) com.mailchat.network.BodyFormat.PLAIN
                    else com.mailchat.network.BodyFormat.PLAIN_AS_HTML
            )
            // Store the reply locally so it shows up in the chat (the quick reply is sent
            // directly via SMTP and would otherwise be invisible to the user).
            try {
                val sentMsg = Message(
                    chatId = chatId,
                    accountId = account.id,
                    from = account.emailAddress,
                    subject = finalSubject,
                    body = text,
                    bodyFull = text,
                    timestamp = System.currentTimeMillis(),
                    isRead = true,
                    isIncoming = false,
                    messageId = sentMessageId,
                    isEncrypted = isEncryptedMsg
                )
                messageRepository.insertMessage(sentMsg)
                chatRepository.updateChat(
                    chat.copy(
                        lastMessageTimestamp = System.currentTimeMillis(),
                        lastMessageBody = text,
                        lastMessageSubject = subject
                    )
                )
            } catch (e: Exception) {
                com.mailchat.ai.AppLogger.log(appContext, "QuickReply: local save failed: ${e.message}")
            }
            // The reply was sent — dismiss the notification it originated from.
            NotificationHelper.cancelChatNotification(appContext, chatId)
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: sent to $to (encrypted=$isEncryptedMsg)")
            true
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(appContext, "QuickReply: send failed: ${e.message}")
            false
        }
    }
}