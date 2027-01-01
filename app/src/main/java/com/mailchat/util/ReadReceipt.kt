package com.mailchat.util

import javax.mail.Part
import javax.mail.internet.InternetAddress
import javax.mail.Message

/** RFC 3798 read-receipt helpers. No receipt is sent unless the user enabled the corresponding setting. */
object ReadReceipt {
    const val STATUS_REQUESTED = "requested"
    const val STATUS_READ = "read"
    const val STATUS_DECLINED = "declined"
    const val STATUS_FAILED = "failed"
    const val STATUS_UNKNOWN = "unknown"

    data class Received(
        val originalMessageId: String,
        val disposition: String,
        val finalRecipient: String,
        val sender: String
    )

    /** Standard header used by outgoing messages when the user enabled receipt requests. */
    fun requestHeaders(accountEmail: String): Map<String, String> {
        require(accountEmail.none { it == '\r' || it == '\n' }) { "Invalid receipt address" }
        return mapOf("Disposition-Notification-To" to accountEmail)
    }

    fun requestedFromHeaders(headers: Map<String, String>): Boolean =
        headers.keys.any { it.equals("Disposition-Notification-To", ignoreCase = true) }

    fun requestedBy(mail: Message): Boolean =
        mail.getHeader("Disposition-Notification-To")?.any { it.isNotBlank() } == true ||
            mail.getHeader("Return-Receipt-To")?.any { it.isNotBlank() } == true

    fun normalizeMessageId(value: String): String = value.trim().trim('<', '>').trim()

    /** Maps an MDN disposition to the local status. Only displayed/processed gets a green read check. */
    fun statusForDisposition(disposition: String): String {
        val value = disposition.trim().lowercase()
        return when {
            value.startsWith("displayed") || value.startsWith("processed") -> STATUS_READ
            value.startsWith("deleted") || value.startsWith("declined") -> STATUS_DECLINED
            value.startsWith("failed") -> STATUS_FAILED
            value.isBlank() -> STATUS_UNKNOWN
            else -> STATUS_UNKNOWN
        }
    }

    /**
     * Parses an incoming disposition-notification report. Ordinary replies also have In-Reply-To;
     * they are deliberately not treated as receipts unless a report/disposition marker is present.
     */
    fun parse(mail: Message): Received? {
        val contentType = mail.contentType.orEmpty().lowercase()
        val marker = header(mail, "X-MailChat-Read-Receipt")
        val hasReport = contentType.contains("multipart/report") &&
            contentType.contains("disposition-notification") ||
            dispositionParts(mail).isNotEmpty() || marker.equals("report", ignoreCase = true)
        val originalHeader = header(mail, "Original-Message-ID")
        val dispositionHeader = header(mail, "Disposition")
        if (!hasReport && originalHeader.isBlank() && dispositionHeader.isBlank()) return null

        val reportText = dispositionParts(mail).joinToString("\n")
        val originalMessageId = normalizeMessageId(
            originalHeader.ifBlank { valueAfterLabel(reportText, "Original-Message-ID") }
                .ifBlank { header(mail, "In-Reply-To") }
        )
        val disposition = dispositionHeader.ifBlank { valueAfterLabel(reportText, "Disposition") }
        if (originalMessageId.isBlank() && disposition.isBlank()) return null

        val finalRecipient = cleanAddress(
            header(mail, "Final-Recipient").ifBlank { valueAfterLabel(reportText, "Final-Recipient") }
        )
        val sender = mail.from?.firstOrNull()?.let { (it as? InternetAddress)?.address }.orEmpty()
        return Received(
            originalMessageId = originalMessageId,
            disposition = disposition,
            finalRecipient = finalRecipient,
            sender = sender
        )
    }

    private fun header(mail: Message, name: String): String =
        mail.getHeader(name)?.firstOrNull().orEmpty().trim()

    private fun valueAfterLabel(text: String, label: String): String =
        Regex("(?im)^\\s*${Regex.escape(label)}\\s*:\\s*([^\\r\\n]+)")
            .find(text)?.groupValues?.get(1)?.trim().orEmpty()

    private fun cleanAddress(value: String): String = value
        .substringAfter("mailto:")
        .substringAfter(';')
        .trim()
        .trim('<', '>')
        .trim()

    /** Extracts message/disposition-notification parts, including nested multipart reports. */
    private fun dispositionParts(part: Part): List<String> {
        return try {
            when {
                part.isMimeType("message/disposition-notification") ||
                    part.contentType?.startsWith("message/disposition-notification", ignoreCase = true) == true -> {
                    val content = part.content
                    val text = when (content) {
                        is String -> content
                        is ByteArray -> String(content, Charsets.UTF_8)
                        is java.io.InputStream -> content.use { String(it.readBytes(), Charsets.UTF_8) }
                        else -> part.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
                    }
                    listOf(text)
                }
                part.isMimeType("multipart/*") -> {
                    val multipart = part.content as? javax.mail.Multipart ?: return emptyList()
                    (0 until multipart.count).flatMap { dispositionParts(multipart.getBodyPart(it)) }
                }
                else -> emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
