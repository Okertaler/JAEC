package com.mailchat.util

import com.mailchat.service.ContactDetails

/** A generated AI reply that is shown for confirmation before it changes the compose fields. */
data class AiReplyDraft(
    val subject: String,
    val body: String
)

/** Parsing and name-aware formatting for AI-generated email replies. */
object AiReplyFormatter {
    private val subjectLine = Regex("(?m)^SUBJECT:[ \\t]*(.*)$")
    private val bodyLine = Regex("(?m)^BODY:[ \\t]*")

    /** Parses the SUBJECT/BODY response format used by the AI email-reply service. */
    fun parse(result: String, fallbackSubject: String): AiReplyDraft {
        val bodyMatch = bodyLine.find(result) ?: return AiReplyDraft(fallbackSubject, result.trim())
        val subject = subjectLine.find(result)?.groupValues?.get(1)?.trim()
            .orEmpty().ifBlank { fallbackSubject }
        val body = result.substring(bodyMatch.range.last + 1).trim()
        return AiReplyDraft(subject = subject, body = body)
    }

    /**
     * Adds a name fallback for contacts and accounts that only have a display name. The account
     * display name is often just an email address; in that case the name fields stay empty and
     * the formatter uses the available display name/email instead of inventing a name.
     */
    fun withNameFallback(details: ContactDetails): ContactDetails {
        if (details.givenName.isNotBlank() && details.familyName.isNotBlank()) return details
        val displayName = details.displayName.trim()
        if (displayName.isBlank() || displayName.contains("@")) return details
        val parts = displayName.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return details
        return details.copy(
            givenName = details.givenName.ifBlank { parts.first() },
            familyName = details.familyName.ifBlank { parts.drop(1).joinToString(" ") }
        )
    }

    /**
     * Adds the requested recipient greeting and sender signature. The AI is asked to return only
     * the reply body, so these blocks are added exactly once by the app.
     *
     * Formal German replies use the recipient's family name ($NACHNAME), personal replies use
     * the recipient's given name ($VORNAME). The signature always uses the sender account's
     * given and family name, never the recipient's names.
     */
    fun formatBody(
        generatedBody: String,
        tone: String,
        recipient: ContactDetails,
        sender: ContactDetails,
        language: String,
        address: String = "auto"
    ): String {
        val formal = when (address) {
            "formal" -> true
            "informal" -> false
            else -> tone == "formal" || tone == "strict"
        }
        val neutral = address == "auto" && tone == "neutral"
        val recipientName = if (formal) {
            recipient.familyName.ifBlank { recipient.displayName }.ifBlank { recipient.email }
        } else {
            recipient.givenName.ifBlank { recipient.displayName }.ifBlank { recipient.email }
        }
        val senderName = listOf(sender.givenName, sender.familyName)
            .joinToString(" ")
            .trim()
            .ifBlank { sender.displayName }
            .ifBlank { sender.email }
        val german = language == "de"
        val greeting = when {
            german && formal -> "Sehr geehrte/r $recipientName,"
            german && neutral -> "Guten Tag $recipientName,"
            german -> "Hallo $recipientName,"
            formal -> "Dear $recipientName,"
            neutral -> "Hello $recipientName,"
            else -> "Hi $recipientName,"
        }
        val closing = when {
            german && formal -> "Mit freundlichen Grüßen"
            german && neutral -> "Mit freundlichen Grüßen"
            german -> "Viele Grüße"
            formal -> "Kind regards"
            neutral -> "Kind regards"
            else -> "Best regards"
        }
        val body = cleanGeneratedBody(generatedBody)
        return buildString {
            append(greeting)
            if (body.isNotBlank()) {
                append("\n\n")
                append(body)
            }
            if (senderName.isNotBlank()) {
                append("\n\n")
                append(closing)
                append("\n")
                append(senderName)
            }
        }
    }

    private val salutationPrefix = Regex(
        "^(hallo|hi|hey|dear|sehr geehrte|guten tag|good (morning|afternoon|evening))\\b",
        RegexOption.IGNORE_CASE
    )
    private val closingLines = setOf(
        "liebe grüße",
        "viele grüße",
        "mit freundlichen grüßen",
        "mit besten grüßen",
        "herzliche grüße",
        "kind regards",
        "best regards",
        "regards"
    )

    private fun isSalutation(line: String): Boolean = salutationPrefix.containsMatchIn(line.trim())

    private fun isClosing(line: String): Boolean =
        line.trim().trimEnd(',').lowercase() in closingLines

    private fun hasPlaceholder(line: String): Boolean =
        line.contains("\$VORNAME") || line.contains("\$NACHNAME")

    /** Short name/placeholder lines and closing lines belong to a trailing signature block. */
    private fun isSignatureRegion(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.isEmpty() || isClosing(trimmed) || hasPlaceholder(trimmed) ||
            (trimmed.length <= 80 && !trimmed.endsWith(".") &&
                !trimmed.endsWith("!") && !trimmed.endsWith("?"))
    }

    /**
     * The model is asked for a body only, but some models still add their own greeting and
     * signature. Remove those blocks before the app adds its own name-aware versions. This also
     * removes unresolved placeholder lines instead of showing duplicates in the preview.
     */
    private fun cleanGeneratedBody(generatedBody: String): String {
        var lines = generatedBody.trim().lines().toMutableList()

        // Remove one or more leading salutations, including blank lines between them.
        val firstContent = lines.indexOfFirst { it.isNotBlank() }
        if (firstContent >= 0 && isSalutation(lines[firstContent])) {
            var cursor = firstContent
            while (cursor < lines.size) {
                when {
                    lines[cursor].isBlank() -> cursor++
                    isSalutation(lines[cursor]) -> cursor++
                    else -> break
                }
            }
            lines = lines.subList(cursor, lines.size).toMutableList()
        }

        // Remove the complete trailing signature area. Looking for the earliest closing line
        // in the last few lines removes multiple AI-generated signature blocks as well.
        val searchStart = maxOf(0, lines.size - 10)
        for (index in searchStart until lines.size) {
            if (!isClosing(lines[index])) continue
            if ((index + 1 until lines.size).all { isSignatureRegion(lines[it]) }) {
                lines = lines.subList(0, index).toMutableList()
                break
            }
        }

        // Never expose unresolved name placeholders in the confirmation preview.
        lines = lines.filterNot { hasPlaceholder(it) }.toMutableList()
        return lines.joinToString("\n").trim().replace(Regex("\n{3,}"), "\n\n")
    }
}
