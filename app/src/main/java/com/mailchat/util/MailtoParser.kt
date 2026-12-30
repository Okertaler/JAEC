package com.mailchat.util

import java.net.URLDecoder

data class MailtoData(
    val recipient: String,
    val subject: String,
    val body: String
)

/** Parses external mailto links without allowing header injection or unbounded input. */
object MailtoParser {
    fun parse(value: String?): MailtoData? {
        val raw = value?.trim() ?: return null
        if (!raw.startsWith("mailto:", ignoreCase = true)) return null
        val addressAndQuery = raw.substring("mailto:".length)
        val recipients = addressAndQuery.substringBefore('?')
            .split(',')
            .map { decode(it).trim() }
            .filter { it.isNotBlank() }
        if (recipients.isEmpty() || recipients.any { !isValidRecipient(it) }) return null

        val query = if (addressAndQuery.contains('?')) addressAndQuery.substringAfter('?') else ""
        val parameters = parseQuery(query)
        val subject = parameters["subject"].orEmpty()
        val body = parameters["body"].orEmpty()
        if (subject.contains('\r') || subject.contains('\n') || subject.length > 500) return null
        if (body.length > 1_000_000) return null
        return MailtoData(
            recipient = recipients.joinToString(","),
            subject = subject,
            body = body
        )
    }

    private fun isValidRecipient(value: String): Boolean =
        value.isNotBlank() && value.length <= 320 &&
            value.count { it == '@' } == 1 &&
            !value.startsWith('@') && !value.endsWith('@') &&
            value.none { it.isWhitespace() || it == ',' || it == ';' || it == '\r' || it == '\n' }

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
        value
    }
}
