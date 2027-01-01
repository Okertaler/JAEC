package com.mailchat.util

import android.content.Context
import com.mailchat.ai.GeminiService
import com.mailchat.data.model.Chat
import com.mailchat.data.model.Message

/**
 * Shared AI message processing: spam classification, custom tag detection and summarization.
 *
 * Used identically by the overview page (chat list), the chat page (chat detail) and the
 * background sync for new messages, so all of them produce the same results — in particular
 * the custom tags, which are detected with the sender and subject as additional context.
 */
object AiMessageProcessor {

    /**
     * Runs the full AI pipeline for [message] and returns the updated message (NOT persisted —
     * the caller stores it).
     *
     * @param forceSummary when true a summary is generated even for short messages (explicit
     *                     user request); otherwise a summary is generated only when the message
     *                     has more than 5 non-blank lines. Short messages stay readable in full.
     */
    suspend fun processMessage(context: Context, message: Message, forceSummary: Boolean = false): Message {
        // Sticky notes (Notizzettel) are local notes, never sent as an email — no AI
        // processing at all (no spam classification, no tags, no summary).
        if (message.isStickyNote) return message
        // The manual phishing decision remains authoritative, but custom-tag detection still runs.
        val blacklisted = message.isIncoming && SettingsUtils.isPhishingBlacklisted(context, message.from)
        // Classification needs text even for a voice-only or subject-only email. The body remains
        // the preferred input; subject and sender are fallbacks, never a reason to skip checks.
        val classificationText = classificationInput(message)
        if (classificationText.isBlank()) return message
        // The summary is written in the configured AI translation language — the SAME target
        // language as the one-tap "Translate" action — so both share one setting. Falls back to
        // the app UI language when nothing was configured (see getTranslationLanguage).
        val lang = SettingsUtils.getTranslationLanguage(context)

        // Spam classification: heuristic + AI (the heuristic can force "phishing"). This runs for
        // short messages too; only the summary has a line-count threshold.
        val senderDomain = SpamHeuristics.extractDomain(message.from)
        val linkDomains = SpamHeuristics.extractLinkDomains(classificationText)
        val heuristicPhishing = !blacklisted &&
            SpamHeuristics.isLikelyPhishing(classificationText, senderDomain, linkDomains)
        val aiSpamCategory = if (blacklisted) "phishing" else
            GeminiService.classifySpamCategory(classificationText, senderDomain, linkDomains)
        val spamCategory = if (blacklisted || (heuristicPhishing && aiSpamCategory == "phishing")) {
            "phishing"
        } else aiSpamCategory

        // Custom tag detection (sender and subject as additional context). It is deliberately
        // independent of whether a summary will be generated.
        val customTags = SettingsUtils.getCustomTags(context).filter { it.name.isNotBlank() }
        val customTag = GeminiService.classifyCustomTag(
            classificationText,
            customTags.map { it.name to it.description },
            message.from,
            message.subject
        )

        // Summary: only when the message has more than five non-blank lines or was explicitly
        // requested. Messages with at most five lines remain complete in status previews.
        val summaryInput = message.bodyFull.ifBlank { message.body }
        val plainLines = EmailStatusText.nonBlankLineCount(summaryInput)
        val shouldSummarize = summaryInput.isNotBlank() &&
            (forceSummary || plainLines > EmailStatusText.SHORT_MESSAGE_MAX_LINES)
        val newSummary = if (shouldSummarize) GeminiService.summarize(summaryInput, lang) else ""
        val summary = if (newSummary.isNotBlank()) newSummary else message.summary

        return message.copy(
            isSpam = spamCategory != "ham",
            spamCategory = spamCategory,
            summary = summary,
            summaryLanguage = if (newSummary.isNotBlank()) lang else message.summaryLanguage,
            customTag = customTag
        )
    }

    /** Text used for spam and custom-tag classification, including subject-only/voice-only mail. */
    internal fun classificationInput(message: Message): String =
        message.bodyFull.ifBlank { message.body }.ifBlank { message.subject }.ifBlank { message.from }

    /**
     * Creates a display name (Klarnamen) for [chat] if it doesn't have one yet (i.e. the chat name
     * is still the bare email address). Uses the AI to derive a name from the email address and
     * persists it via [updateChat]. Returns true if a display name was created. The caller must
     * ensure the AI engine is initialized (see [AiEngine.configureAndInitialize]).
     */
    suspend fun ensureDisplayName(chat: Chat, updateChat: suspend (Chat) -> Unit): Boolean {
        if (chat.participantName != chat.participantEmail) return false
        val base = GeminiService.extractDisplayName(chat.participantEmail)
        if (base.isBlank()) return false
        updateChat(chat.copy(participantName = base))
        return true
    }
}
