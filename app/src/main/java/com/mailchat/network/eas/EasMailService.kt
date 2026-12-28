package com.mailchat.network.eas

import android.content.Context
import com.mailchat.data.model.Attachment
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.model.Message
import com.mailchat.network.BodyFormat
import com.mailchat.network.FetchedMessage
import com.mailchat.network.FetchResult
import com.mailchat.network.MimeMessageFactory
import com.mailchat.util.Secrets
import com.mailchat.util.normalizeWhitespace
import com.mailchat.util.sanitizeFileName
import com.mailchat.util.stripHtml
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.Base64
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import javax.mail.Part
import javax.mail.Session
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Maps EAS mail to JAEC's existing Room models and sends prepared MIME through EAS. */
@Singleton
class EasMailService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val easService: EasService
) {

    private fun passwordFor(account: EmailAccount): String =
        account.passwordEncrypted.ifBlank {
            Secrets.getSecret(context, Secrets.accountPasswordKey(account.id)).orEmpty()
        }

    suspend fun listFolders(account: EmailAccount): List<String> = withContext(Dispatchers.IO) {
        easService.createClient(account, passwordFor(account)).listFolders().map { it.name }
    }

    suspend fun fetchNewMessages(
        account: EmailAccount,
        sinceTimestamp: Long,
        maxMessages: Int = 100_000,
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): FetchResult = fetchFolder(
        account = account,
        incoming = true,
        sinceTimestamp = sinceTimestamp,
        maxMessages = maxMessages,
        onProgress = onProgress
    )

    suspend fun fetchSentMessages(
        account: EmailAccount,
        sinceTimestamp: Long,
        maxMessages: Int = 100_000,
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): FetchResult = fetchFolder(
        account = account,
        incoming = false,
        sinceTimestamp = sinceTimestamp,
        maxMessages = maxMessages,
        onProgress = onProgress
    )

    private suspend fun fetchFolder(
        account: EmailAccount,
        incoming: Boolean,
        sinceTimestamp: Long,
        maxMessages: Int,
        onProgress: ((loaded: Int, total: Int) -> Unit)?
    ): FetchResult = withContext(Dispatchers.IO) {
        val client = easService.createClient(account, passwordFor(account))
        val folders = client.listFolders()
        val folder = if (incoming) {
            folders.firstOrNull { it.type == 2 }
                ?: folders.firstOrNull { it.name.equals("Inbox", ignoreCase = true) }
        } else {
            folders.firstOrNull { it.type == 5 }
                ?: folders.firstOrNull { it.name.contains("sent", ignoreCase = true) }
        }
        if (folder == null) {
            return@withContext if (incoming) {
                FetchResult(emptyList(), listOf("EAS Inbox folder was not found"))
            } else {
                FetchResult(emptyList())
            }
        }

        val messages = mutableListOf<FetchedMessage>()
        val errors = mutableListOf<String>()
        var syncKey = "0"
        var pages = 0
        var firstRequest = true
        // The first Sync bootstrap returns a fresh key. Process its items as well, then fetch
        // the actual collection page(s), following MoreAvailable until the folder is complete.
        while (pages < 20) {
            val result = client.syncFolder(folder.id, syncKey)
            syncKey = result.syncKey
            if (firstRequest && syncKey == "0" && result.added.isEmpty() && result.changed.isEmpty()) {
                errors.add("EAS Sync did not return a usable SyncKey")
                break
            }
            val items = (result.added + result.changed).take((maxMessages - messages.size).coerceAtLeast(0))
            for (item in items) {
                if (messages.size >= maxMessages) break
                try {
                    val fetched = client.fetchItem(folder.id, item.serverId)
                    val message = toFetchedMessage(account, item, fetched, incoming)
                    if (sinceTimestamp <= 0 || message.message.timestamp >= sinceTimestamp) {
                        messages.add(message)
                        onProgress?.invoke(messages.size, items.size)
                    }
                } catch (e: Exception) {
                    errors.add("${item.serverId}: ${e.message}")
                }
            }
            val continueAfterBootstrap = firstRequest
            firstRequest = false
            pages++
            // Always perform one additional request after the bootstrap, even when it returned
            // no items and MoreAvailable is absent. Later pages stop at MoreAvailable=false.
            if ((!continueAfterBootstrap && !result.moreAvailable) || messages.size >= maxMessages) break
        }
        FetchResult(messages, errors)
    }

    private fun toFetchedMessage(
        account: EmailAccount,
        item: EasSyncItem,
        fetched: EasFetchedItem,
        incoming: Boolean
    ): FetchedMessage {
        val mimeBody = fetched.bodies.firstOrNull { it.type == 4 && it.data != null }
        val mime = mimeBody?.let { parseMime(it.data!!) }
        val plainText = StringBuilder()
        val htmlText = StringBuilder()
        val attachments = mutableListOf<Attachment>()
        if (mime != null) {
            collectMime(mime, plainText, htmlText, attachments, account, item.serverId)
        } else {
            val body = fetched.bodies.firstOrNull()
            val text = body?.text ?: body?.data?.toString(Charsets.UTF_8).orEmpty()
            if (body?.type == 2) htmlText.append(text) else plainText.append(text)
        }

        val fromAddresses = addresses(item.fields["Email.From"] ?: mime?.from?.joinToString(",") { it.toString() })
        val toAddresses = addresses(item.fields["Email.To"] ?: mime?.getRecipients(javax.mail.Message.RecipientType.TO)?.joinToString(",") { it.toString() })
        val ccAddresses = addresses(item.fields["Email.Cc"] ?: mime?.getRecipients(javax.mail.Message.RecipientType.CC)?.joinToString(",") { it.toString() })
        val from = fromAddresses.firstOrNull()?.address
            ?: item.fields["Email.From"].orEmpty()
        val to = toAddresses.firstOrNull()?.address
            ?: item.fields["Email.To"].orEmpty()
        val participant = if (incoming) from else to.ifBlank { account.emailAddress }
        val participants = (fromAddresses + toAddresses + ccAddresses)
            .map { it.address.lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
        val bodyFull = if (htmlText.isNotBlank()) htmlText.toString() else plainText.toString()
        val plainBody = if (htmlText.isNotBlank()) bodyFull.stripHtml() else bodyFull
        val timestamp = parseDate(item.fields["Email.DateReceived"])
            ?: mime?.sentDate?.time
            ?: System.currentTimeMillis()
        val messageId = mime?.messageID?.takeIf { it.isNotBlank() }
            ?: item.fields["Email.InternetMessageId"]
            ?: "eas-${item.serverId}"
        val message = Message(
            chatId = 0,
            accountId = account.id,
            from = if (incoming) from else account.emailAddress,
            subject = mime?.subject ?: item.fields["Email.Subject"].orEmpty(),
            body = plainBody.normalizeWhitespace(),
            bodyFull = bodyFull,
            timestamp = timestamp,
            isRead = if (incoming) item.fields["Email.Read"] == "1" else true,
            isIncoming = incoming,
            messageId = messageId,
            isEncrypted = false
        )
        return FetchedMessage(
            message = message,
            attachments = attachments,
            firstImageUri = attachments.firstOrNull { it.isImage }?.uri,
            participantEmail = participant,
            isIncoming = incoming,
            participants = participants
        )
    }

    private fun parseMime(data: ByteArray): MimeMessage? = try {
        MimeMessage(Session.getInstance(Properties()), ByteArrayInputStream(data))
    } catch (_: Exception) {
        // Some servers return a textual body despite advertising MIME. Let the caller use the
        // textual fallback instead of losing the whole message.
        null
    }

    private fun collectMime(
        part: Part,
        plain: StringBuilder,
        html: StringBuilder,
        attachments: MutableList<Attachment>,
        account: EmailAccount,
        messageKey: String
    ) {
        if (part.isMimeType("multipart/*")) {
            val content = part.content
            if (content is MimeMultipart) {
                for (index in 0 until content.count) {
                    collectMime(content.getBodyPart(index), plain, html, attachments, account, messageKey)
                }
            }
            return
        }
        val fileName = part.fileName
        val disposition = part.disposition
        val isAttachment = fileName != null || disposition.equals(Part.ATTACHMENT, ignoreCase = true)
        if (isAttachment) {
            val safeName = (fileName ?: "attachment.bin").sanitizeFileName()
            val mimeType = part.contentType?.substringBefore(';')?.ifBlank { "application/octet-stream" }
                ?: "application/octet-stream"
            val directory = File(context.filesDir, "attachments").apply { mkdirs() }
            val target = File(
                directory,
                "eas-${account.id}-${messageKey.hashCode()}-${attachments.size}-${safeName}"
            )
            part.inputStream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            attachments.add(
                Attachment(
                    fileName = safeName,
                    mimeType = mimeType,
                    uri = target.absolutePath,
                    isImage = mimeType.startsWith("image/"),
                    sizeBytes = target.length(),
                    sortOrder = attachments.size,
                    contentId = part.getHeader("Content-ID")?.firstOrNull().orEmpty()
                )
            )
            return
        }
        if (part.isMimeType("text/plain")) {
            plain.append(part.content?.toString().orEmpty())
        } else if (part.isMimeType("text/html")) {
            html.append(part.content?.toString().orEmpty())
        } else if (part.isMimeType("message/rfc822")) {
            val nested = part.content
            if (nested is MimeMessage) {
                collectMime(nested, plain, html, attachments, account, messageKey)
            }
        }
    }

    private fun addresses(value: String?): List<InternetAddress> {
        if (value.isNullOrBlank()) return emptyList()
        return value.split(';').flatMap { part ->
            try {
                InternetAddress.parse(part).filter { it.address.isNotBlank() }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun parseDate(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(value).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            try {
                java.time.Instant.parse(value).toEpochMilli()
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    suspend fun sendEmail(
        account: EmailAccount,
        to: String,
        subject: String,
        body: String,
        attachments: List<File> = emptyList(),
        extraHeaders: Map<String, String> = emptyMap(),
        cc: String = "",
        bcc: String = "",
        bodyFormat: BodyFormat = BodyFormat.PLAIN
    ): String = withContext(Dispatchers.IO) {
        val isSmime = extraHeaders["X-MailChat-Encryption"]?.equals("S/MIME", ignoreCase = true) == true
        val mime = if (isSmime) {
            MimeMessageFactory.createSmime(
                account = account,
                to = to,
                subject = subject,
                encryptedDer = Base64.getDecoder().decode(body),
                extraHeaders = extraHeaders,
                cc = cc,
                bcc = bcc
            )
        } else {
            MimeMessageFactory.create(
                account = account,
                to = to,
                subject = subject,
                body = body,
                attachments = attachments,
                extraHeaders = extraHeaders,
                cc = cc,
                bcc = bcc,
                bodyFormat = bodyFormat
            )
        }
        val output = ByteArrayOutputStream()
        mime.writeTo(output)
        val client = easService.createClient(account, passwordFor(account))
        client.sendMail(output.toByteArray(), saveInSentItems = true)
        mime.messageID.orEmpty()
    }
}
