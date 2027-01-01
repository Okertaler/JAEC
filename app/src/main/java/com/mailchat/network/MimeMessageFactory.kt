package com.mailchat.network

import com.mailchat.data.model.EmailAccount
import java.io.File
import java.util.Properties
import javax.mail.Message
import javax.mail.Session
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeBodyPart
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart
import javax.mail.util.ByteArrayDataSource
import javax.activation.DataHandler

/** Builds the plaintext MIME entity used by both normal SMTP and S/MIME encryption. */
object MimeMessageFactory {

    fun create(
        session: Session = Session.getInstance(Properties()),
        account: EmailAccount,
        to: String,
        subject: String,
        body: String,
        attachments: List<File> = emptyList(),
        extraHeaders: Map<String, String> = emptyMap(),
        cc: String = "",
        bcc: String = "",
        bodyFormat: BodyFormat = BodyFormat.PLAIN
    ): MimeMessage {
        return MimeMessage(session).apply {
            setFrom(InternetAddress(account.emailAddress))
            setRecipients(Message.RecipientType.TO, InternetAddress.parse(to))
            if (cc.isNotBlank()) setRecipients(Message.RecipientType.CC, InternetAddress.parse(cc))
            if (bcc.isNotBlank()) setRecipients(Message.RecipientType.BCC, InternetAddress.parse(bcc))
            setSubject(subject, "UTF-8")
            extraHeaders.forEach { (name, value) -> setHeader(name, value) }

            val (bodyToSend, contentType) = when (bodyFormat) {
                BodyFormat.PLAIN -> body to "text/plain"
                BodyFormat.PLAIN_AS_HTML -> plainTextToHtml(body) to "text/html"
                BodyFormat.HTML -> wrapHtmlDocument(body) to "text/html"
            }
            if (attachments.isNotEmpty()) {
                val multipart = MimeMultipart()
                val textPart = MimeBodyPart()
                textPart.setContent(bodyToSend, "$contentType; charset=UTF-8")
                multipart.addBodyPart(textPart)
                for (file in attachments) {
                    val part = MimeBodyPart()
                    part.attachFile(file)
                    part.setFileName(ensureFileSuffix(file))
                    multipart.addBodyPart(part)
                }
                setContent(multipart)
            } else {
                setContent(bodyToSend, "$contentType; charset=UTF-8")
            }
            saveChanges()
        }
    }

    /** Creates an RFC 3798 disposition-notification report for a read receipt. */
    fun createReadReceipt(
        session: Session = Session.getInstance(Properties()),
        account: EmailAccount,
        to: String,
        subject: String,
        originalMessageId: String,
        readerEmail: String,
        disposition: String = "displayed",
        extraHeaders: Map<String, String> = emptyMap()
    ): MimeMessage {
        val normalizedId = originalMessageId.trim().let { if (it.startsWith("<")) it else "<$it>" }
        val message = create(
            session = session,
            account = account,
            to = to,
            subject = subject,
            body = "",
            extraHeaders = extraHeaders + mapOf("X-MailChat-Read-Receipt" to "report")
        )
        val report = MimeMultipart("report")
        val humanPart = MimeBodyPart().apply {
            setContent("The email was read.", "text/plain; charset=UTF-8")
        }
        val notificationPart = MimeBodyPart().apply {
            setContent(
                buildString {
                    appendLine("Reporting-UA: JAEC-Mailchat")
                    appendLine("Original-Recipient: rfc822; $readerEmail")
                    appendLine("Final-Recipient: rfc822; $readerEmail")
                    appendLine("Original-Message-ID: $normalizedId")
                    appendLine("Disposition: $disposition")
                },
                "message/disposition-notification"
            )
        }
        report.addBodyPart(humanPart)
        report.addBodyPart(notificationPart)
        message.setContent(report)
        message.saveChanges()
        // Transport.send() may call saveChanges() again; keep the report parameter explicit.
        message.setHeader("Content-Type", "multipart/report; report-type=disposition-notification")
        return message
    }

    /** Creates the outer S/MIME message from an already encrypted CMS DER value. */
    fun createSmime(
        session: Session = Session.getInstance(Properties()),
        account: EmailAccount,
        to: String,
        subject: String,
        encryptedDer: ByteArray,
        extraHeaders: Map<String, String> = emptyMap(),
        cc: String = "",
        bcc: String = ""
    ): MimeMessage {
        val message = create(
            session = session,
            account = account,
            to = to,
            subject = subject,
            body = "",
            attachments = emptyList(),
            extraHeaders = extraHeaders,
            cc = cc,
            bcc = bcc,
            bodyFormat = BodyFormat.PLAIN
        )
        message.setDataHandler(DataHandler(ByteArrayDataSource(encryptedDer, "application/pkcs7-mime")))
        message.saveChanges()
        setSmimeHeaders(message)
        return message
    }

    private fun setSmimeHeaders(message: MimeMessage) {
        message.setHeader(
            "Content-Type",
            "application/pkcs7-mime; smime-type=enveloped-data; name=smime.p7m"
        )
        message.setHeader("Content-Transfer-Encoding", "base64")
        message.setHeader("Content-Disposition", "attachment; filename=smime.p7m")
    }

    /** Converts a plain-text body into simple HTML without changing its meaning. */
    fun plainTextToHtml(text: String): String {
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val paragraphs = escaped
            .split(Regex("\n{2,}"))
            .filter { it.isNotBlank() }
            .joinToString("</p>\n<p>") { it.replace("\n", "<br>") }
        return "<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\"></head>" +
            "<body style=\"font-family:Arial,Helvetica,sans-serif;font-size:14px;line-height:1.5;color:#222222;\">" +
            "<p>$paragraphs</p></body></html>"
    }

    fun wrapHtmlDocument(fragment: String): String {
        if (fragment.contains("<html", ignoreCase = true)) return fragment
        return "<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\"></head>" +
            "<body style=\"font-family:Arial,Helvetica,sans-serif;font-size:14px;line-height:1.5;color:#222222;\">" +
            fragment + "</body></html>"
    }

    private fun ensureFileSuffix(file: File): String {
        val name = file.name
        val dotIndex = name.lastIndexOf('.')
        return if (dotIndex > 0 && dotIndex < name.length - 1) name
        else {
            val ext = extensionForFile(file)
            if (ext.isBlank()) name else "$name.$ext"
        }
    }

    private fun extensionForFile(file: File): String = try {
        extensionForMime(java.net.URLConnection.guessContentTypeFromName(file.name))
    } catch (_: Exception) {
        ""
    }

    private fun extensionForMime(mime: String?): String = when {
        mime == null -> ""
        mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
        mime.contains("png") -> "png"
        mime.contains("gif") -> "gif"
        mime.contains("webp") -> "webp"
        mime.contains("pdf") -> "pdf"
        mime.contains("msword") -> "doc"
        mime.contains("ms-excel") -> "xls"
        mime.contains("mspowerpoint") -> "ppt"
        mime.contains("zip") -> "zip"
        mime.contains("plain") -> "txt"
        mime.contains("html") -> "html"
        else -> ""
    }
}
