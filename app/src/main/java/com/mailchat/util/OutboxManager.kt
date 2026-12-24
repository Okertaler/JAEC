package com.mailchat.util

import android.content.Context
import com.mailchat.data.database.MailchatDatabase
import com.mailchat.data.model.OutboxItem
import com.mailchat.network.BodyFormat
import com.mailchat.network.ImapService
import com.mailchat.network.SmtpService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The persistent outbox: emails that could not be sent because the device was offline.
 *
 * [queue] stores the final send artifacts (already encrypted when applicable) together
 * with the local chat copy; [flush] sends everything once the device is back online
 * (triggered by [NetworkMonitor] and on app start). A failed send stays in the queue and
 * is retried on the next online transition. Deleting the local chat message cancels the
 * queued email (foreign-key cascade).
 */
object OutboxManager {

    private val flushing = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Services set once from MailchatApp (process-lifetime singleton, same pattern as
    // DelayedSendManager.setMessageRepository).
    private var smtpService: SmtpService? = null
    private var imapService: ImapService? = null

    fun setServices(smtp: SmtpService, imap: ImapService) {
        smtpService = smtp
        imapService = imap
    }

    /** Queues an email for sending once back online. Returns the outbox row id. */
    suspend fun queue(
        context: Context,
        chatId: Long,
        accountId: Long,
        localMessageId: Long,
        recipient: String,
        subject: String,
        body: String,
        cc: String,
        bcc: String,
        bodyFormat: BodyFormat,
        extraHeaders: Map<String, String>,
        finalAttachments: List<File>,
        isEncrypted: Boolean
    ): Long {
        val db = MailchatDatabase.getInstance(context)
        return db.outboxDao().insert(
            OutboxItem(
                chatId = chatId,
                accountId = accountId,
                localMessageId = localMessageId,
                recipient = recipient,
                subject = subject,
                body = body,
                cc = cc,
                bcc = bcc,
                bodyFormat = bodyFormat.name,
                extraHeaders = serializeHeaders(extraHeaders),
                attachmentPaths = copyAttachmentsToOutboxDir(context, finalAttachments),
                isEncrypted = isEncrypted,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    /** Queues a delayed send that failed because the device was offline. */
    suspend fun queueFromPendingSend(context: Context, send: PendingSend) {
        val db = MailchatDatabase.getInstance(context)
        db.outboxDao().insert(
            OutboxItem(
                chatId = send.chatId,
                accountId = send.account.id,
                localMessageId = send.localMessageId,
                recipient = send.to,
                subject = send.subject,
                body = send.body,
                cc = send.cc,
                bcc = send.bcc,
                bodyFormat = send.bodyFormat.name,
                extraHeaders = serializeHeaders(send.extraHeaders),
                attachmentPaths = copyAttachmentsToOutboxDir(context, send.attachments),
                isEncrypted = send.isEncrypted,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * Sends all queued emails. No-op when offline or when a flush is already running.
     * Items that fail (and the device went offline again) stay queued for the next
     * online transition.
     */
    suspend fun flush(context: Context) {
        if (!NetworkMonitor.isOnline.value) return
        if (!flushing.compareAndSet(false, true)) return
        try {
            val db = MailchatDatabase.getInstance(context)
            val items = db.outboxDao().getAllOnce()
            if (items.isEmpty()) return
            val smtp = smtpService ?: return
            for (item in items) {
                val account = db.accountDao().getAccountById(item.accountId)?.let { acc ->
                    // The account password lives in Secrets (AccountRepository clears the DB
                    // column on insert/update), so resolve it the same way
                    // AccountRepository.withSecretPassword does. Without this the SMTP auth
                    // would run with an empty password, fail permanently, and the item would
                    // stay queued forever.
                    val secret = Secrets.getSecret(context, Secrets.accountPasswordKey(acc.id))
                    if (!secret.isNullOrBlank()) acc.copy(passwordEncrypted = secret) else acc
                }
                if (account == null) {
                    // Account was removed: drop the orphaned item.
                    db.outboxDao().deleteById(item.id)
                    continue
                }
                try {
                    val attachments = item.attachmentPaths.split("\n")
                        .filter { it.isNotBlank() }
                        .map { File(it) }
                        .filter { it.exists() }
                    val headers = deserializeHeaders(item.extraHeaders)
                    val messageId = smtp.sendEmail(
                        account = account,
                        to = item.recipient,
                        subject = item.subject,
                        body = item.body,
                        attachments = attachments,
                        extraHeaders = headers,
                        cc = item.cc,
                        bcc = item.bcc,
                        bodyFormat = runCatching { BodyFormat.valueOf(item.bodyFormat) }
                            .getOrDefault(BodyFormat.PLAIN)
                    )
                    // Give the local chat copy its real Message-ID (it was empty while queued).
                    val local = db.messageDao().getMessageById(item.localMessageId)
                    if (local != null && local.messageId.isBlank()) {
                        db.messageDao().updateMessage(local.copy(messageId = messageId))
                    }
                    db.outboxDao().deleteById(item.id)
                    // Encrypted send: replace the Sent-folder copy with the decrypted version
                    // (same as the immediate send path, with retries — the message may not be
                    // in the Sent folder yet). Runs detached so it does not block the flush.
                    if (item.isEncrypted && messageId.isNotBlank() &&
                        headers["X-MailChat-Encryption"]?.equals("S/MIME", ignoreCase = true) != true &&
                        com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackEnabled(context)
                    ) {
                        val imap = imapService
                        if (imap != null) {
                            val acc = account
                            val mid = messageId
                            scope.launch {
                                kotlinx.coroutines.delay(5000)
                                for (attempt in 1..4) {
                                    val ok = runCatching { imap.replaceSentMessageWithDecrypted(acc, mid) }
                                        .getOrDefault(false)
                                    if (ok) break
                                    kotlinx.coroutines.delay(10000)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Log the failure so a stuck queue can be diagnosed from the app log.
                    com.mailchat.ai.AppLogger.log(
                        context,
                        "Outbox flush: send failed for item ${item.id} (${item.recipient}): ${e.message}"
                    )
                    if (!NetworkMonitor.isOnline.value) {
                        // Connection dropped mid-flush: keep the rest queued.
                        break
                    }
                    db.outboxDao().markFailed(item.id, e.message ?: "Unknown error")
                }
            }
        } finally {
            flushing.set(false)
        }
    }

    /**
     * True when the exception (or any cause) is a network/connectivity problem.
     *
     * Two checks: the exception type (java.net.*, SSL) and the message text. The message
     * check is essential for Jakarta Mail: a failed SMTP connection is wrapped in a
     * MailConnectException ("Couldn't connect to host, port: ...") whose underlying
     * IOException is NOT chained as the Throwable cause (the mail library hides it in its
     * own nextException field), so the type check alone would miss it. Matching the
     * well-known connection-failure messages ensures such a send is queued instead of
     * surfaced as an error.
     */
    fun isNetworkException(e: Throwable): Boolean {
        var cur: Throwable? = e
        while (cur != null) {
            when (cur) {
                is java.net.UnknownHostException,
                is java.net.ConnectException,
                is java.net.SocketTimeoutException,
                is java.net.SocketException,
                is java.net.NoRouteToHostException,
                is javax.net.ssl.SSLException -> return true
            }
            val msg = cur.message?.lowercase()
            if (msg != null && NETWORK_FAILURE_PATTERNS.any { msg.contains(it) }) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    /**
     * Message fragments that indicate a connectivity problem (matched case-insensitively
     * against the exception and each cause's message). Deliberately narrow: they must not
     * match permanent errors like "Authentication failed", "Invalid address" or
     * "Unable to relay", which should surface as an error instead of being queued.
     */
    private val NETWORK_FAILURE_PATTERNS = listOf(
        "connect to host",        // Jakarta Mail: "Couldn't connect to host, port: ..."
        "connection refused",
        "failed to connect",
        "connection reset",
        "connection timed out",
        "connect timed out",
        "timed out",
        "i/o error",
        "network is unreachable",
        "network is down",
        "no route to host",
        "unable to resolve host",
        "unknown host"
    )

    /**
     * Copies the final attachment files to a persistent directory (cacheDir can be cleared
     * by the system) and returns their newline-separated paths.
     */
    private fun copyAttachmentsToOutboxDir(context: Context, files: List<File>): String {
        if (files.isEmpty()) return ""
        val dir = File(context.filesDir, "outbox_attachments").apply { mkdirs() }
        val paths = mutableListOf<String>()
        for (f in files) {
            try {
                val dest = File(dir, "${System.currentTimeMillis()}_${f.name}")
                f.copyTo(dest, overwrite = true)
                paths.add(dest.absolutePath)
            } catch (_: Exception) {
                // Skip unreadable attachments rather than failing the whole queue.
            }
        }
        return paths.joinToString("\n")
    }

    private fun serializeHeaders(headers: Map<String, String>): String =
        headers.entries.joinToString("\n") { "${it.key}=${it.value}" }

    private fun deserializeHeaders(raw: String): Map<String, String> =
        raw.split("\n")
            .filter { it.contains("=") }
            .associate {
                val idx = it.indexOf("=")
                it.substring(0, idx) to it.substring(idx + 1)
            }
}