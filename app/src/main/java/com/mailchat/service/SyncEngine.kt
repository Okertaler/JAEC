package com.mailchat.service

import android.content.Context
import com.mailchat.data.model.Chat
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.repository.AccountRepository
import com.mailchat.data.repository.ChatRepository
import com.mailchat.data.repository.MessageRepository
import com.mailchat.network.FetchedMessage
import com.mailchat.network.ImapService
import com.mailchat.util.EmailGrouping
import com.mailchat.util.NotificationHelper
import com.mailchat.util.SettingsUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Shared sync engine used by both the periodic [SyncWorker] and the IMAP push service.
 *
 * The push service runs the sync directly (instead of via WorkManager) because WorkManager jobs
 * are not reliably executed in the background (Doze / battery optimizations can defer them). The
 * push service is a foreground service holding a wake lock, so it can fetch and store incoming
 * mail reliably regardless of which screen is visible or whether the app is in the background.
 */
@Singleton
class SyncEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imapService: ImapService,
    private val accountRepository: AccountRepository,
    private val chatRepository: ChatRepository,
    private val messageRepository: MessageRepository,
    private val autoReplyService: AutoReplyService,
    private val pollProcessor: PollProcessor
) {

    // Background scope for the inbox write-back (must not block the sync loop).
    private val writeBackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    data class SyncResult(
        val errorDetails: List<String>,
        val totalAccounts: Int,
        val failedAccounts: Int
    )

    /**
     * Fetch and process new (and sent) messages for all accounts.
     *
     * @return the error details plus account/failure counts (used by the worker to decide on retry).
     */
    suspend fun syncAll(): SyncResult {
        // One-time cleanup: rating system emails stored by an earlier app version are invisible
        // in the app now — remove them (and their chats if they become empty). A no-op once done.
        try {
            for (stored in messageRepository.getRatingEmails()) {
                removeStoredRatingEmail(stored)
            }
        } catch (e: Exception) {
            android.util.Log.w("MailchatSync", "rating email batch cleanup failed", e)
        }
        val accounts = accountRepository.getAllAccounts().first()
        if (accounts.isEmpty()) return SyncResult(emptyList(), 0, 0)
        val periodDays = SettingsUtils.getSyncPeriodDays(context)
        val periodStart = System.currentTimeMillis() - periodDays * 24L * 60L * 60L * 1000L
        val errorDetails = mutableListOf<String>()
        var failures = 0
        // Collect all NEW incoming emails of this sync run and post a single notification (or a
        // summary with a count) at the end, instead of one notification per email.
        val newEmails = mutableListOf<NotificationHelper.NewEmailInfo>()
        for (account in accounts) {
            try {
                val incoming = imapService.fetchNewMessages(account, periodStart)
                errorDetails.addAll(incoming.errors.map { "${account.emailAddress} $it" })
                for (fetchedMsg in incoming.messages) {
                    processFetchedMessage(account, fetchedMsg)?.let { newEmails.add(it) }
                }
                val sent = imapService.fetchSentMessages(account, periodStart)
                errorDetails.addAll(sent.errors.map { "${account.emailAddress} $it" })
                for (fetchedMsg in sent.messages) {
                    processFetchedMessage(account, fetchedMsg)?.let { newEmails.add(it) }
                }
                accountRepository.updateAccount(
                    account.copy(lastSyncTimestamp = System.currentTimeMillis())
                )
            } catch (e: Exception) {
                failures++
                errorDetails.add("${account.emailAddress}: ${e.message}")
            }
        }
        // One notification (or a summary with the count) for everything fetched in this run.
        NotificationHelper.postNewEmailNotifications(context, newEmails)
        // Refresh the home-screen widget once (instead of per email) so it shows the new emails.
        if (newEmails.isNotEmpty()) {
            try {
                com.mailchat.widget.MailWidgetProvider.refreshAll(context)
            } catch (_: Exception) {
            }
        }
        return SyncResult(errorDetails, accounts.size, failures)
    }

    /**
     * Store a single fetched message: dedupe, create/update the chat, insert the message and its
     * attachments and run the AI auto-processing. Returns a [NotificationHelper.NewEmailInfo]
     * when a NEW incoming email was inserted (so the caller can batch the notifications and post
     * a single one — or a summary with a count — at the end of the sync), or null otherwise.
     */
    suspend fun processFetchedMessage(
        account: EmailAccount,
        fetchedMsg: FetchedMessage
    ): NotificationHelper.NewEmailInfo? {
        if (ReadReceiptProcessor.process(context, messageRepository, fetchedMsg)) return null
        // Rating system emails (sent by this app to the chat partner) are not stored in the app:
        // no chat, no message, no notification, no AI processing and no auto-reply. They stay in
        // the mailbox and can be read in a regular email client (e.g. Thunderbird). Instead of
        // only skipping them, the rating they carry is applied to the local message it references
        // (so the recipient sees the sender's smiley). A rating email that an earlier app version
        // already stored is removed here (one-time cleanup), including the chat if it becomes empty.
        if (fetchedMsg.isRatingEmail) {
            applyRatingFromEmail(fetchedMsg)
            val msgId = fetchedMsg.message.messageId
            if (msgId.isNotBlank()) {
                messageRepository.findByMessageId(msgId)?.let { removeStoredRatingEmail(it) }
            }
            com.mailchat.ai.AppLogger.log(
                context,
                "Rating email skipped (invisible in app): ${fetchedMsg.message.subject.take(60)}"
            )
            return null
        }
        val msgId = fetchedMsg.message.messageId
        if (msgId.isNotBlank() && messageRepository.countByMessageId(msgId) > 0) return null
        val participants = fetchedMsg.participants
        val isGroup = participants.size > 2
        val chatEmail = if (isGroup) participants.sorted().joinToString(";") else fetchedMsg.participantEmail
        val chatName = if (isGroup) {
            EmailGrouping.groupDisplayName(participants)
        } else {
            EmailGrouping.displayName(
                fetchedMsg.message.from.substringBefore('@'),
                fetchedMsg.participantEmail
            )
        }
        val existing = chatRepository.findByEmailOrAlias(chatEmail, account.id)
        val chat = if (existing != null) {
            // Only update the "last message" fields when this message is newer than the current
            // last one, so the chat overview always shows the NEWEST message's subject — regardless
            // of the order in which the IMAP server returns the messages.
            val isNewer = fetchedMsg.message.timestamp >= existing.lastMessageTimestamp
            val updated = existing.copy(
                lastMessageTimestamp = if (isNewer) fetchedMsg.message.timestamp else existing.lastMessageTimestamp,
                lastMessageBody = if (isNewer) fetchedMsg.message.body else existing.lastMessageBody,
                lastMessageSubject = if (isNewer) fetchedMsg.message.subject else existing.lastMessageSubject,
                unreadCount = if (fetchedMsg.isIncoming) existing.unreadCount + 1 else existing.unreadCount,
                backgroundImageUri = existing.backgroundImageUri ?: fetchedMsg.firstImageUri
            )
            chatRepository.updateChat(updated)
            updated
        } else {
            val newChat = Chat(
                participantEmail = chatEmail,
                participantName = chatName,
                accountId = account.id,
                lastMessageTimestamp = fetchedMsg.message.timestamp,
                lastMessageBody = fetchedMsg.message.body,
                lastMessageSubject = fetchedMsg.message.subject,
                unreadCount = if (fetchedMsg.isIncoming) 1 else 0,
                backgroundImageUri = fetchedMsg.firstImageUri
            )
            val id = chatRepository.insertChat(newChat)
            newChat.copy(id = id)
        }
        if (msgId.isBlank()) {
            val dupCount = messageRepository.countByFromSubjectTimestamp(
                chat.id,
                fetchedMsg.message.from,
                fetchedMsg.message.subject,
                fetchedMsg.message.timestamp
            )
            if (dupCount > 0) return null
        }
        // Deduplication against direct connection (P2P): when the same message already arrived
        // via a direct connection within the last 60 seconds (same sender, same body, P2P copy
        // has a blank Message-ID), skip the email version — the P2P copy is already displayed
        // and arrived faster. This is what makes direct connection work over the internet too:
        // the email copy is the guaranteed transport, the P2P copy the fast one, and only one
        // of them is shown.
        if (fetchedMsg.isIncoming) {
            val cutoff = System.currentTimeMillis() - 60_000
            val normalizedFrom = EmailGrouping.normalize(fetchedMsg.message.from)
            val normalizedBody = fetchedMsg.message.body.trim()
            val hasP2PCopy = messageRepository.getMessagesByChatSync(chat.id).any { recent ->
                recent.timestamp >= cutoff &&
                recent.isIncoming &&
                recent.messageId.isBlank() &&
                EmailGrouping.normalize(recent.from) == normalizedFrom &&
                recent.body.trim() == normalizedBody
            }
            if (hasP2PCopy) {
                com.mailchat.ai.AppLogger.log(
                    context,
                    "Email duplicate of direct connection message, skipping: ${fetchedMsg.message.subject.take(40)}"
                )
                return null
            }
        }
        // Phishing blacklist: a blacklisted sender is marked as phishing immediately (persists
        // in SharedPreferences, survives chat deletion).
        val blacklisted = fetchedMsg.isIncoming &&
            SettingsUtils.isPhishingBlacklisted(context, fetchedMsg.message.from)
        var message = fetchedMsg.message.copy(
            chatId = chat.id,
            accountId = account.id,
            isSpam = if (blacklisted) true else fetchedMsg.message.isSpam,
            spamCategory = if (blacklisted) "phishing" else fetchedMsg.message.spamCategory
        )
        val dbMessageId = messageRepository.insertMessage(message)
        for (attachment in fetchedMsg.attachments) {
            messageRepository.insertAttachment(attachment.copy(messageId = dbMessageId))
        }
        // Polls (Umfragen): detect a poll or a poll answer and record it (works for incoming and
        // outgoing mail, so the creator's sent poll is registered too). Poll answers are
        // suppressed in the chat, so they must not trigger a notification either.
        var isPollAnswerMsg = false
        var isPollMsg = false
        try {
            val processed = pollProcessor.processMessageForPolls(message.copy(id = dbMessageId), chat)
            isPollAnswerMsg = processed.isPollAnswer
            isPollMsg = processed.pollId.isNotBlank()
        } catch (e: Exception) {
            android.util.Log.w("MailchatSync", "poll processing failed", e)
        }
        if (fetchedMsg.isIncoming) {
            val previousTranscription = message.transcription
            message = VoiceTranscriptionService.process(context, message, fetchedMsg.attachments)
            if (message.transcription != previousTranscription) messageRepository.updateMessage(message)
            // Polls (and poll answers) get no AI tagging/spam detection — at most the
            // encryption symbol is shown (driven by isEncrypted, not by the AI).
            if (SettingsUtils.getAiEnabled(context) && SettingsUtils.getAiAutoProcess(context) && !isPollMsg) {
                try {
                    com.mailchat.util.AiEngine.configureAndInitialize(context)
                    val updatedMsg = com.mailchat.util.AiMessageProcessor.processMessage(context, message)
                    message = updatedMsg.copy(id = dbMessageId)
                    messageRepository.updateMessage(message)
                } catch (e: Exception) {
                    android.util.Log.w("MailchatSync", "ai auto-process failed", e)
                }
            }
            // Automatically create a display name (Klarnamen) for a new sender (controlled by a
            // separate switch, so it also runs when auto-summarize is off).
            if (SettingsUtils.getAiEnabled(context) && SettingsUtils.getAiAutoRealNames(context) &&
                chat.participantName == chat.participantEmail
            ) {
                writeBackScope.launch {
                    try {
                        com.mailchat.util.AiEngine.configureAndInitialize(context)
                        com.mailchat.util.AiMessageProcessor.ensureDisplayName(chat) { updated ->
                            chatRepository.updateChat(updated)
                        }
                    } catch (e: Exception) {
                        android.util.Log.w("MailchatSync", "auto real-name failed", e)
                    }
                }
            }
            // Automatic "Wo bist Du?" reply + away auto-reply for selected contacts
            // (see AutoReplyService).
            try {
                autoReplyService.maybeAutoReply(account, message.copy(id = dbMessageId))
                autoReplyService.maybeAwayAutoReply(account, message.copy(id = dbMessageId))
            } catch (e: Exception) {
                android.util.Log.w("MailchatSync", "auto-reply failed", e)
            }
            // Decrypted copy in the inbox: replace the encrypted incoming message on the
            // server with its decrypted version (same Message-ID, date and headers). Runs in
            // the background so the sync loop is not blocked; the replacement is a no-op if
            // the server copy is no longer encrypted (e.g. already written back).
            if (fetchedMsg.message.isEncrypted &&
                com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackInboxEnabled(context)
            ) {
                val acc = account
                val mid = msgId
                writeBackScope.launch {
                    for (attempt in 1..3) {
                        val ok = runCatching { imapService.replaceInboxMessageWithDecrypted(acc, mid) }
                            .getOrDefault(false)
                        if (ok) break
                        kotlinx.coroutines.delay(10000)
                    }
                }
            }
        }
        // Return the new-email info so the caller can batch the notification (and the widget
        // refresh) at the end of the sync instead of doing it per email. Poll answers are
        // suppressed in the chat → no notification for them.
        return if (fetchedMsg.isIncoming && !isPollAnswerMsg) {
            NotificationHelper.NewEmailInfo(
                chatId = chat.id,
                sender = fetchedMsg.message.from,
                subject = fetchedMsg.message.subject,
                preview = com.mailchat.util.EmailStatusText.preview(context, message),
                timestamp = fetchedMsg.message.timestamp
            )
        } else null
    }

    /**
     * Applies the rating carried by a rating system email to the local message it references
     * (matched by Message-ID from the X-MailChat-Rating-Ref header). The smiley index (from the
     * X-MailChat-Rating-Value header) is mapped back through [com.mailchat.util.EmailRating.ALL].
     * Does nothing when the headers are missing/garbled or the referenced message is not stored.
     */
    internal suspend fun applyRatingFromEmail(fetchedMsg: FetchedMessage) {
        val ref = fetchedMsg.ratingRef
        val idx = fetchedMsg.ratingValue.toIntOrNull()
        if (idx == null || ref.isBlank() || idx !in com.mailchat.util.EmailRating.ALL.indices) {
            com.mailchat.ai.AppLogger.log(
                context,
                "Rating email ignored (bad headers: ref='${ref.take(30)}', value='${fetchedMsg.ratingValue}')"
            )
            return
        }
        try {
            val target = messageRepository.findByMessageId(ref)
            if (target == null) {
                // Most common silent failure: the referenced message is not stored locally (e.g. it
                // was sent while offline and never got its real Message-ID, or it was deleted).
                com.mailchat.ai.AppLogger.log(
                    context,
                    "Rating email: no local message for ref='${ref.take(40)}'"
                )
                return
            }
            val rating = com.mailchat.util.EmailRating.ALL[idx]
            messageRepository.updateMessage(target.copy(rating = rating))
            // Store the rating as a per-rater row (group chats: several people can rate the same
            // message). The rater's address comes from X-MailChat-Rating-From; when missing
            // (older app version) the row gets an empty rater ("unknown").
            val rater = fetchedMsg.ratingFrom.trim()
            messageRepository.upsertMessageRating(
                messageId = ref,
                raterEmail = rater,
                raterName = "",
                rating = rating,
                timestamp = System.currentTimeMillis()
            )
            if (rater.isNotBlank()) {
                // Drop the legacy placeholder row (rater unknown) for this message now that a
                // real rater is known, so the rating is not shown twice.
                messageRepository.deleteUnknownRaterForMessage(ref)
            }
            com.mailchat.ai.AppLogger.log(
                context,
                "Rating $rating applied to '${target.subject.take(40)}' (ref=$ref, rater=${rater.ifBlank { "unknown" }})"
            )
        } catch (e: Exception) {
            android.util.Log.w("MailchatSync", "applying rating from email failed", e)
        }
    }

    /**
     * Removes a stored rating system email (invisible in the app), including its attachments and
     * embedding. When the chat has no other messages left, the chat itself is removed; otherwise,
     * if the removed message was the chat's newest one, the chat preview is pointed at the new
     * last message.
     */
    private suspend fun removeStoredRatingEmail(stored: com.mailchat.data.model.Message) {
        try {
            messageRepository.deleteAttachmentsByMessage(stored.id)
            messageRepository.deleteEmbeddingForMessage(stored.id)
            messageRepository.deleteMessage(stored)
            val chat = chatRepository.getChatById(stored.chatId) ?: return
            val remaining = messageRepository.getMessagesByChatSync(stored.chatId)
            if (remaining.isEmpty()) {
                chatRepository.deleteChat(chat)
            } else if (chat.lastMessageTimestamp == stored.timestamp) {
                val newLast = remaining.maxByOrNull { it.timestamp } ?: return
                chatRepository.updateChat(
                    chat.copy(
                        lastMessageTimestamp = newLast.timestamp,
                        lastMessageBody = newLast.body,
                        lastMessageSubject = newLast.subject
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.w("MailchatSync", "rating email cleanup failed", e)
        }
    }

}
