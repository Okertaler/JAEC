package com.mailchat.util

import android.content.Context
import com.mailchat.data.model.Message

/**
 * Selects the compact text used for email status previews (notifications and watch summaries).
 *
 * Long emails use their AI summary when AI is enabled and a summary exists. Short emails (five
 * non-blank lines or fewer) keep their original text, even if a summary was generated manually.
 * Transcribed voice messages are different: their transcript is always shown in double quotes,
 * without generating an additional AI summary.
 */
object EmailStatusText {
    const val SHORT_MESSAGE_MAX_LINES = 5

    fun nonBlankLineCount(text: String): Int =
        text.stripHtml().normalizeWhitespace().lines().count { it.isNotBlank() }

    fun shouldUseAiSummary(aiEnabled: Boolean, originalText: String, summary: String): Boolean =
        aiEnabled && summary.isNotBlank() && nonBlankLineCount(originalText) > SHORT_MESSAGE_MAX_LINES

    /** Returns the selected text without imposing a notification-specific length limit. */
    fun selectText(aiEnabled: Boolean, originalText: String, summary: String): String {
        val original = originalText.stripHtml().normalizeWhitespace()
        return if (shouldUseAiSummary(aiEnabled, original, summary)) {
            summary.normalizeWhitespace()
        } else {
            original
        }
    }

    /** Wraps a transcript in straight double quotes without adding a second pair. */
    fun quotedTranscription(transcription: String): String {
        val trimmed = transcription.trim()
        if (trimmed.isEmpty()) return ""
        val unquoted = when {
            trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"") ->
                trimmed.substring(1, trimmed.length - 1)
            trimmed.length >= 2 && trimmed.startsWith("“") && trimmed.endsWith("”") ->
                trimmed.substring(1, trimmed.length - 1)
            else -> trimmed
        }
        return "\"$unquoted\""
    }

    fun preview(context: Context, message: Message): String {
        if (message.transcription.isNotBlank()) {
            return quotedTranscription(message.transcription).take(1000)
        }
        val original = message.bodyFull.ifBlank { message.body }
        val aiEnabled = SettingsUtils.getAiEnabled(context)
        val useSummary = shouldUseAiSummary(aiEnabled, original, message.summary)
        val selected = selectText(aiEnabled, original, message.summary)
        // Keep the existing notification preview bounded, while allowing a complete five-line AI
        // summary to remain readable on a watch.
        return selected.take(if (useSummary) 1000 else 200)
    }
}
