package com.mailchat.util

import java.net.URLDecoder

/** The mailto: action encoded in a List-Unsubscribe header. */
data class NewsletterUnsubscribeMailto(
    val recipient: String,
    val subject: String,
    val body: String
)

/** Parses the mailto: form of RFC 8377 List-Unsubscribe without opening an email client. */
object NewsletterUnsubscribe {

    private const val MAILTO_PREFIX = "mailto:"
    private const val DEFAULT_SUBJECT = "Unsubscribe"

    /**
     * Returns the recipient and optional subject/body for a mailto: entry, or null for another
     * scheme or an unsafe/invalid address. Only one recipient is accepted; a newsletter header
     * must not turn into an unexpected multi-recipient email.
     */
    fun parseMailto(header: String): NewsletterUnsubscribeMailto? {
        val value = header.trim().trim('<', '>').trim()
        if (!value.startsWith(MAILTO_PREFIX, ignoreCase = true)) return null

        val addressAndQuery = value.substring(MAILTO_PREFIX.length)
        val recipient = addressAndQuery.substringBefore('?').trim()
        if (!isValidRecipient(recipient)) return null

        val query = if (addressAndQuery.contains('?')) {
            addressAndQuery.substringAfter('?')
        } else {
            ""
        }
        val parameters = parseQuery(query)
        val subject = parameters["subject"]?.takeIf { it.isNotBlank() } ?: DEFAULT_SUBJECT
        if (subject.contains('\r') || subject.contains('\n')) return null

        return NewsletterUnsubscribeMailto(
            recipient = recipient,
            subject = subject,
            body = parameters["body"].orEmpty()
        )
    }

    private fun isValidRecipient(value: String): Boolean =
        value.isNotBlank() &&
            value.count { it == '@' } == 1 &&
            !value.startsWith('@') &&
            !value.endsWith('@') &&
            value.none { it.isWhitespace() || it == ',' || it == ';' } &&
            !value.contains('\r') &&
            !value.contains('\n')

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        query.split('&').forEach { part ->
            val key = decode(part.substringBefore('='))
            if (key.equals("subject", ignoreCase = true) || key.equals("body", ignoreCase = true)) {
                result[key.lowercase()] = decode(part.substringAfter('=', ""))
            }
        }
        return result
    }

    private fun decode(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: Exception) {
        // Keep a malformed escape sequence as literal text; SMTP still validates the final
        // subject and recipient before anything is sent.
        value
    }
}
