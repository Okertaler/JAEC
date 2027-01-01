package com.mailchat.network

import android.content.Context
import com.mailchat.data.model.EmailAccount
import com.mailchat.util.SettingsUtils
import com.mailchat.network.eas.EasMailService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Properties
import javax.mail.Authenticator
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.inject.Inject
import javax.inject.Singleton

/** How the email body should be transmitted. */
enum class BodyFormat {
    /** Plain text, sent as-is (text/plain). Used for encrypted bodies and the SMTP test. */
    PLAIN,

    /** Plain text that is rendered as simple HTML (paragraphs, line breaks) before sending. */
    PLAIN_AS_HTML,

    /** The body is already HTML (rich-text editor output) — sent as-is (text/html). */
    HTML
}

@Singleton
class SmtpService @Inject constructor(
    private val easMailService: EasMailService
) {

    private var appContext: Context? = null

    fun setContext(context: Context) {
        appContext = context
    }

    private fun resolveSmtpHost(account: EmailAccount): Pair<String, Int> {
        if (account.smtpHost.isNotBlank() && account.smtpPort > 0) {
            return account.smtpHost to account.smtpPort
        }
        val context = appContext
        if (context != null) {
            val provider = SettingsUtils.getSmtpProvider(context)
            if (provider.isNotBlank()) {
                return when (provider) {
                    "GMX" -> "mail.gmx.net" to 465
                    "Gmail" -> "smtp.gmail.com" to 587
                    "Web.de" -> "smtp.web.de" to 465
                    "T-Online" -> "smtp.t-online.de" to 465
                    "Outlook" -> "smtp-mail.outlook.com" to 587
                    else -> account.imapHost to account.smtpPort
                }
            }
        }
        return account.smtpHost.ifBlank { account.imapHost } to account.smtpPort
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
        if (account.isEas()) {
            return@withContext easMailService.sendEmail(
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
        if (listOf(subject, to, cc, bcc).any { it.contains('\r') || it.contains('\n') }) {
            throw IllegalArgumentException("Invalid SMTP header value")
        }
        extraHeaders.forEach { (name, value) ->
            if (!Regex("[A-Za-z0-9-]+").matches(name) || value.contains('\r') || value.contains('\n')) {
                throw IllegalArgumentException("Invalid SMTP extra header")
            }
        }
        val (host, port) = resolveSmtpHost(account)
        val properties = Properties().apply {
            put("mail.smtp.host", host)
            put("mail.smtp.port", port.toString())
            put("mail.smtp.auth", "true")
            // Do not rely on JavaMail's insecure default of disabling hostname verification.
            put("mail.smtp.ssl.checkserveridentity", "true")
            put("mail.smtp.ssl.protocols", TlsSecurity.javaMailProtocols())
            put("mail.smtp.socketFactory.fallback", "false")
            if (port == 465) {
                put("mail.smtp.ssl.enable", "true")
                put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory")
                put("mail.smtp.socketFactory.port", port.toString())
                put("mail.smtp.socketFactory.fallback", "false")
            } else {
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.starttls.required", "true")
            }
            put("mail.smtp.connectiontimeout", "15000")
            put("mail.smtp.timeout", "30000")
        }

        val session = Session.getInstance(
            properties,
            object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication =
                    PasswordAuthentication(account.username, account.passwordEncrypted)
            }
        )

        val isSmime = extraHeaders["X-MailChat-Encryption"]?.equals("S/MIME", ignoreCase = true) == true
        val isReadReceipt = extraHeaders["X-MailChat-Read-Receipt"]?.equals("report", ignoreCase = true) == true
        if (isSmime && attachments.isNotEmpty()) {
            throw IllegalArgumentException("S/MIME attachments must be encrypted before sending")
        }
        val message = when {
            isSmime -> {
                // The body contains base64-encoded DER from SmimeService. No plaintext or original
                // attachment can leak through this path.
                MimeMessageFactory.createSmime(
                    session = session,
                    account = account,
                    to = to,
                    subject = subject,
                    encryptedDer = java.util.Base64.getDecoder().decode(body),
                    extraHeaders = extraHeaders,
                    cc = cc,
                    bcc = bcc
                )
            }
            isReadReceipt -> MimeMessageFactory.createReadReceipt(
                session = session,
                account = account,
                to = to,
                subject = subject,
                originalMessageId = extraHeaders["In-Reply-To"]
                    ?: extraHeaders["X-MailChat-Original-Message-ID"]
                    ?: "",
                readerEmail = account.emailAddress,
                extraHeaders = extraHeaders
            )
            else -> MimeMessageFactory.create(
                session = session,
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

        message.saveChanges()
        if (isReadReceipt && !isSmime) {
            message.setHeader("Content-Type", "multipart/report; report-type=disposition-notification")
        }
        if (isSmime) {
            // saveChanges() may update data-handler headers; restore the S/MIME parameters.
            message.setHeader(
                "Content-Type",
                "application/pkcs7-mime; smime-type=enveloped-data; name=smime.p7m"
            )
            message.setHeader("Content-Transfer-Encoding", "base64")
            message.setHeader("Content-Disposition", "attachment; filename=smime.p7m")
        }
        Transport.send(message)
        message.messageID ?: ""
    }

    companion object {
        /** Escapes HTML special characters so plain text can be embedded safely in an HTML body. */
        fun escapeHtml(text: String): String = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        /**
         * Heuristic: does the text contain HTML markup produced by the rich-text editor
         * (formatting tags, lists, line breaks)? Used to decide whether a compose body is
         * already HTML or still plain text.
         */
        fun looksLikeHtml(text: String): Boolean =
            Regex("<\\s*(b|i|u|div|span|ul|ol|li|p|br|font|table|style)\\b", RegexOption.IGNORE_CASE)
                .containsMatchIn(text)
    }
}
