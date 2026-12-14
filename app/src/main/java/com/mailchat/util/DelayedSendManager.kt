package com.mailchat.util

import com.mailchat.data.model.EmailAccount
import com.mailchat.network.BodyFormat
import com.mailchat.network.SmtpService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * An email that has been composed (and possibly encrypted) but is scheduled to be sent later.
 *
 * The local chat copy is inserted immediately (with an empty [localMessageId] messageId) so the
 * message shows up in the chat with a countdown; the actual SMTP send happens when
 * [scheduledTime] is reached. The user can cancel the send before then ([DelayedSendManager.cancel]).
 */
data class PendingSend(
    val id: String,
    val chatId: Long,
    /** Local DB id of the chat copy of this message ("" messageId until actually sent). */
    val localMessageId: Long,
    val account: EmailAccount,
    val to: String,
    val subject: String,
    val body: String,
    val attachments: List<File>,
    val extraHeaders: Map<String, String>,
    val cc: String,
    val bcc: String,
    val bodyFormat: BodyFormat,
    val isEncrypted: Boolean,
    /** Epoch millis when the email should be sent. */
    val scheduledTime: Long,
    /** The raw compose text (without quote/signature), restored when the send is stopped. */
    val composeText: String,
    /** The plain subject (before encryption), restored to the subject field when the send is stopped. */
    val composeSubject: String
)

/** What happened to a pending send (observed by the ViewModels for DB/UI cleanup). */
sealed class PendingSendEvent {
    data class Sent(val send: PendingSend, val messageId: String) : PendingSendEvent()
    data class Failed(val send: PendingSend, val error: String) : PendingSendEvent()
    data class Cancelled(val send: PendingSend) : PendingSendEvent()

    /** The send failed because the device was offline: it was moved to the persistent
     *  outbox and will be sent automatically once back online. */
    data class Queued(val send: PendingSend) : PendingSendEvent()
}

/**
 * In-memory queue of delayed sends. Survives ViewModel recreation (process lifetime) so the
 * countdown keeps ticking when the user navigates between chats. Pending sends are NOT persisted:
 * if the app process is killed, a scheduled send is dropped (the local chat copy stays with an
 * empty messageId and can be deleted by the user).
 */
object DelayedSendManager {

    private val pendingMap = ConcurrentHashMap<String, PendingSend>()
    private val jobs = ConcurrentHashMap<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Repository reference for the DB cleanup (Message-ID update on send, message deletion on
    // cancel). Set once by the first ChatDetailViewModel; the manager is a process-lifetime
    // singleton, so the cleanup happens even when no ViewModel is alive anymore.
    private var messageRepository: com.mailchat.data.repository.MessageRepository? = null

    fun setMessageRepository(repository: com.mailchat.data.repository.MessageRepository) {
        messageRepository = repository
    }

    // Application context for the offline outbox (queueing a delayed send that failed
    // because there was no connection). Set once by the first ChatDetailViewModel.
    private var applicationContext: android.content.Context? = null

    fun setApplicationContext(context: android.content.Context) {
        applicationContext = context.applicationContext
    }

    private val _events = MutableSharedFlow<PendingSendEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<PendingSendEvent> = _events.asSharedFlow()

    private val _pending = MutableStateFlow<Map<String, PendingSend>>(emptyMap())
    /** All currently pending sends (snapshot, updated on every change). */
    val pending: StateFlow<Map<String, PendingSend>> = _pending.asStateFlow()

    private fun refresh() {
        _pending.value = pendingMap.toMap()
    }

    /** Schedules [send] to be sent via [smtpService] at [PendingSend.scheduledTime]. */
    fun schedule(send: PendingSend, smtpService: SmtpService) {
        pendingMap[send.id] = send
        refresh()
        jobs[send.id] = scope.launch {
            val waitMs = (send.scheduledTime - System.currentTimeMillis()).coerceAtLeast(0L)
            if (waitMs > 0) delay(waitMs)
            pendingMap.remove(send.id)
            try {
                val messageId = smtpService.sendEmail(
                    account = send.account,
                    to = send.to,
                    subject = send.subject,
                    body = send.body,
                    attachments = send.attachments,
                    extraHeaders = send.extraHeaders,
                    cc = send.cc,
                    bcc = send.bcc,
                    bodyFormat = send.bodyFormat
                )
                // DB cleanup (independent of any ViewModel): give the local chat copy its
                // real Message-ID (it was empty while the send was pending).
                messageRepository?.let { repo ->
                    val local = repo.getMessageById(send.localMessageId)
                    if (local != null && local.messageId.isBlank()) {
                        repo.updateMessage(local.copy(messageId = messageId))
                    }
                }
                _events.tryEmit(PendingSendEvent.Sent(send, messageId))
            } catch (e: Exception) {
                // Offline mode: if the send failed because there is no connection, move it to
                // the persistent outbox instead of dropping it — it is sent automatically once
                // the device is back online.
                val ctx = applicationContext
                if (ctx != null && OutboxManager.isNetworkException(e)) {
                    val queued = runCatching {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            OutboxManager.queueFromPendingSend(ctx, send)
                        }
                    }.isSuccess
                    if (queued) {
                        _events.tryEmit(PendingSendEvent.Queued(send))
                        refresh()
                        return@launch
                    }
                }
                _events.tryEmit(PendingSendEvent.Failed(send, e.message ?: "Unknown error"))
            }
            refresh()
        }
    }

    /**
     * Cancels a pending send before it goes out. Deletes the local chat copy (DB cleanup,
     * independent of any ViewModel) and emits [PendingSendEvent.Cancelled] so the caller can
     * restore the compose text. Returns the cancelled send, or null when the id was unknown.
     */
    fun cancel(id: String): PendingSend? {
        val send = pendingMap.remove(id) ?: return null
        jobs.remove(id)?.cancel()
        messageRepository?.let { repo ->
            scope.launch {
                val local = repo.getMessageById(send.localMessageId)
                if (local != null) repo.deleteMessage(local)
            }
        }
        _events.tryEmit(PendingSendEvent.Cancelled(send))
        refresh()
        return send
    }

    /** The pending send for a local chat message id, if any. */
    fun forLocalMessage(localMessageId: Long): PendingSend? =
        pendingMap.values.firstOrNull { it.localMessageId == localMessageId }

    /** All pending sends of one chat (keyed by pending-send id). */
    fun pendingForChat(chatId: Long): Map<String, PendingSend> =
        pendingMap.filterValues { it.chatId == chatId }

    /** Creates a unique id for a new pending send. */
    fun newId(): String = UUID.randomUUID().toString()
}
