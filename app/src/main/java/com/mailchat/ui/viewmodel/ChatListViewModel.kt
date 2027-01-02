package com.mailchat.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mailchat.data.model.Attachment
import com.mailchat.data.model.Chat
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.model.Message
import com.mailchat.data.repository.AccountRepository
import com.mailchat.data.repository.ChatRepository
import com.mailchat.data.repository.MessageRepository
import com.mailchat.network.ImapConnectionException
import com.mailchat.network.ImapService
import com.mailchat.network.SmtpService
import com.mailchat.service.Contact
import com.mailchat.service.ContactService
import com.mailchat.util.EmailGrouping
import com.mailchat.util.NotificationHelper
import com.mailchat.util.SettingsUtils
import com.mailchat.util.sanitizeFileName
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Progress of the current email download: [current] of [total] emails loaded. */
data class SyncProgress(
    val current: Int,
    val total: Int
)

/** Progress of a sequential mail-merge send. */
data class MailMergeProgress(
    val completed: Int,
    val total: Int
)

/**
 * Result of a business-card scan: the data the AI read from the card plus [photo] — the cropped
 * person-photo/logo of the card (or the full card image as a fallback) that should become the
 * contact photo. Shown in the overview's "scan business card" dialog.
 */
data class BusinessCardScan(
    val data: com.mailchat.ai.GeminiService.BusinessCardData,
    val photo: android.graphics.Bitmap?
)

data class ChatListUiState(
    val chats: List<Chat> = emptyList(),
    val hiddenChats: List<Chat> = emptyList(),
    val importantChats: List<Chat> = emptyList(),
    val accounts: List<EmailAccount> = emptyList(),
    val isSyncing: Boolean = false,
    /** Non-null while emails are being downloaded/processed; drives the "x of y" progress bar. */
    val syncProgress: SyncProgress? = null,
    val error: String? = null,
    val selectionMode: Boolean = false,
    val selectedChatIds: Set<Long> = emptySet(),
    val contacts: List<Contact> = emptyList(),
    val isSendingNewEmail: Boolean = false,
    val newEmailError: String? = null,
    val encryptionErrorDialog: String? = null,
    val isMailMergeSending: Boolean = false,
    val mailMergeProgress: MailMergeProgress? = null,
    val mailMergeError: String? = null,
    /** One-shot: the id of a chat that was just created/opened via the "+" button. The screen
     *  navigates to it and then clears it via [ChatListViewModel.clearCreatedChatId]. */
    val createdChatId: Long? = null,
    val messageCounts: Map<Long, Int> = emptyMap(),
    val todoCounts: Map<Long, Int> = emptyMap(),
    val processedCounts: Map<Long, Int> = emptyMap(),
    /** Sticky-note counts per chat and per color key (for the color filter). */
    val stickyNoteColorCounts: Map<Long, Map<String, Int>> = emptyMap(),
    val contactPhotos: Map<String, String?> = emptyMap(),
    val contactNames: Map<String, String> = emptyMap(),
    val aiSummarizedChatIds: Set<Long> = emptySet(),
    val isAiProcessing: Boolean = false,
    val spamCategories: Map<Long, String> = emptyMap(),
    val spamProbabilities: Map<Long, Int> = emptyMap(),
    val chatCustomTags: Map<Long, String> = emptyMap(),
    /** Offline mode: false when the device has no internet connection. */
    val isOnline: Boolean = true,
    /** Offline mode: number of emails queued in the outbox (waiting to be sent). */
    val outboxCount: Int = 0,
    /** Business-card scan: true while the AI reads the picked photo (drives the loading dialog). */
    val isScanningBusinessCard: Boolean = false,
    /** Business-card scan: the extracted data + contact photo, shown in the result dialog. */
    val businessCardScan: BusinessCardScan? = null,
    /** One-shot: lookup URI of a contact that was just created from a business-card scan. The
     *  screen opens it in the system contacts app and then clears it via
     *  [ChatListViewModel.clearContactUriToOpen]. */
    val contactUriToOpen: String? = null
)

@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val accountRepository: AccountRepository,
    private val messageRepository: MessageRepository,
    private val imapService: ImapService,
    private val smtpService: SmtpService,
    private val contactService: ContactService,
    private val syncStateDao: com.mailchat.data.dao.SyncStateDao,
    private val autoReplyService: com.mailchat.service.AutoReplyService,
    private val pollProcessor: com.mailchat.service.PollProcessor,
    private val syncEngine: com.mailchat.service.SyncEngine,
    private val outboxDao: com.mailchat.data.dao.OutboxDao,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatListUiState())
    val uiState: StateFlow<ChatListUiState> = _uiState.asStateFlow()

    private data class NewEmailParams(
        val to: String,
        val subject: String,
        val body: String,
        val groupName: String,
        val accountId: Long,
        val attachments: List<File> = emptyList(),
        val cc: String = "",
        val bcc: String = ""
    )

    private var lastNewEmailParams: NewEmailParams? = null

    private data class MailMergeParams(
        val chatIds: List<Long>,
        val subject: String,
        val body: String,
        val attachments: List<File>,
        val onComplete: (Int, String?) -> Unit
    )

    private var pendingMailMerge: MailMergeParams? = null

    // Job of the running AI batch processing (so the "AI in use" banner can stop it).
    private var aiProcessingJob: kotlinx.coroutines.Job? = null

    /** Stops the running AI batch processing (if any) and hides the "AI in use" banner. */
    fun stopAiProcessing() {
        aiProcessingJob?.cancel()
        aiProcessingJob = null
        _uiState.update { it.copy(isAiProcessing = false) }
    }

    /** (Re)loads contact photos and names for the given chats into the UI state. */
    private suspend fun refreshContactPhotos(chats: List<Chat>) {
        if (chats.isEmpty()) return
        val emails = chats.map { it.participantEmail }
        val photos = contactService.getPhotoUrisByEmails(emails).toMutableMap()
        if (chats.any { it.participantEmail == "florescu@web.de" }) {
            photos["florescu@web.de"] = "android.resource://${appContext.packageName}/drawable/ic_launcher_foreground"
        }
        val names = contactService.getNamesByEmails(emails)
        _uiState.update { it.copy(contactPhotos = photos, contactNames = names) }
    }

    init {
        viewModelScope.launch { repairAttachmentPaths() }
        viewModelScope.launch { cleanupNoReplyNamePrefix() }
        viewModelScope.launch { repairChatPreviews() }
        viewModelScope.launch { migrateTagNames() }
        // Offline mode: track connectivity and the outbox size for the offline banner.
        viewModelScope.launch {
            com.mailchat.util.NetworkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            outboxDao.count().collect { count ->
                _uiState.update { it.copy(outboxCount = count) }
            }
        }
        viewModelScope.launch {
            accountRepository.getAllAccounts().collectLatest { accounts ->
                _uiState.update { it.copy(accounts = accounts) }
            }
        }
        viewModelScope.launch {
            chatRepository.getAllChatsWithCount().collectLatest { items ->
                val chats = items.map { it.chat }
                _uiState.update {
                    it.copy(
                        chats = chats,
                        messageCounts = items.associate { it.chat.id to it.messageCount },
                        todoCounts = items.filter { i -> i.todoCount > 0 }.associate { it.chat.id to it.todoCount },
                        processedCounts = items.filter { i -> i.processedCount > 0 }.associate { it.chat.id to it.processedCount }
                    )
                }
                refreshContactPhotos(chats)
            }
        }
        // Reload avatars whenever a contact photo is replaced elsewhere (e.g. from the chat
        // detail screen). A photo swap does not change the chat rows, so the Room flow above
        // would not refresh the list on its own.
        viewModelScope.launch {
            contactService.photoVersion.collect {
                refreshContactPhotos(_uiState.value.chats)
            }
        }
        viewModelScope.launch {
            chatRepository.getHiddenChats().collectLatest { hidden ->
                _uiState.update { it.copy(hiddenChats = hidden) }
            }
        }
        viewModelScope.launch {
            chatRepository.getStickyNoteColorCounts().collectLatest { rows ->
                val byChat = rows
                    .groupBy({ it.chatId }, { it.color to it.count })
                    .mapValues { entry -> entry.value.toMap() }
                _uiState.update { it.copy(stickyNoteColorCounts = byChat) }
            }
        }
        viewModelScope.launch {
            chatRepository.getImportantChats().collectLatest { important ->
                _uiState.update { it.copy(importantChats = important) }
            }
        }
        viewModelScope.launch {
            messageRepository.getSpamCategories().collectLatest { cats ->
                _uiState.update { it.copy(spamCategories = cats) }
            }
        }
        viewModelScope.launch {
            messageRepository.getCustomTags().collectLatest { tags ->
                _uiState.update { it.copy(chatCustomTags = tags) }
            }
        }
        com.mailchat.service.SyncWorker.schedule(
            appContext,
            SettingsUtils.getSyncIntervalMinutes(appContext)
        )
    }



    fun loadAiSummaries() {
        viewModelScope.launch {
            val summarizedIds = messageRepository.getChatIdsWithSummary().toSet()
            android.util.Log.d("MailchatAI", "loadAiSummaries: ${summarizedIds.size} chats with summaries")
            _uiState.update { it.copy(aiSummarizedChatIds = summarizedIds) }
        }
    }

    fun processAllWithAi() {
        if (!SettingsUtils.getAiEnabled(appContext)) {
            _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_not_enabled)) }
            return
        }
        aiProcessingJob = viewModelScope.launch {
            _uiState.update { it.copy(isAiProcessing = true) }
            var processed = 0
            var failed = 0
            var firstError = ""
            try {
                val initOk = com.mailchat.util.AiEngine.configureAndInitialize(appContext)
                if (!initOk) {
                    val state = com.mailchat.ai.GeminiService.downloadState.value
                    _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_init_failed, state.toString())) }
                    _uiState.update { it.copy(isAiProcessing = false) }
                    return@launch
                }
                val chats = chatRepository.getAllChats().first()
                for (chat in chats) {
                    if (coroutineContext[kotlinx.coroutines.Job]?.isActive == false) return@launch
                    val messages = messageRepository.getMessagesByChatSync(chat.id)
                    for (message in messages) {
                        if (message.bodyFull.isBlank()) continue
                        // Polls (and poll answers) get no AI tagging/spam detection.
                        if (message.pollId.isNotBlank()) continue
                        // Already AI-processed (has a summary or custom tag) — skip to save
                        // time/tokens; re-running the AI would produce the same result.
                        if (message.summary.isNotBlank() || message.customTag.isNotBlank()) continue
                        try {
                            messageRepository.updateMessage(
                                com.mailchat.util.AiMessageProcessor.processMessage(appContext, message)
                            )
                            processed++
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failed++
                            if (firstError.isBlank()) firstError = e.message ?: "unknown"
                        }
                    }
                }
                loadAiSummaries()
                val msg = if (failed > 0) appContext.getString(com.mailchat.R.string.ai_batch_result, processed, failed, firstError)
                else appContext.getString(com.mailchat.R.string.ai_batch_done, processed)
                _uiState.update { it.copy(error = msg) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Stopped by the user — no error message.
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_summary_error, e.message ?: "")) }
            }
            _uiState.update { it.copy(isAiProcessing = false) }
        }
    }

    fun syncAll() {
        // Prevent re-entrant syncs (e.g. pull-to-refresh while a sync is already running).
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, error = null, syncProgress = null) }
            val accounts = accountRepository.getAllAccounts().first()
            val periodDays = SettingsUtils.getSyncPeriodDays(appContext)
            val periodStart = System.currentTimeMillis() - periodDays * 24L * 60L * 60L * 1000L
            val syncErrors = mutableListOf<String>()
            var newIncomingCount = 0
            for (account in accounts) {
                try {
                    val since = periodStart
                    // Download phase: ImapService reports per-folder progress (parsed / total).
                    val onFetchProgress: (Int, Int) -> Unit = { loaded, total ->
                        _uiState.update { it.copy(syncProgress = SyncProgress(loaded, total)) }
                    }
                    val incoming = imapService.fetchNewMessages(account, since, onProgress = onFetchProgress)
                    syncErrors.addAll(incoming.errors.map { "${account.emailAddress} $it" })
                    // Processing phase (decrypt + insert): total is now known.
                    val incomingTotal = incoming.messages.size
                    incoming.messages.forEachIndexed { idx, fetchedMsg ->
                        // No per-email notification during a bulk sync — the imported count is
                        // shown in the UI at the end instead (the user is looking at the app).
                        processFetchedMessage(account, fetchedMsg)?.let { newIncomingCount++ }
                        _uiState.update { it.copy(syncProgress = SyncProgress(idx + 1, incomingTotal)) }
                    }
                    val sent = imapService.fetchSentMessages(account, since, onProgress = onFetchProgress)
                    syncErrors.addAll(sent.errors.map { "${account.emailAddress} $it" })
                    val sentTotal = sent.messages.size
                    sent.messages.forEachIndexed { idx, fetchedMsg ->
                        processFetchedMessage(account, fetchedMsg)
                        _uiState.update { it.copy(syncProgress = SyncProgress(idx + 1, sentTotal)) }
                    }
                    accountRepository.updateAccount(
                        account.copy(lastSyncTimestamp = System.currentTimeMillis())
                    )
                } catch (e: ImapConnectionException) {
                    syncErrors.add("${account.emailAddress}: ${e.message}")
                }
            }
            // Refresh the widget once (instead of per email) so it reflects the new emails.
            try {
                com.mailchat.widget.MailWidgetProvider.refreshAll(appContext)
            } catch (_: Exception) {
            }
            _uiState.update { state ->
                state.copy(
                    isSyncing = false,
                    syncProgress = null,
                    error = when {
                        syncErrors.isNotEmpty() -> syncErrors.take(2).joinToString("; ").take(300)
                        newIncomingCount > 0 -> appContext.getString(com.mailchat.R.string.sync_imported_count, newIncomingCount)
                        else -> null
                    }
                )
            }
        }
    }

    /** Resolves a sender key without accidentally trusting our own key for an unknown sender. */
    private fun senderPublicKey(
        fetchedMsg: com.mailchat.network.FetchedMessage,
        allowKeyserver: Boolean = false
    ): String? {
        val ownSender = !fetchedMsg.isIncoming ||
            com.mailchat.crypto.OpenPgpKeyService.hasIdentityForAccount(
                appContext, fetchedMsg.message.from
            )
        val ownKey = if (ownSender) {
            com.mailchat.crypto.OpenPgpKeyService
                .getPublicKeyArmoredForAccount(appContext, fetchedMsg.message.from)
                .takeIf { it.isNotBlank() }
                ?: com.mailchat.crypto.OpenPgpKeyService.getPublicKeyArmored(appContext)
                    .takeIf {
                        it.isNotBlank() &&
                            com.mailchat.crypto.OpenPgpKeyService.getSecretKeyArmored(appContext).isNotBlank()
                    }
        } else {
            null
        }
        return com.mailchat.crypto.OpenPgpKeyService
            .getPeer(appContext, fetchedMsg.message.from)?.publicKeyArmored
            ?: ownKey
            ?: if (allowKeyserver && fetchedMsg.isIncoming) {
                com.mailchat.crypto.OpenPgpKeyService.fetchKeyByEmail(
                    fetchedMsg.message.from, 5000, 8000
                )
            } else {
                null
            }
    }

    /**
     * Processes a single fetched message (dedupe, decrypt, insert). Returns a
     * [NotificationHelper.NewEmailInfo] when a NEW incoming email was inserted (so the caller can
     * batch the notifications and post a single one — or a summary with a count — at the end of
     * the sync), or null otherwise. No per-email notification or widget refresh happens here
     * anymore; the caller does both once at the end.
     */
    private suspend fun processFetchedMessage(
        account: EmailAccount,
        fetchedMsg: com.mailchat.network.FetchedMessage
    ): NotificationHelper.NewEmailInfo? {
        if (com.mailchat.service.ReadReceiptProcessor.process(appContext, messageRepository, fetchedMsg)) return null
        // Rating system emails are invisible in the app, but the rating they carry must still be
        // applied to the referenced local message — same as the background SyncEngine path. Without
        // this, a rating fetched during a foreground sync was silently dropped.
        if (fetchedMsg.isRatingEmail) {
            syncEngine.applyRatingFromEmail(fetchedMsg)
            return null
        }
        val msgId = fetchedMsg.message.messageId
        if (msgId.isNotBlank()) {
            if (messageRepository.countByMessageId(msgId) > 0) return null
            if (SettingsUtils.getDeletedMessageIds(appContext).contains(msgId)) return null
        }
        val chat = getOrCreateChat(fetchedMsg.participantEmail, account, fetchedMsg)
        if (msgId.isBlank()) {
            val dupCount = messageRepository.countByFromSubjectTimestamp(
                chat.id,
                fetchedMsg.message.from,
                fetchedMsg.message.subject,
                fetchedMsg.message.timestamp
            )
            if (dupCount > 0) return null
        }
        var msgBody = fetchedMsg.message.body
        var msgBodyFull = fetchedMsg.message.bodyFull
        var msgSubject = fetchedMsg.message.subject
        // Preserve the encryption flag computed by the primary fetch path (including S/MIME).
        var isEncryptedMsg = fetchedMsg.message.isEncrypted
        // Preserve the signature status computed by the primary fetch path (ImapService); it is
        // only recomputed here if this fallback still has to decrypt the body.
        var signatureStatus = fetchedMsg.message.signatureStatus
        val sourceBody = msgBodyFull.ifBlank { msgBody }
        // Decrypt an encrypted subject ("ENC:...") so the chat shows the plaintext subject.
        if (
            msgSubject.startsWith(com.mailchat.crypto.OpenPgpKeyService.SUBJECT_ENC_PREFIX) &&
            com.mailchat.crypto.OpenPgpKeyService.hasIdentity(appContext)
        ) {
            try {
                val decryptedSubject = withContext(Dispatchers.IO) {
                    val senderPubKey = senderPublicKey(fetchedMsg, allowKeyserver = true)
                    com.mailchat.crypto.OpenPgpKeyService.decryptSubject(appContext, msgSubject, senderPubKey)
                }
                if (decryptedSubject != null) msgSubject = decryptedSubject
            } catch (_: Exception) {
            }
        }
        if (fetchedMsg.encryptionMethod != "S/MIME" &&
            com.mailchat.crypto.OpenPgpKeyService.isEncryptedContent(sourceBody) &&
            com.mailchat.crypto.OpenPgpKeyService.hasIdentity(appContext)
        ) {
            isEncryptedMsg = true
            try {
                val result = withContext(Dispatchers.IO) {
                    // Only a local peer key can establish signature trust.
                    val senderPubKey = senderPublicKey(fetchedMsg)
                    com.mailchat.crypto.OpenPgpKeyService.decryptAndVerify(
                        appContext,
                        sourceBody,
                        senderPubKey,
                        fetchedMsg.message.from
                    )
                }
                msgBody = result.plaintext
                msgBodyFull = result.plaintext
                signatureStatus = result.signatureStatus.name
            } catch (_: Exception) {
            }
        } else if (fetchedMsg.isIncoming && sourceBody.startsWith("MAILCHAT_ENC:")) {
            isEncryptedMsg = true
            try {
                val encryptedPart = sourceBody.removePrefix("MAILCHAT_ENC:")
                val decrypted = com.mailchat.crypto.CryptoService.decryptFromSender(encryptedPart, appContext, "")
                msgBody = decrypted
                msgBodyFull = decrypted
            } catch (_: Exception) {
            }
        } else if (signatureStatus.isBlank() &&
            com.mailchat.crypto.OpenPgpKeyService.isSignedContent(sourceBody)
        ) {
            // Signed but NOT encrypted: verify the inline cleartext signature so the "signed &
            // verified" badge can be shown. Only runs when the primary fetch path (ImapService)
            // has not already determined the status. Verifying needs only the sender's public key.
            try {
                val result = withContext(Dispatchers.IO) {
                    val senderPubKey = senderPublicKey(fetchedMsg)
                    com.mailchat.crypto.OpenPgpKeyService.verifyCleartextSignature(
                        appContext,
                        sourceBody,
                        senderPubKey,
                        fetchedMsg.message.from
                    )
                }
                msgBody = result.plaintext
                msgBodyFull = result.plaintext
                signatureStatus = result.signatureStatus.name
            } catch (_: Exception) {
            }
        }
        // Phishing blacklist: a blacklisted sender is marked as phishing immediately, even if
        // AI is disabled. This decision persists (SharedPreferences) and survives chat deletion.
        val blacklisted = fetchedMsg.isIncoming &&
            com.mailchat.util.SettingsUtils.isPhishingBlacklisted(appContext, fetchedMsg.message.from)
        var message = fetchedMsg.message.copy(
            chatId = chat.id,
            accountId = account.id,
            subject = msgSubject,
            body = msgBody,
            bodyFull = msgBodyFull,
            isEncrypted = isEncryptedMsg,
            signatureStatus = signatureStatus,
            isSpam = if (blacklisted) true else fetchedMsg.message.isSpam,
            spamCategory = if (blacklisted) "phishing" else fetchedMsg.message.spamCategory
        )
        val dbMessageId = messageRepository.insertMessage(message)
        for (attachment in fetchedMsg.attachments) {
            messageRepository.insertAttachment(
                attachment.copy(messageId = dbMessageId)
            )
        }
        if (fetchedMsg.isIncoming) {
            val previousTranscription = message.transcription
            message = com.mailchat.service.VoiceTranscriptionService.process(
                appContext, message, fetchedMsg.attachments
            )
            if (message.transcription != previousTranscription) messageRepository.updateMessage(message)
        }
        // Polls (Umfragen): detect a poll or a poll answer and record it. Poll answers are
        // suppressed in the chat, so they must not trigger a notification either.
        var isPollAnswerMsg = false
        var isPollMsg = false
        try {
            val processed = pollProcessor.processMessageForPolls(message.copy(id = dbMessageId), chat)
            isPollAnswerMsg = processed.isPollAnswer
            isPollMsg = processed.pollId.isNotBlank()
        } catch (e: Exception) {
            android.util.Log.w("MailchatList", "poll processing failed", e)
        }
        val isNewIncoming = fetchedMsg.isIncoming
        // No per-email notification here anymore — the caller collects the new emails and posts
        // a single notification (or a summary with a count) at the end of the sync.
        // Polls (and poll answers) get no AI tagging/spam detection — at most the encryption
        // symbol is shown (driven by isEncrypted, not by the AI).
        if (SettingsUtils.getAiEnabled(appContext) && SettingsUtils.getAiAutoProcess(appContext) && isNewIncoming && !isPollMsg) {
            // Complete AI processing before creating the notification so a watch can use the
            // summary immediately instead of receiving the unsummarized body.
            message = processMessageWithAi(message.copy(id = dbMessageId))
        }
        // Automatically create a display name (Klarnamen) for a new sender (controlled by a
        // separate switch, so it also runs when auto-summarize is off).
        if (SettingsUtils.getAiEnabled(appContext) && SettingsUtils.getAiAutoRealNames(appContext) && isNewIncoming) {
            ensureDisplayNameForChat(chat)
        }
        // Automatic "Wo bist Du?" reply: if this contact has the auto-location-reply enabled and
        // the message asks "Wo bist Du?", reply with the current location (+ optional weather).
        // Must run BEFORE the return below — this path processes the message when the app is in
        // the foreground, so the SyncEngine (push service) will dedupe it and never reach its own
        // auto-reply call. (The messageId dedupe in AutoReplyService prevents a double reply if
        // both paths ever see the same message.)
        if (fetchedMsg.isIncoming) {
            autoReplyService.maybeAutoReply(account, message.copy(id = dbMessageId))
            autoReplyService.maybeAwayAutoReply(account, message.copy(id = dbMessageId))
        }
        // Decrypted copy in the inbox: replace the encrypted incoming message on the server
        // with its decrypted version (same Message-ID, date and headers). Background + retry;
        // no-op if the server copy is no longer encrypted.
        if (fetchedMsg.isIncoming && msgId.isNotBlank() &&
            fetchedMsg.message.isEncrypted && fetchedMsg.encryptionMethod != "S/MIME" &&
            com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackInboxEnabled(appContext)
        ) {
            val acc = account
            val mid = msgId
            viewModelScope.launch {
                for (attempt in 1..3) {
                    val ok = runCatching { imapService.replaceInboxMessageWithDecrypted(acc, mid) }
                        .getOrDefault(false)
                    if (ok) break
                    kotlinx.coroutines.delay(10000)
                }
            }
        }
        // Poll answers are suppressed in the chat → no notification for them.
        return if (isNewIncoming && !isPollAnswerMsg) {
            NotificationHelper.NewEmailInfo(
                chatId = chat.id,
                sender = fetchedMsg.message.from,
                subject = fetchedMsg.message.subject,
                preview = com.mailchat.util.EmailStatusText.preview(appContext, message.copy(id = dbMessageId)),
                timestamp = fetchedMsg.message.timestamp
            )
        } else null
    }

    private suspend fun processMessageWithAi(message: Message): Message {
        return try {
            com.mailchat.util.AiEngine.configureAndInitialize(appContext)
            val updated = com.mailchat.util.AiMessageProcessor.processMessage(appContext, message)
            messageRepository.updateMessage(updated)
            updated
        } catch (e: Exception) {
            android.util.Log.e("MailchatAI", "processMessageWithAi failed: ${e.message}")
            message
        }
    }

    /**
     * Creates a display name (Klarnamen) for [chat] if it doesn't have one yet (the chat name is
     * still the bare email address). Runs in the background; no-op if the chat already has a name.
     */
    private fun ensureDisplayNameForChat(chat: Chat) {
        if (chat.participantName != chat.participantEmail) return
        viewModelScope.launch {
            try {
                com.mailchat.util.AiEngine.configureAndInitialize(appContext)
                com.mailchat.util.AiMessageProcessor.ensureDisplayName(chat) { updated ->
                    chatRepository.updateChat(updated)
                }
            } catch (e: Exception) {
                android.util.Log.e("MailchatAI", "ensureDisplayNameForChat failed: ${e.message}")
            }
        }
    }

    fun loadContacts() {
        viewModelScope.launch {
            val contacts = contactService.getAllContacts()
            _uiState.update { it.copy(contacts = contacts) }
        }
    }

    fun sendNewEmail(
        to: String,
        subject: String,
        body: String,
        groupName: String = "",
        accountId: Long = 0L,
        forceUnencrypted: Boolean = false,
        attachments: List<File> = emptyList(),
        cc: String = "",
        bcc: String = "",
        onComplete: ((Long?, String?) -> Unit)? = null,
        targetChatId: Long? = null
    ) {
        val sendJob = viewModelScope.launch {
            lastNewEmailParams = NewEmailParams(to, subject, body, groupName, accountId, attachments, cc, bcc)
            _uiState.update { it.copy(createdChatId = null, newEmailError = null) }
            val account = if (accountId > 0) {
                accountRepository.getAccountById(accountId)
            } else {
                accountRepository.getAllAccounts().first().firstOrNull()
            }
            if (account == null) {
                _uiState.update { it.copy(newEmailError = "No account configured") }
                return@launch
            }
            if (to.isBlank() || (body.isBlank())) {
                return@launch
            }
            _uiState.update { it.copy(isSendingNewEmail = true, newEmailError = null, createdChatId = null) }
            try {
                if (account.passwordEncrypted.isBlank()) {
                    _uiState.update { it.copy(isSendingNewEmail = false, newEmailError = "Password not set for account ${account.emailAddress}. Please re-enter your password in Settings.") }
                    return@launch
                }
                val recipients = to.split(",", ";")
                    .map { EmailGrouping.normalize(it.trim()) }
                    .filter { it.isNotBlank() }
                    .distinct()
                if (recipients.isEmpty()) return@launch
                val signature = SettingsUtils.getSignature(appContext)
                // HTML-aware signature append: the signature may be plain text or HTML (from the
                // signature formatting editor), and the body may be plain or HTML.
                val bodyIsHtml = com.mailchat.network.SmtpService.looksLikeHtml(body)
                val fullBody = SettingsUtils.appendSignatureToBody(body, signature, bodyIsHtml)
                // Keep the original (unencrypted) files for the local message copy. The prepared
                // message contains only the files that may actually be sent through SMTP.
                val originalAttachments = attachments
                var sendAttachments = attachments
                var finalBody = fullBody
                var finalSubject = subject
                var isEncryptedMsg = false
                var smimeEncrypted = false
                val extraHeaders = mutableMapOf<String, String>()
                if (SettingsUtils.isReadReceiptRequestEnabled(appContext)) {
                    extraHeaders.putAll(com.mailchat.util.ReadReceipt.requestHeaders(account.emailAddress))
                }

                try {
                    val prepared = com.mailchat.crypto.EncryptionHelper.prepare(
                        appContext,
                        com.mailchat.crypto.OutgoingMessage(
                            account = account,
                            recipients = recipients,
                            subject = subject,
                            body = fullBody,
                            attachments = sendAttachments,
                            cc = cc,
                            bcc = bcc,
                            // The existing new-email SMTP path sends plain text by default. S/MIME
                            // still receives HTML when the compose body is HTML.
                            bodyFormat = com.mailchat.network.BodyFormat.PLAIN,
                            mimeBodyFormat = if (com.mailchat.network.SmtpService.looksLikeHtml(fullBody)) {
                                com.mailchat.network.BodyFormat.HTML
                            } else {
                                com.mailchat.network.BodyFormat.PLAIN
                            },
                            forceUnencrypted = forceUnencrypted
                        )
                    )
                    finalBody = prepared.body
                    finalSubject = prepared.subject ?: subject
                    sendAttachments = prepared.attachments
                    isEncryptedMsg = prepared.isEncrypted
                    smimeEncrypted = prepared.isSmime
                    extraHeaders.putAll(prepared.headers)
                    com.mailchat.ai.AppLogger.log(
                        appContext,
                        "sendNewEmail: final encryption=${prepared.method}"
                    )
                } catch (e: com.mailchat.crypto.EncryptionHelper.EncryptionFailed) {
                    if (e.operation == com.mailchat.crypto.EncryptionHelper.Operation.SIGN_ONLY) {
                        _uiState.update {
                            it.copy(isSendingNewEmail = false, newEmailError = "Sign-only failed; nothing was sent")
                        }
                    } else {
                        _uiState.update {
                            it.copy(isSendingNewEmail = false, encryptionErrorDialog = e.message)
                        }
                    }
                    return@launch
                }
                // Legacy MAILCHAT_ENC is decrypt-only and is never used for new sends.

                // Offline mode: when there is no connection, queue the email instead of
                // failing — it is sent automatically once the device is back online.
                if (!com.mailchat.util.NetworkMonitor.isOnline.value) {
                    queueOfflineNewEmail(
                        account, recipients, finalSubject, finalBody, subject, body,
                        originalAttachments, sendAttachments, cc, bcc, groupName,
                        extraHeaders, isEncryptedMsg, targetChatId = targetChatId
                    )
                    return@launch
                }
                val sentMessageId: String
                try {
                    sentMessageId = smtpService.sendEmail(
                        account = account,
                        to = recipients.joinToString(","),
                        subject = finalSubject,
                        body = finalBody,
                        attachments = sendAttachments,
                        extraHeaders = extraHeaders,
                        cc = cc,
                        bcc = bcc
                    )
                } catch (e: Exception) {
                    // Network failure: queue the email instead of losing it (offline mode).
                    if (com.mailchat.util.OutboxManager.isNetworkException(e) ||
                        !com.mailchat.util.NetworkMonitor.isOnline.value
                    ) {
                        queueOfflineNewEmail(
                            account, recipients, finalSubject, finalBody, subject, body,
                            originalAttachments, sendAttachments, cc, bcc, groupName,
                            extraHeaders, isEncryptedMsg, targetChatId = targetChatId
                        )
                        return@launch
                    }
                    throw e
                }
                val chat = getOrCreateChatForNewEmail(
                    recipients, account, subject, body, groupName, targetChatId = targetChatId
                )
                val message = Message(
                    chatId = chat.id,
                    accountId = account.id,
                    from = account.emailAddress,
                    subject = subject,
                    body = body,
                    bodyFull = body,
                    timestamp = System.currentTimeMillis(),
                    isRead = true,
                    isIncoming = false,
                    messageId = sentMessageId,
                    isEncrypted = isEncryptedMsg,
                    readReceiptRequested = com.mailchat.util.ReadReceipt.requestedFromHeaders(extraHeaders),
                    readReceiptStatus = if (com.mailchat.util.ReadReceipt.requestedFromHeaders(extraHeaders)) {
                        com.mailchat.util.ReadReceipt.STATUS_REQUESTED
                    } else ""
                )
                val newMessageId = messageRepository.insertMessage(message)
                // Save the original (unencrypted) attachments to the local message so they
                // show up in the chat view (same as the reply/forward flow).
                val imageExtensions = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp")
                for ((index, file) in originalAttachments.withIndex()) {
                    val lowerName = file.name.lowercase()
                    val mime = when {
                        lowerName.endsWith(".png") -> "image/png"
                        lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") -> "image/jpeg"
                        lowerName.endsWith(".gif") -> "image/gif"
                        lowerName.endsWith(".webp") -> "image/webp"
                        lowerName.endsWith(".pdf") -> "application/pdf"
                        else -> "application/octet-stream"
                    }
                    messageRepository.insertAttachment(
                        Attachment(
                            messageId = newMessageId,
                            fileName = file.name,
                            mimeType = mime,
                            uri = file.absolutePath,
                            isImage = imageExtensions.any { lowerName.endsWith(it) },
                            sizeBytes = file.length(),
                            sortOrder = index
                        )
                    )
                }
                chatRepository.updateChat(
                    chat.copy(
                        lastMessageTimestamp = System.currentTimeMillis(),
                        lastMessageBody = body,
                        lastMessageSubject = subject
                    )
                )
                // Encrypted new email: replace the copy in the Sent folder with the decrypted
                // version so all email clients can read it (recipient got the encrypted one).
                if (isEncryptedMsg && !smimeEncrypted && sentMessageId.isNotBlank() &&
                    com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackEnabled(appContext)
                ) {
                    val acc = account
                    val mid = sentMessageId
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(5000)
                        for (attempt in 1..4) {
                            val ok = runCatching { imapService.replaceSentMessageWithDecrypted(acc, mid) }
                                .getOrDefault(false)
                            if (ok) break
                            kotlinx.coroutines.delay(10000)
                        }
                    }
                }
                // Publish the chat id so ComposeEmailScreen can open the sent message directly.
                _uiState.update { it.copy(isSendingNewEmail = false, createdChatId = chat.id) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSendingNewEmail = false, newEmailError = e.message) }
            }
        }
        sendJob.invokeOnCompletion {
            val state = _uiState.value
            val error = state.newEmailError
                ?: state.encryptionErrorDialog?.let { "Encryption failed" }
                ?: if (state.createdChatId == null) "Send failed" else null
            try {
                onComplete?.invoke(state.createdChatId, error)
            } catch (_: Exception) {}
        }
    }

    /**
     * Offline mode: stores a new email that could not be sent because the device has no
     * connection. The chat is created right away (so it shows up in the list) and the local
     * copy is inserted with an empty Message-ID; [OutboxManager] sends it once the device is
     * back online. Mirrors the success path of [sendNewEmail].
     */
    private suspend fun queueOfflineNewEmail(
        account: EmailAccount,
        recipients: List<String>,
        finalSubject: String,
        finalBody: String,
        displaySubject: String,
        displayBody: String,
        originalAttachments: List<File>,
        sendAttachments: List<File>,
        cc: String,
        bcc: String,
        groupName: String,
        extraHeaders: Map<String, String>,
        isEncrypted: Boolean,
        targetChatId: Long? = null
    ) {
        val chat = getOrCreateChatForNewEmail(
            recipients, account, displaySubject, displayBody, groupName, targetChatId = targetChatId
        )
        val message = Message(
            chatId = chat.id,
            accountId = account.id,
            from = account.emailAddress,
            subject = displaySubject,
            body = displayBody,
            bodyFull = displayBody,
            timestamp = System.currentTimeMillis(),
            isRead = true,
            isIncoming = false,
            messageId = "",
            isEncrypted = isEncrypted,
            readReceiptRequested = com.mailchat.util.ReadReceipt.requestedFromHeaders(extraHeaders),
            readReceiptStatus = if (com.mailchat.util.ReadReceipt.requestedFromHeaders(extraHeaders)) {
                com.mailchat.util.ReadReceipt.STATUS_REQUESTED
            } else ""
        )
        val newMessageId = messageRepository.insertMessage(message)
        // Save the original (unencrypted) attachments to the local message so they show up
        // in the chat view (same as the reply/forward flow).
        val imageExtensions = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp")
        for ((index, file) in originalAttachments.withIndex()) {
            val lowerName = file.name.lowercase()
            val mime = when {
                lowerName.endsWith(".png") -> "image/png"
                lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") -> "image/jpeg"
                lowerName.endsWith(".gif") -> "image/gif"
                lowerName.endsWith(".webp") -> "image/webp"
                lowerName.endsWith(".pdf") -> "application/pdf"
                else -> "application/octet-stream"
            }
            messageRepository.insertAttachment(
                Attachment(
                    messageId = newMessageId,
                    fileName = file.name,
                    mimeType = mime,
                    uri = file.absolutePath,
                    isImage = imageExtensions.any { lowerName.endsWith(it) },
                    sizeBytes = file.length(),
                    sortOrder = index
                )
            )
        }
        chatRepository.updateChat(
            chat.copy(
                lastMessageTimestamp = System.currentTimeMillis(),
                lastMessageBody = displayBody,
                lastMessageSubject = displaySubject
            )
        )
        com.mailchat.util.OutboxManager.queue(
            context = appContext,
            chatId = chat.id,
            accountId = account.id,
            localMessageId = newMessageId,
            recipient = recipients.joinToString(","),
            subject = finalSubject,
            body = finalBody,
            cc = cc,
            bcc = bcc,
            bodyFormat = com.mailchat.network.BodyFormat.PLAIN,
            extraHeaders = extraHeaders,
            finalAttachments = sendAttachments,
            isEncrypted = isEncrypted
        )
        _uiState.update { it.copy(isSendingNewEmail = false, createdChatId = chat.id) }
    }

    fun retrySendNewEmailUnencrypted() {
        lastNewEmailParams?.let { p ->
            sendNewEmail(
                p.to, p.subject, p.body, p.groupName, p.accountId,
                forceUnencrypted = true,
                attachments = p.attachments,
                cc = p.cc,
                bcc = p.bcc
            )
        }
    }

    /**
     * Sends one individual email per selected chat/group. Each send uses the chat's own account
     * and the existing new-email path, so the sent copy is stored in that same chat. The batch
     * stops on the first failure; encryption confirmation is never bypassed.
     */
    fun sendMailMerge(
        chatIds: List<Long>,
        subject: String,
        body: String,
        attachments: List<File> = emptyList(),
        onComplete: (Int, String?) -> Unit = { _, _ -> },
        forceUnencryptedFirst: Boolean = false,
        additionalRecipients: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val selectedIds = chatIds.distinct()
            val additional = additionalRecipients
                .flatMap { com.mailchat.util.MailMergeUtils.parseAdditionalRecipients(it) }
                .distinct()
            // Additional addresses use the first selected chat's account when available,
            // otherwise the first configured account. Each address gets its own chat; an
            // existing one-to-one chat is reused instead of duplicated.
            val additionalAccount = if (additional.isNotEmpty()) {
                selectedIds.mapNotNull { chatRepository.getChatById(it) }
                    .firstOrNull()
                    ?.let { accountRepository.getAccountById(it.accountId) }
                    ?: accountRepository.getAllAccounts().first().firstOrNull()
            } else {
                null
            }
            if (additional.isNotEmpty() && additionalAccount == null) {
                val error = "No account configured"
                _uiState.update { it.copy(mailMergeError = error) }
                onComplete(0, error)
                return@launch
            }
            val additionalChatIds = additional.map { email ->
                getOrCreateChatForNewEmail(
                    recipients = listOf(email),
                    account = additionalAccount!!,
                    subject = subject,
                    body = body
                ).id
            }
            val ids = (selectedIds + additionalChatIds).distinct()
            if (ids.isEmpty()) {
                val error = "No chats selected"
                _uiState.update { it.copy(mailMergeError = error) }
                onComplete(0, error)
                return@launch
            }
            if (!forceUnencryptedFirst) {
                pendingMailMerge = MailMergeParams(ids, subject, body, attachments, onComplete)
            }
            _uiState.update {
                it.copy(
                    isMailMergeSending = true,
                    mailMergeProgress = MailMergeProgress(0, ids.size),
                    mailMergeError = null,
                    newEmailError = null
                )
            }
            var sent = 0
            var failure: String? = null
            for ((index, chatId) in ids.withIndex()) {
                val chat = chatRepository.getChatById(chatId)
                if (chat == null) {
                    failure = "Chat not found: $chatId"
                    break
                }
                val account = accountRepository.getAccountById(chat.accountId)
                if (account == null) {
                    failure = "No account configured for chat ${chat.participantName}"
                    break
                }
                val recipients = mailMergeRecipients(chat, account)
                if (recipients.isEmpty()) {
                    failure = "No recipients for chat ${chat.participantName}"
                    break
                }
                val contactEmail = recipients.first()
                val details = if (EmailGrouping.isGroupKey(chat.participantEmail)) {
                    mailMergeFallbackDetails(chat, chat.participantEmail)
                } else {
                    try {
                        contactService.getContactDetails(contactEmail)
                    } catch (_: Exception) {
                        null
                    } ?: mailMergeFallbackDetails(chat, contactEmail)
                }
                val mergedSubject = com.mailchat.util.TemplateMerge.merge(subject, details)
                val mergedBody = com.mailchat.util.TemplateMerge.merge(body, details)
                val result = kotlinx.coroutines.CompletableDeferred<Pair<Long?, String?>>()
                sendNewEmail(
                    to = recipients.joinToString(","),
                    subject = mergedSubject,
                    body = mergedBody,
                    groupName = if (EmailGrouping.isGroupKey(chat.participantEmail)) chat.participantName else "",
                    accountId = account.id,
                    attachments = attachments,
                    forceUnencrypted = forceUnencryptedFirst && index == 0,
                    onComplete = { sentChatId, error -> result.complete(sentChatId to error) },
                    targetChatId = chat.id
                )
                val (sentChatId, error) = result.await()
                if (error != null || sentChatId == null) {
                    failure = error ?: "Send failed"
                    pendingMailMerge = if (failure == "Encryption failed") {
                        MailMergeParams(ids.drop(index), subject, body, attachments, onComplete)
                    } else {
                        null
                    }
                    break
                }
                sent++
                _uiState.update { it.copy(mailMergeProgress = MailMergeProgress(sent, ids.size)) }
            }
            if (failure != "Encryption failed") pendingMailMerge = null
            _uiState.update {
                it.copy(
                    isMailMergeSending = false,
                    mailMergeError = failure,
                    createdChatId = null
                )
            }
            try {
                onComplete(sent, failure)
            } catch (_: Exception) {}
        }
    }

    private fun mailMergeRecipients(chat: Chat, account: EmailAccount): List<String> =
        com.mailchat.util.MailMergeUtils.recipients(chat, account.emailAddress)

    private fun mailMergeFallbackDetails(chat: Chat, email: String): com.mailchat.service.ContactDetails {
        val contactName = _uiState.value.contactNames[email.lowercase()]?.takeIf { it.isNotBlank() }
        val name = if (EmailGrouping.isGroupKey(chat.participantEmail)) {
            chat.participantName
        } else {
            contactName ?: chat.participantName
        }
        return com.mailchat.service.ContactDetails(
            displayName = name.ifBlank { email },
            email = email
        )
    }

    /** Retries only the remaining mail-merge recipients after explicit user confirmation. */
    fun retryMailMergeUnencrypted() {
        val pending = pendingMailMerge ?: return
        _uiState.update { it.copy(encryptionErrorDialog = null, mailMergeError = null) }
        sendMailMerge(
            chatIds = pending.chatIds,
            subject = pending.subject,
            body = pending.body,
            attachments = pending.attachments,
            onComplete = pending.onComplete,
            forceUnencryptedFirst = true
        )
    }

    /** Aborts a pending mail-merge retry after the user chooses not to send unencrypted. */
    fun cancelMailMerge() {
        pendingMailMerge = null
        _uiState.update {
            it.copy(
                encryptionErrorDialog = null,
                mailMergeError = null,
                isMailMergeSending = false
            )
        }
    }

    fun dismissEncryptionErrorDialog() {
        _uiState.update { it.copy(encryptionErrorDialog = null) }
    }

    private suspend fun getOrCreateChatForNewEmail(
        recipients: List<String>,
        account: EmailAccount,
        @Suppress("UNUSED_PARAMETER") subject: String,
        body: String,
        groupName: String = "",
        encrypted: Boolean = false,
        targetChatId: Long? = null
    ): Chat {
        if (targetChatId != null) {
            val target = chatRepository.getChatById(targetChatId)
            if (target == null || target.accountId != account.id) {
                throw IllegalArgumentException("Target chat not found for this account")
            }
            return target
        }
        val isGroup = recipients.size > 1
        val members = (listOf(EmailGrouping.normalize(account.emailAddress)) + recipients).distinct()
        val chatEmail = if (isGroup) members.sorted().joinToString(";") else recipients.first()
        val chatName = if (isGroup) {
            if (groupName.isNotBlank()) groupName else EmailGrouping.groupDisplayName(members)
        } else {
            EmailGrouping.displayName("", recipients.first())
        }
        val existing = chatRepository.findByEmailOrAlias(chatEmail, account.id)
        if (existing != null) {
            if (isGroup && groupName.isNotBlank() && existing.participantName != groupName) {
                chatRepository.updateChat(existing.copy(participantName = groupName))
                return existing.copy(participantName = groupName)
            }
            return existing
        }
        val newChat = Chat(
            participantEmail = chatEmail,
            participantName = chatName,
            accountId = account.id,
            lastMessageTimestamp = System.currentTimeMillis(),
            lastMessageBody = body,
            unreadCount = 0,
            backgroundImageUri = null,
            isEncrypted = isGroup && encrypted
        )
        val id = chatRepository.insertChat(newChat)
        return newChat.copy(id = id)
    }

    /**
     * Creates (or opens, if it already exists) a chat / group chat for the given recipients
     * WITHOUT sending any email. Used by the "+" button on the overview page.
     *
     * - 1 recipient  -> a 1:1 chat with that contact
     * - 2+ recipients -> a group chat (optionally named via [groupName])
     *
     * If a chat with the same member set already exists for the account, it is simply returned
     * (no duplicate is created). The resulting chat id is published via [ChatListUiState.createdChatId]
     * so the screen can navigate to it.
     *
     * [encrypted] (group chats only) marks the chat as encrypted so outgoing emails are encrypted
     * for all members that have a key.
     */
    fun createOrOpenChat(recipients: List<String>, groupName: String, accountId: Long, encrypted: Boolean = false) {
        viewModelScope.launch {
            val account = if (accountId > 0) {
                accountRepository.getAccountById(accountId)
            } else {
                accountRepository.getAllAccounts().first().firstOrNull()
            }
            if (account == null) {
                _uiState.update { it.copy(newEmailError = "No account configured") }
                return@launch
            }
            val cleanRecipients = recipients.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (cleanRecipients.isEmpty()) return@launch
            val chat = getOrCreateChatForNewEmail(cleanRecipients, account, "", "", groupName, encrypted)
            _uiState.update { it.copy(createdChatId = chat.id) }
        }
    }

    fun clearCreatedChatId() = _uiState.update { it.copy(createdChatId = null) }

    fun renameChat(chatId: Long, newName: String) {
        viewModelScope.launch {
            val chat = chatRepository.getChatById(chatId) ?: return@launch
            val trimmed = newName.trim()
            if (trimmed.isBlank()) return@launch
            try {
                // Persist a manual name before updating the chat so the Room flow cannot reload
                // the old address-book/AI name while the rename is still being processed.
                if (!EmailGrouping.isGroupKey(chat.participantEmail)) {
                    contactService.saveContactNameOverride(chat.participantEmail, trimmed)
                }
                chatRepository.updateChat(chat.copy(participantName = trimmed))
                refreshContactPhotos(_uiState.value.chats)
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message) }
            }
        }
    }

    fun enterSelectionMode() = _uiState.update { it.copy(selectionMode = true, selectedChatIds = emptySet()) }

    fun exitSelectionMode() = _uiState.update { it.copy(selectionMode = false, selectedChatIds = emptySet()) }

    fun selectAllChats() {
        val allIds = _uiState.value.chats.map { it.id }.toSet()
        _uiState.update { it.copy(selectedChatIds = allIds) }
    }

    fun toggleSelectAllChats(chats: List<Chat>? = null) {
        val allIds = (chats ?: _uiState.value.chats).map { it.id }.toSet()
        _uiState.update { state ->
            val allSelected = allIds.isNotEmpty() && state.selectedChatIds.containsAll(allIds)
            state.copy(selectedChatIds = if (allSelected) emptySet() else allIds)
        }
    }

    fun reverseChatSelection(chats: List<Chat>? = null) {
        val allIds = (chats ?: _uiState.value.chats).map { it.id }.toSet()
        _uiState.update { state ->
            state.copy(selectedChatIds = allIds - state.selectedChatIds)
        }
    }

    /**
     * Selects the most recent chat (by last message timestamp) and deselects all others.
     */
    fun selectLastChat(chats: List<Chat>? = null) {
        _uiState.update { state ->
            val lastChat = (chats ?: state.chats).maxByOrNull { it.lastMessageTimestamp }
                ?: return@update state
            state.copy(selectedChatIds = setOf(lastChat.id))
        }
    }

    fun selectChat(chatId: Long) {
        _uiState.update { state ->
            state.copy(selectedChatIds = state.selectedChatIds + chatId)
        }
    }

    fun deselectChat(chatId: Long) {
        _uiState.update { state ->
            state.copy(selectedChatIds = state.selectedChatIds - chatId)
        }
    }

    fun toggleNoReplyOnSelected() {
        viewModelScope.launch {
            val state = _uiState.value
            val selected = state.chats.filter { it.id in state.selectedChatIds }
            if (selected.isEmpty()) return@launch
            val allNoReply = selected.all { EmailGrouping.isNoReply(it) }
            val newValue = if (allNoReply) EmailGrouping.NO_REPLY_ALLOW else EmailGrouping.NO_REPLY_PROHIBIT
            for (chat in selected) {
                chatRepository.updateChat(chat.copy(noReply = newValue))
            }
            exitSelectionMode()
        }
    }

    fun processSelectedWithAi() {
        val state = _uiState.value
        runAiProcessing(state.chats.filter { it.id in state.selectedChatIds })
    }

    private fun runAiProcessing(chats: List<Chat>) {
        if (!SettingsUtils.getAiEnabled(appContext)) {
            _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_not_enabled)) }
            return
        }
        aiProcessingJob = viewModelScope.launch {
            _uiState.update { it.copy(isAiProcessing = true) }
            var processed = 0
            var failed = 0
            var firstError = ""
            try {
                val initOk = com.mailchat.util.AiEngine.configureAndInitialize(appContext)
                if (!initOk) {
                    val state = com.mailchat.ai.GeminiService.downloadState.value
                    _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_init_failed, state.toString())) }
                    _uiState.update { it.copy(isAiProcessing = false) }
                    return@launch
                }
                for (chat in chats) {
                    if (coroutineContext[kotlinx.coroutines.Job]?.isActive == false) return@launch
                    val messages = messageRepository.getMessagesByChatSync(chat.id)
                    for (message in messages) {
                        if (message.bodyFull.isBlank()) continue
                        // Polls (and poll answers) get no AI tagging/spam detection.
                        if (message.pollId.isNotBlank()) continue
                        // Already AI-processed (has a summary or custom tag) — skip to save
                        // time/tokens; re-running the AI would produce the same result.
                        if (message.summary.isNotBlank() || message.customTag.isNotBlank()) continue
                        try {
                            messageRepository.updateMessage(
                                com.mailchat.util.AiMessageProcessor.processMessage(appContext, message)
                            )
                            processed++
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failed++
                            if (firstError.isBlank()) firstError = e.message ?: "unknown"
                        }
                    }
                }
                loadAiSummaries()
                val msg = if (failed > 0) appContext.getString(com.mailchat.R.string.ai_batch_result, processed, failed, firstError)
                else appContext.getString(com.mailchat.R.string.ai_batch_done, processed)
                _uiState.update { it.copy(error = msg) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Stopped by the user — no error message.
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_summary_error, e.message ?: "")) }
            }
            _uiState.update { it.copy(isAiProcessing = false) }
        }
    }

    fun extractRealNamesForSelected() {
        val state = _uiState.value
        runExtractRealNames(state.chats.filter { it.id in state.selectedChatIds })
    }

    /** Creates display names for every chat that doesn't have one yet (overview AI menu). */
    fun extractRealNamesForAll() {
        runExtractRealNames(_uiState.value.chats)
    }

    private fun runExtractRealNames(chats: List<Chat>) {
        if (!SettingsUtils.getAiEnabled(appContext)) {
            _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_not_enabled)) }
            return
        }
        aiProcessingJob = viewModelScope.launch {
            _uiState.update { it.copy(isAiProcessing = true) }
            var done = 0
            try {
                val initOk = com.mailchat.util.AiEngine.configureAndInitialize(appContext)
                if (!initOk) {
                    val state = com.mailchat.ai.GeminiService.downloadState.value
                    _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_init_failed, state.toString())) }
                    _uiState.update { it.copy(isAiProcessing = false) }
                    return@launch
                }
                val sysNames = _uiState.value.contactNames
                for (chat in chats) {
                    if (coroutineContext[kotlinx.coroutines.Job]?.isActive == false) return@launch
                    if (chat.participantName != chat.participantEmail) continue
                    val email = chat.participantEmail
                    val sysName = sysNames[email.lowercase()]
                    if (!sysName.isNullOrBlank()) continue
                    try {
                        val base = com.mailchat.ai.GeminiService.extractDisplayName(email)
                        if (base.isBlank()) continue
                        chatRepository.updateChat(chat.copy(participantName = base))
                        done++
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Einzelfehler ueberspringen
                    }
                }
                _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.real_names_done, done)) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Stopped by the user — no error message.
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_summary_error, e.message ?: "")) }
            }
            _uiState.update { it.copy(isAiProcessing = false) }
            exitSelectionMode()
        }
    }

    // ---------------------------------------------------------------------------
    // Business-card scan (overview → AI menu → "Scan business card")
    // ---------------------------------------------------------------------------

    /**
     * Reads the contact data of a business-card [source] image with the on-device AI and stores the
     * result (plus the cropped photo/logo) in [ChatListUiState.businessCardScan] so the overview can
     * show the choice dialog. [source] should already be downscaled by the caller.
     */
    fun scanBusinessCard(source: android.graphics.Bitmap) {
        if (!SettingsUtils.getAiEnabled(appContext)) {
            _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.ai_not_enabled)) }
            return
        }
        aiProcessingJob = viewModelScope.launch {
            _uiState.update { it.copy(isScanningBusinessCard = true, businessCardScan = null) }
            try {
                val initOk = com.mailchat.util.AiEngine.configureAndInitialize(appContext)
                if (!initOk) {
                    val state = com.mailchat.ai.GeminiService.downloadState.value
                    _uiState.update {
                        it.copy(
                            error = appContext.getString(com.mailchat.R.string.ai_init_failed, state.toString()),
                            isScanningBusinessCard = false
                        )
                    }
                    return@launch
                }
                val data = com.mailchat.ai.GeminiService.scanBusinessCard(source)
                val photo = cropPhotoBox(source, data.photoBox) ?: source
                _uiState.update {
                    it.copy(businessCardScan = BusinessCardScan(data, photo), isScanningBusinessCard = false)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        error = appContext.getString(com.mailchat.R.string.ai_summary_error, e.message ?: ""),
                        isScanningBusinessCard = false
                    )
                }
            }
        }
    }

    /**
     * Crops the person-photo/logo region ([box], percentages 0-100) out of [source]. Returns null
     * when the box is missing or too small, so the caller can fall back to the full image.
     */
    private fun cropPhotoBox(source: android.graphics.Bitmap, box: FloatArray?): android.graphics.Bitmap? {
        if (box == null || box.size < 4) return null
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return null
        // The prompt asks for percentages (0-100); some models answer with pixel coordinates
        // instead. Detect which one it is so the crop lands on the right region either way.
        val asPercent = maxOf(box[0], box[1], box[2], box[3]) <= 100f
        val x1: Int
        val y1: Int
        val x2: Int
        val y2: Int
        if (asPercent) {
            x1 = (box[0].coerceIn(0f, 100f) / 100f * w).toInt()
            y1 = (box[1].coerceIn(0f, 100f) / 100f * h).toInt()
            x2 = (box[2].coerceIn(0f, 100f) / 100f * w).toInt()
            y2 = (box[3].coerceIn(0f, 100f) / 100f * h).toInt()
        } else {
            x1 = box[0].toInt().coerceIn(0, w)
            y1 = box[1].toInt().coerceIn(0, h)
            x2 = box[2].toInt().coerceIn(0, w)
            y2 = box[3].toInt().coerceIn(0, h)
        }
        if (x2 - x1 < 24 || y2 - y1 < 24) return null // region too small to be a photo/logo
        val cx1 = x1.coerceIn(0, w - 1)
        val cy1 = y1.coerceIn(0, h - 1)
        val cx2 = x2.coerceIn(cx1 + 1, w)
        val cy2 = y2.coerceIn(cy1 + 1, h)
        return try {
            android.graphics.Bitmap.createBitmap(source, cx1, cy1, cx2 - cx1, cy2 - cy1)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Option (a) of the business-card dialog: import the contact into the app only (no write to the
     * system address book). Remembers the name internally and stores the cropped photo/logo as the
     * custom contact photo; updates the name of an existing chat with that address.
     */
    fun importBusinessCardToApp() {
        val scan = _uiState.value.businessCardScan ?: return
        val email = scan.data.email.trim()
        viewModelScope.launch {
            try {
                if (email.isNotBlank()) {
                    if (scan.data.name.isNotBlank()) {
                        contactService.saveContactName(email, scan.data.name)
                    }
                    scan.photo?.let { contactService.setCustomPhotoBitmap(email, it) }
                    // Update the name of an existing chat (if any) so the overview shows it right away.
                    val key = email.lowercase()
                    val chat = _uiState.value.chats.firstOrNull {
                        it.participantEmail.lowercase() == key || it.aliasList.contains(key)
                    }
                    if (chat != null && scan.data.name.isNotBlank()) {
                        chatRepository.updateChat(chat.copy(participantName = scan.data.name))
                    }
                }
                refreshContactPhotos(_uiState.value.chats)
                _uiState.update {
                    it.copy(
                        businessCardScan = null,
                        error = appContext.getString(com.mailchat.R.string.business_card_imported)
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(businessCardScan = null, error = e.message) }
            }
        }
    }

    /**
     * Option (b) of the business-card dialog: create (or complete) a contact in the system address
     * book, including the cropped photo/logo. Requires the WRITE_CONTACTS permission (checked by the
     * caller before invoking this).
     */
    fun createPhoneContactFromBusinessCard() {
        val scan = _uiState.value.businessCardScan ?: return
        viewModelScope.launch {
            try {
                val contactUri = contactService.createOrUpdatePhoneContact(
                    name = scan.data.name,
                    email = scan.data.email,
                    phone = scan.data.phone,
                    company = scan.data.company,
                    title = scan.data.title,
                    address = scan.data.address,
                    website = scan.data.website,
                    photo = scan.photo
                )
                refreshContactPhotos(_uiState.value.chats)
                _uiState.update {
                    it.copy(
                        businessCardScan = null,
                        // Open the new contact in the system contacts app so the user can review
                        // and edit it before leaving (one-shot; cleared by the screen).
                        contactUriToOpen = contactUri,
                        error = appContext.getString(
                            if (contactUri != null) com.mailchat.R.string.business_card_contact_created
                            else com.mailchat.R.string.business_card_contact_failed
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(businessCardScan = null, error = e.message) }
            }
        }
    }

    /** Dismisses the business-card result dialog without importing anything. */
    fun clearBusinessCardScan() {
        _uiState.update { it.copy(businessCardScan = null) }
    }

    /** Clears the one-shot contact URI after the screen has opened it in the contacts app. */
    fun clearContactUriToOpen() {
        _uiState.update { it.copy(contactUriToOpen = null) }
    }

    fun markSelectedAsRead() {
        viewModelScope.launch {
            val ids = _uiState.value.selectedChatIds
            for (id in ids) {
                messageRepository.markAllRead(id)
                chatRepository.getChatById(id)?.let { chat ->
                    chatRepository.updateChat(chat.copy(unreadCount = 0))
                }
            }
            refreshNotificationsAfterRead(ids.toList())
            exitSelectionMode()
        }
    }

    fun markChatAsRead(chat: Chat) {
        viewModelScope.launch {
            messageRepository.markAllRead(chat.id)
            chatRepository.updateChat(chat.copy(unreadCount = 0))
            refreshNotificationsAfterRead(listOf(chat.id))
        }
    }

    /**
     * Dismisses the email notifications of the chats that were just read and refreshes (or
     * dismisses) the "N new emails" summary, so the notification shade matches the read state even
     * when the chats were read from the list without opening them.
     */
    private suspend fun refreshNotificationsAfterRead(chatIds: List<Long>) {
        for (id in chatIds) {
            com.mailchat.util.NotificationHelper.cancelChatNotification(appContext, id)
        }
        if (com.mailchat.util.NotificationHelper.isSummaryActive(appContext)) {
            val unreadCount = messageRepository.getTotalUnreadCount()
            val emails = messageRepository.getUnreadMessages(5).map { msg ->
                com.mailchat.util.NotificationHelper.NewEmailInfo(
                    chatId = msg.chatId,
                    sender = msg.from,
                    subject = msg.subject,
                    preview = com.mailchat.util.EmailStatusText.preview(appContext, msg),
                    timestamp = msg.timestamp
                )
            }
            com.mailchat.util.NotificationHelper.updateSummaryNotification(appContext, unreadCount, emails)
        }
    }

    fun toggleChatSelection(chatId: Long) {
        _uiState.update { state ->
            val selected = state.selectedChatIds.toMutableSet()
            if (selected.contains(chatId)) selected.remove(chatId) else selected.add(chatId)
            state.copy(selectedChatIds = selected)
        }
    }

    fun setCustomTagOnSelected(tag: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val selectedChats = state.chats.filter { it.id in state.selectedChatIds }
            for (chat in selectedChats) {
                chatRepository.updateChat(chat.copy(customTag = tag))
            }
        }
    }

    fun mergeSelectedChats(photoEmail: String? = null) {
        viewModelScope.launch {
            val state = _uiState.value
            val selectedChats = state.chats.filter { it.id in state.selectedChatIds }
            if (selectedChats.size < 2) {
                exitSelectionMode()
                return@launch
            }
            mergeChatsCore(selectedChats, photoEmail)
            exitSelectionMode()
        }
    }

    /** Merges the chats of a merge-suggestion group (overview AI menu). */
    fun mergeChatsFromSuggestions(chats: List<Chat>) {
        if (chats.size < 2) return
        viewModelScope.launch {
            mergeChatsCore(chats, null)
        }
    }

    /**
     * Merges [chats] into the first one: moves all messages, deletes the others, remembers the
     * merged addresses as aliases and records the involved account ids for the pie avatar.
     */
    private suspend fun mergeChatsCore(chats: List<Chat>, photoEmail: String?) {
        if (chats.size < 2) return
        val target = chats.first()
        try {
            for (chat in chats.drop(1)) {
                messageRepository.moveMessagesToChat(chat.id, target.id)
                chatRepository.deleteChat(chat)
            }
            val latest = chats.maxOfOrNull { it.lastMessageTimestamp } ?: System.currentTimeMillis()
            // Remember the merged addresses as aliases so incoming mail from any of them keeps
            // landing in this chat (instead of creating a new one). Aliases of already-merged
            // chats are carried over as well.
            val targetEmail = target.participantEmail.trim().lowercase()
            val mergedAliases = chats.drop(1)
                .flatMap { listOf(it.participantEmail) + it.aliasList }
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() && it != targetEmail }
                .distinct()
            val updatedAliases = (target.aliasList + mergedAliases).distinct()
            // Record every involved account id so the overview avatar/ring can be drawn as a
            // "pie" with one segment (account color) per account the contact spans.
            val mergedAccountIds = (chats.flatMap { it.accountIdList + listOf(it.accountId) })
                .distinct().sorted()
            var updatedChat = target.copy(
                lastMessageTimestamp = latest,
                aliasEmails = updatedAliases.joinToString(";"),
                mergedAccountIds = mergedAccountIds.joinToString(";")
            )
            if (photoEmail != null && photoEmail != target.participantEmail) {
                val photo = contactService.getPhotoUriByEmail(photoEmail)
                val name = contactService.getNamesByEmails(listOf(photoEmail))[photoEmail.lowercase()]
                if (photo != null) {
                    contactService.setCustomPhoto(target.participantEmail, android.net.Uri.parse(photo))
                }
                if (name != null) {
                    updatedChat = updatedChat.copy(participantName = name)
                }
            }
            chatRepository.updateChat(updatedChat)
            _uiState.update { it.copy(contactPhotos = contactService.getPhotoUrisByEmails(_uiState.value.chats.map { c -> c.participantEmail })) }
        } catch (e: Exception) {
            _uiState.update { it.copy(error = e.message) }
        }
    }

    /**
     * Groups chats that share an email address (participant or alias, case-insensitive) into merge
     * candidates. Returns groups of two or more chats, most recently active first; empty when every
     * address is unique.
     */
    fun computeMergeSuggestions(): List<List<Chat>> {
        val chats = _uiState.value.chats
        if (chats.size < 2) return emptyList()
        // Union-find over chat ids: chats sharing any address get unioned into one group.
        val parent = HashMap<Long, Long>()
        chats.forEach { parent[it.id] = it.id }
        fun find(x: Long): Long {
            var root = x
            while (parent[root] != root) root = parent[root]!!
            return root
        }
        fun union(a: Long, b: Long) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[ra] = rb
        }
        val byAddress = HashMap<String, MutableList<Long>>()
        for (chat in chats) {
            val addresses = (listOf(chat.participantEmail) + chat.aliasList)
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
            for (addr in addresses) {
                byAddress.getOrPut(addr) { mutableListOf() }.add(chat.id)
            }
        }
        for ((_, ids) in byAddress) {
            if (ids.size > 1) {
                val first = ids.first()
                for (id in ids.drop(1)) union(first, id)
            }
        }
        val groups = HashMap<Long, MutableList<Chat>>()
        for (chat in chats) {
            groups.getOrPut(find(chat.id)) { mutableListOf() }.add(chat)
        }
        return groups.values
            .filter { it.size > 1 }
            .sortedByDescending { group -> group.maxOf { it.lastMessageTimestamp } }
    }

    private suspend fun repairAttachmentPaths() {
        val broken = messageRepository.getBrokenUriAttachments()
        for (att in broken) {
            val oldFile = java.io.File(att.uri)
            if (!oldFile.exists()) continue
            val cleanName = att.uri.substringAfterLast('/').sanitizeFileName()
            if (cleanName == oldFile.name) continue
            val newFile = java.io.File(oldFile.parentFile, cleanName)
            if (newFile.exists() || !oldFile.renameTo(newFile)) continue
            messageRepository.updateAttachmentUri(att.id, newFile.absolutePath)
            chatRepository.replaceBackgroundImageUri(oldFile.absolutePath, newFile.absolutePath)
        }
    }

    private suspend fun cleanupNoReplyNamePrefix() {
        val chats = chatRepository.getAllChats().first()
        for (chat in chats) {
            if (chat.participantName.startsWith("🚫")) {
                val cleaned = chat.participantName.removePrefix("🚫").trimStart()
                if (cleaned.isNotBlank()) {
                    chatRepository.updateChat(chat.copy(participantName = cleaned))
                }
            }
        }
    }

    /**
     * One-time repair: backfills the chat list preview (subject, timestamp, body) from the
     * latest message of each chat. Older app versions did not update lastMessageSubject when
     * messages were fetched via background sync (SyncEngine), so some chats showed an empty
     * or stale subject on the overview page.
     */
    private suspend fun repairChatPreviews() {
        if (SettingsUtils.getChatPreviewsRepaired(appContext)) return
        try {
            val chats = chatRepository.getAllChats().first()
            for (chat in chats) {
                val latest = messageRepository.getLatestMessageByChat(chat.id) ?: continue
                if (chat.lastMessageSubject == latest.subject &&
                    chat.lastMessageTimestamp >= latest.timestamp
                ) continue
                chatRepository.updateChat(
                    chat.copy(
                        lastMessageSubject = latest.subject,
                        lastMessageBody = chat.lastMessageBody.ifBlank { latest.body },
                        lastMessageTimestamp = maxOf(chat.lastMessageTimestamp, latest.timestamp)
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.w("MailchatList", "repairChatPreviews failed", e)
        }
        SettingsUtils.setChatPreviewsRepaired(appContext)
    }

    /**
     * One-time migration: the default custom tags were bilingual ("Rechnung / Invoice") and are
     * now single-language (German or English, depending on the app language). The tag list itself
     * is renamed by [SettingsUtils.getCustomTags]; this renames the same values that were already
     * applied to messages and chats, so filters and tag chips keep matching. Runs once (flag in
     * [SettingsUtils.getTagNamesMigratedV3]) and preserves any user-defined custom tags.
     */
    private suspend fun migrateTagNames() {
        if (SettingsUtils.getTagNamesMigratedV3(appContext)) return
        try {
            val mapping = SettingsUtils.bilingualTagRenameMapping(SettingsUtils.isGermanUi(appContext))
            for ((oldTag, newTag) in mapping) {
                messageRepository.renameCustomTag(oldTag, newTag)
                chatRepository.renameCustomTag(oldTag, newTag)
            }
            android.util.Log.i("MailchatList", "migrateTagNames: renamed ${mapping.size} bilingual tag names")
        } catch (e: Exception) {
            android.util.Log.w("MailchatList", "migrateTagNames failed", e)
        }
        SettingsUtils.setTagNamesMigratedV3(appContext)
    }

    private suspend fun deleteChatInternal(chat: Chat): String? {
        return try {
            val messages = messageRepository.getMessagesByChatSync(chat.id)
            val account = accountRepository.getAccountById(chat.accountId)
            if (account != null) {
                val incomingIds = messages.filter { it.isIncoming && it.messageId.isNotBlank() }.map { it.messageId }
                val outgoingIds = messages.filter { !it.isIncoming && it.messageId.isNotBlank() }.map { it.messageId }
                try {
                    if (incomingIds.isNotEmpty()) {
                        imapService.deleteMessagesFromServer(account, incomingIds, isIncoming = true)
                    }
                    if (outgoingIds.isNotEmpty()) {
                        imapService.deleteMessagesFromServer(account, outgoingIds, isIncoming = false)
                    }
                } catch (_: Exception) {}
            }
            val deletedIds = messages.map { it.messageId }.filter { it.isNotBlank() }
            for (message in messages) {
                messageRepository.deleteAttachmentsByMessage(message.id)
            }
            messageRepository.deleteMessagesByChat(chat.id)
            chatRepository.deleteChat(chat)
            if (deletedIds.isNotEmpty()) {
                SettingsUtils.addDeletedMessageIds(appContext, deletedIds)
            }
            // Revoke the auto "Wo bist Du?" location/weather reply for this contact
            // (1:1 chats only) so a deleted chat doesn't keep triggering auto-replies.
            if (!chat.participantEmail.contains(";")) {
                val email = chat.participantEmail.trim().lowercase()
                if (email.isNotBlank()) {
                    SettingsUtils.setAutoLocationReply(appContext, email, false)
                    SettingsUtils.setAutoWeather(appContext, email, false)
                }
            }
            null
        } catch (e: Exception) {
            e.message
        }
    }

    fun deleteSelectedChats() {
        viewModelScope.launch {
            val state = _uiState.value
            for (id in state.selectedChatIds) {
                val chat = state.chats.find { it.id == id } ?: continue
                deleteChatInternal(chat)?.let { error ->
                    _uiState.update { it.copy(error = error) }
                }
            }
            exitSelectionMode()
        }
    }

    fun deleteAccount(account: EmailAccount) {
        viewModelScope.launch {
            try {
                val attachments = messageRepository.getAttachmentsByAccount(account.id)
                for (attachment in attachments) {
                    try {
                        File(attachment.uri).delete()
                    } catch (_: Exception) {
                    }
                }
                val chats = chatRepository.getChatsByAccountSync(account.id)
                for (chat in chats) {
                    val messages = messageRepository.getMessagesByChatSync(chat.id)
                    for (message in messages) {
                        messageRepository.deleteAttachmentsByMessage(message.id)
                    }
                    messageRepository.deleteMessagesByChat(chat.id)
                    chatRepository.deleteChat(chat)
                }
                accountRepository.deleteAccountById(account.id)
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message) }
            }
        }
    }

    fun renewAccountEmailsForId(accountId: Long) {
        viewModelScope.launch {
            val account = accountRepository.getAccountById(accountId) ?: return@launch
            renewAccountEmails(account)
        }
    }

    fun renewAccountEmails(account: EmailAccount) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, error = null, syncProgress = null) }
            try {
                val attachments = messageRepository.getAttachmentsByAccount(account.id)
                for (attachment in attachments) {
                    try { File(attachment.uri).delete() } catch (_: Exception) {}
                }
                val chats = chatRepository.getChatsByAccountSync(account.id)
                for (chat in chats) {
                    val messages = messageRepository.getMessagesByChatSync(chat.id)
                    for (message in messages) {
                        messageRepository.deleteAttachmentsByMessage(message.id)
                    }
                    messageRepository.deleteMessagesByChat(chat.id)
                    chatRepository.deleteChat(chat)
                }
                syncStateDao.deleteByAccount(account.id)
                accountRepository.updateAccount(account.copy(lastSyncTimestamp = 0))
                // Bei "Erneuern" alle E-Mails laden, nicht nur Sync-Periode
                val periodStart = 0L
                // Collect the new incoming emails and post ONE notification (or a summary with the
                // count) at the end, instead of one notification per email (which flooded the
                // shade when a folder with many emails was imported).
                val newEmails = mutableListOf<NotificationHelper.NewEmailInfo>()
                // Download phase: ImapService reports per-folder progress (parsed / total).
                val onFetchProgress: (Int, Int) -> Unit = { loaded, total ->
                    _uiState.update { it.copy(syncProgress = SyncProgress(loaded, total)) }
                }
                val incoming = imapService.fetchNewMessages(account, periodStart, onProgress = onFetchProgress)
                com.mailchat.ai.AppLogger.log(appContext, "RENEW: fetched ${incoming.messages.size} incoming, ${incoming.errors.size} errors")
                // Processing phase (decrypt + insert): total is now known.
                val incomingTotal = incoming.messages.size
                incoming.messages.forEachIndexed { idx, fetchedMsg ->
                    processFetchedMessage(account, fetchedMsg)?.let { newEmails.add(it) }
                    _uiState.update { it.copy(syncProgress = SyncProgress(idx + 1, incomingTotal)) }
                }
                val sent = imapService.fetchSentMessages(account, periodStart, onProgress = onFetchProgress)
                com.mailchat.ai.AppLogger.log(appContext, "RENEW: fetched ${sent.messages.size} sent, ${sent.errors.size} errors")
                val sentTotal = sent.messages.size
                sent.messages.forEachIndexed { idx, fetchedMsg ->
                    processFetchedMessage(account, fetchedMsg)?.let { newEmails.add(it) }
                    _uiState.update { it.copy(syncProgress = SyncProgress(idx + 1, sentTotal)) }
                }
                NotificationHelper.postNewEmailNotifications(appContext, newEmails)
                // Refresh the home-screen widget once (instead of per email).
                if (newEmails.isNotEmpty()) {
                    try {
                        com.mailchat.widget.MailWidgetProvider.refreshAll(appContext)
                    } catch (_: Exception) {
                    }
                }
                val folderErrors = incoming.errors + sent.errors
                if (folderErrors.isNotEmpty()) {
                    _uiState.update { it.copy(error = folderErrors.joinToString("; ").take(300)) }
                }
                accountRepository.updateAccount(
                    account.copy(lastSyncTimestamp = System.currentTimeMillis())
                )
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message) }
            }
            _uiState.update { it.copy(isSyncing = false, syncProgress = null) }
        }
    }

    private suspend fun getOrCreateChat(
        email: String,
        account: EmailAccount,
        fetchedMsg: com.mailchat.network.FetchedMessage
    ): Chat {
        val participants = fetchedMsg.participants
        val isGroup = participants.size > 2
        val chatEmail = if (isGroup) participants.sorted().joinToString(";") else email
        val chatName = if (isGroup) {
            EmailGrouping.groupDisplayName(participants)
        } else {
            EmailGrouping.displayName(
                fetchedMsg.message.from.substringBefore('@'),
                email
            )
        }
        val existing = chatRepository.findByEmailOrAlias(chatEmail, account.id)
        if (existing != null) {
            // Only update the "last message" fields when this message is newer, so the overview
            // always shows the newest message's subject (regardless of IMAP return order).
            val isNewer = fetchedMsg.message.timestamp >= existing.lastMessageTimestamp
            val updated = existing.copy(
                lastMessageTimestamp = if (isNewer) fetchedMsg.message.timestamp else existing.lastMessageTimestamp,
                lastMessageBody = if (isNewer) fetchedMsg.message.body else existing.lastMessageBody,
                lastMessageSubject = if (isNewer) fetchedMsg.message.subject else existing.lastMessageSubject,
                unreadCount = if (fetchedMsg.isIncoming) existing.unreadCount + 1 else existing.unreadCount,
                backgroundImageUri = existing.backgroundImageUri ?: fetchedMsg.firstImageUri
            )
            chatRepository.updateChat(updated)
            return updated
        }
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
        return newChat.copy(id = id)
    }

    fun hideSelectedChats() {
        viewModelScope.launch {
            val ids = _uiState.value.selectedChatIds
            for (id in ids) {
                chatRepository.setChatHidden(id, true)
            }
            exitSelectionMode()
        }
    }

    fun showSelectedChats() {
        viewModelScope.launch {
            val ids = _uiState.value.selectedChatIds
            for (id in ids) {
                chatRepository.setChatHidden(id, false)
            }
            exitSelectionMode()
        }
    }

    fun setSpamCategoryOnSelected(category: String) {
        viewModelScope.launch {
            val ids = _uiState.value.selectedChatIds
            val senders = mutableSetOf<String>()
            for (id in ids) {
                val messages = messageRepository.getMessagesByChatSync(id)
                for (msg in messages) {
                    val isSpam = category != "" && category != "ham"
                    messageRepository.updateMessage(msg.copy(isSpam = isSpam, spamCategory = category))
                    if (msg.isIncoming) senders.add(msg.from.lowercase())
                }
            }
            // Persist the phishing decision as a blacklist entry (survives chat deletion).
            if (category == "phishing") {
                com.mailchat.util.SettingsUtils.addPhishingBlacklist(appContext, senders)
            } else if (category == "" || category == "ham") {
                com.mailchat.util.SettingsUtils.removePhishingBlacklist(appContext, senders)
            }
            exitSelectionMode()
        }
    }

    fun showHiddenChat(chat: Chat) {
        viewModelScope.launch {
            chatRepository.setChatHidden(chat.id, false)
        }
    }

    fun unimportantChat(chat: Chat) {
        viewModelScope.launch {
            chatRepository.setChatImportant(chat.id, false)
        }
    }

    /** Backwards-compatible entry point; the overview now uses the three-state cycle. */
    fun toggleImportantChat(chatId: Long) = cycleChatPinState(chatId)

    /** Neutral -> important -> favorite -> neutral, with independent limits of ten each. */
    fun cycleChatPinState(chatId: Long) {
        viewModelScope.launch {
            val fresh = chatRepository.getChatById(chatId) ?: return@launch
            val next = com.mailchat.data.model.nextChatPinState(fresh.favorite, fresh.important)
            when {
                next.important && !fresh.important -> {
                    if (chatRepository.getImportantCount() >=
                        com.mailchat.data.model.MAX_PINNED_CHATS_PER_TYPE
                    ) {
                        _uiState.update {
                            it.copy(error = appContext.getString(com.mailchat.R.string.important_limit))
                        }
                        return@launch
                    }
                    chatRepository.setChatImportant(chatId, true)
                    chatRepository.setChatFavorite(chatId, false)
                }
                next.favorite && !fresh.favorite -> {
                    if (chatRepository.getFavoriteCount() >=
                        com.mailchat.data.model.MAX_PINNED_CHATS_PER_TYPE
                    ) {
                        _uiState.update {
                            it.copy(error = appContext.getString(com.mailchat.R.string.favorites_limit))
                        }
                        return@launch
                    }
                    chatRepository.setChatFavorite(chatId, true)
                    chatRepository.setChatImportant(chatId, false)
                }
                else -> {
                    chatRepository.setChatFavorite(chatId, false)
                    chatRepository.setChatImportant(chatId, false)
                }
            }
            com.mailchat.util.ShortcutHelper.refreshShortcuts(appContext, chatRepository, contactService)
        }
    }

    /** Vertical swipe on the important row removes only the important pin. */
    fun unpinImportantChat(chatId: Long) {
        viewModelScope.launch {
            chatRepository.setChatImportant(chatId, false)
        }
    }

    /** Vertical swipe on the favorite row removes only the favorite pin. */
    fun unpinFavoriteChat(chatId: Long) {
        viewModelScope.launch {
            chatRepository.setChatFavorite(chatId, false)
            com.mailchat.util.ShortcutHelper.refreshShortcuts(appContext, chatRepository, contactService)
        }
    }

    fun deleteSingleChat(chat: Chat) {
        viewModelScope.launch {
            deleteChatInternal(chat)?.let { error ->
                _uiState.update { it.copy(error = error) }
            }
        }
    }

    fun favoriteSelectedChats() {
        val state = _uiState.value
        val selectedChats = state.selectedChatIds.mapNotNull { id ->
            state.chats.find { it.id == id }
        }
        viewModelScope.launch {
            val newFavorites = selectedChats.count { !it.favorite }
            if (chatRepository.getFavoriteCount() + newFavorites >
                com.mailchat.data.model.MAX_PINNED_CHATS_PER_TYPE
            ) {
                _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.favorites_limit)) }
                return@launch
            }
            for (chat in selectedChats) {
                chatRepository.setChatFavorite(chat.id, !chat.favorite)
                chatRepository.setChatImportant(chat.id, false)
            }
            com.mailchat.util.ShortcutHelper.refreshShortcuts(appContext, chatRepository, contactService)
            exitSelectionMode()
        }
    }

    fun importantSelectedChats() {
        val state = _uiState.value
        val selectedChats = state.selectedChatIds.mapNotNull { id ->
            state.chats.find { it.id == id }
        }
        viewModelScope.launch {
            val newImportant = selectedChats.count { !it.important }
            if (chatRepository.getImportantCount() + newImportant >
                com.mailchat.data.model.MAX_PINNED_CHATS_PER_TYPE
            ) {
                _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.important_limit)) }
                return@launch
            }
            for (chat in selectedChats) {
                chatRepository.setChatImportant(chat.id, !chat.important)
                chatRepository.setChatFavorite(chat.id, false)
            }
            com.mailchat.util.ShortcutHelper.refreshShortcuts(appContext, chatRepository, contactService)
            exitSelectionMode()
        }
    }

    fun updateAccountColor(account: EmailAccount, color: Int) {
        viewModelScope.launch {
            accountRepository.updateAccount(account.copy(avatarColor = color))
        }
    }

    fun openDeveloperChat(onResult: (Long) -> Unit) {
        viewModelScope.launch {
            try {
                val accounts = accountRepository.getAllAccounts().first()
                val account = accounts.firstOrNull() ?: return@launch
                val devEmail = "florescu@web.de"
                var chat = chatRepository.findByEmailOrAlias(devEmail, account.id)
                if (chat == null) {
                    val newChat = Chat(
                        participantEmail = devEmail,
                        participantName = "Developer JAEC",
                        accountId = account.id,
                        lastMessageTimestamp = System.currentTimeMillis()
                    )
                    val id = chatRepository.insertChat(newChat)
                    chat = newChat.copy(id = id)
                } else if (chat.participantName != "Developer JAEC") {
                    chatRepository.updateChat(chat.copy(participantName = "Developer JAEC"))
                    chat = chat.copy(participantName = "Developer JAEC")
                }
                onResult(chat.id)
            } catch (_: Exception) {}
        }
    }
}