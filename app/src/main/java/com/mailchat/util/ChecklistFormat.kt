package com.mailchat.util

import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import org.json.JSONArray
import org.json.JSONObject

/**
 * Plain-text checklist email format. It deliberately uses a different marker and presentation
 * from polls: recipients see a checklist, not a voting result. Answers reuse the existing
 * poll-answer markers so votes, comments and the audit trail remain compatible.
 */
object ChecklistFormat {
    const val GROUP_PREFIX = "list_"

    data class Marker(
        val groupId: String,
        val checklistId: String
    )

    data class ChecklistData(
        val title: String,
        val question: String,
        val options: List<String>
    )

    /** General comment plus comments keyed by zero-based checklist option index. */
    data class Comments(
        val items: Map<Int, String> = emptyMap(),
        val text: String = ""
    )

    private val MARKER = Regex("\\[\\[checklist:([A-Za-z0-9_-]+):([A-Za-z0-9_-]+)\\]\\]")
    private val COMPACT_MARKER = Regex("\\[\\[checklist:([A-Za-z0-9_-]+):([A-Za-z0-9_-]+)\\]\\]")
    private val SINGLE_ID_MARKER = Regex("\\[\\[checklist:([A-Za-z0-9_-]+)\\]\\]")
    private val COMMENTS_MARKER = Regex("\\[\\[checklist-comments:([A-Za-z0-9+/=]*)\\]\\]")
    private val CHECKBOX_LINE = Regex("^\\s*(?:>\\s*)*\\[([ xX]*)\\]\\s*(.+)$")
    private val CHECKBOX_IN_TEXT = Regex("\\[([ xX]*)\\]\\s*([^\\r\\n]+)")
    private val TRAILING_CHECKBOX = Regex("^(.+?)\\s*\\[([ xX]*)\\]\\s*$")
    private val PLAIN_STRIKE = Regex("~~([^\\r\\n]+)~~")
    private val UNICODE_STRIKE = Regex("[\\u0335\\u0336\\u0337\\u0338]")
    private val HTML_TAG = Regex("<[^>]*>")
    private val BLOCK_BREAK = Regex(
        "<br\\s*/?>|</(?:div|p|li|tr|blockquote)\\s*>|<(?:div|p|li|tr|blockquote)\\b[^>]*>",
        RegexOption.IGNORE_CASE
    )
    private val STRIKE_MARKUP = Regex(
        "<(?:strike|s|del)\\b|style\\s*=\\s*(?:\"[^\"]*line-through[^\"]*\"|'[^']*line-through[^']*'|[^\\s>]*line-through[^\\s>]*)",
        RegexOption.IGNORE_CASE
    )

    fun newGroupId(): String = GROUP_PREFIX + PollFormat.newPollId()

    /** True only when every existing item has a saved completion; unsaved UI selections do not count. */
    fun allItemsCompleted(optionCount: Int, completedOptions: Set<Int>): Boolean =
        optionCount > 0 && (0 until optionCount).all { it in completedOptions }

    /**
     * Encodes per-item and general comments for an answer email. The payload is base64 JSON so
     * arbitrary umlauts, newlines and marker characters cannot corrupt the plain-text format.
     * PollVote.comment stores this marker; existing poll/appointment comments remain plain text.
     */
    fun buildCommentsMarker(comments: Comments): String {
        val items = JSONArray()
        comments.items.toSortedMap().forEach { (index, comment) ->
            if (index >= 0 && comment.isNotBlank()) {
                items.put(JSONObject().put("i", index).put("c", comment))
            }
        }
        val payload = JSONObject()
            .put("items", items)
            .put("text", comments.text)
            .toString()
        val encoded = java.util.Base64.getEncoder().encodeToString(payload.toByteArray(Charsets.UTF_8))
        return "[[checklist-comments:$encoded]]"
    }

    fun buildCommentsMarker(items: Map<Int, String>, text: String = ""): String =
        buildCommentsMarker(Comments(items, text))

    fun parseComments(body: String): Comments? {
        val match = COMMENTS_MARKER.find(body) ?: return null
        return try {
            val json = String(
                java.util.Base64.getDecoder().decode(match.groupValues[1]),
                Charsets.UTF_8
            )
            val obj = JSONObject(json)
            val items = mutableMapOf<Int, String>()
            val array = obj.optJSONArray("items")
            if (array != null) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val index = item.optInt("i", -1)
                    val comment = item.optString("c")
                    if (index >= 0 && comment.isNotBlank()) items[index] = comment
                }
            }
            Comments(items, obj.optString("text"))
        } catch (_: Exception) {
            null
        }
    }

    fun buildChecklistBody(
        title: String,
        question: String,
        options: List<String>,
        checklistId: String,
        groupId: String,
        instruction: String
    ): String = buildString {
        append("✅ ").append(title).append('\n')
        if (question.isNotBlank()) append("❓ ").append(question).append('\n')
        append('\n')
        options.forEach { option ->
            append("[ ] ").append(option).append('\n')
        }
        append("\n━━━━━━━━━━━━━━━\n")
        append(instruction).append('\n')
        append("[[checklist:").append(groupId).append(':').append(checklistId).append("]]")
    }

    fun parseMarker(body: String): Marker? {
        MARKER.find(body)?.let { match ->
            return Marker(match.groupValues[1], match.groupValues[2])
        }
        // Thunderbird can insert tags, quoted-printable breaks or entity-encoded brackets.
        // Normalize first, then compare a whitespace-free representation of the marker.
        val normalized = body.stripHtml().replace(Regex("\\s+"), "")
        COMPACT_MARKER.find(normalized)?.let { match ->
            return Marker(match.groupValues[1], match.groupValues[2])
        }
        // Some clients retain only the checklist ID and drop the group prefix.
        SINGLE_ID_MARKER.find(normalized)?.let { match ->
            return Marker("", match.groupValues[1])
        }
        return null
    }

    fun isChecklistBody(body: String): Boolean = parseMarker(body) != null

    fun parseBody(body: String): ChecklistData? {
        val normalizedBody = if (body.contains("<") || body.contains("&")) body.stripHtml() else body
        parseMarker(normalizedBody) ?: return null
        var title = ""
        var question = ""
        val options = mutableListOf<String>()
        for (rawLine in normalizedBody.lineSequence()) {
            val line = rawLine.trim()
            when {
                line.startsWith("✅ ") && title.isBlank() ->
                    title = line.removePrefix("✅ ").trim()
                line.startsWith("❓ ") && question.isBlank() ->
                    question = line.removePrefix("❓ ").trim()
                else -> {
                    val checkbox = CHECKBOX_LINE.find(rawLine)
                    if (checkbox != null) options.add(checkbox.groupValues[2].trim())
                }
            }
        }
        if (options.isEmpty()) return null
        return ChecklistData(title, question, options.distinct())
    }

    /**
     * Reads options completed by striking through them in a regular email client.
     *
     * Thunderbird usually sends HTML when the user applies strikethrough. Depending on the
     * selection, the checkbox and/or only the option text is wrapped in `<strike>`, `<s>`,
     * `<del>` or a `line-through` CSS style. The HTML is inspected before the normal HTML-to-text
     * conversion, because that conversion intentionally discards formatting. Plain-text
     * `~~option~~` replies are accepted as well.
     */
    fun parseStruckThroughOptions(rawBody: String): List<String> {
        if (rawBody.isBlank()) return emptyList()
        if (!rawBody.contains("<")) {
            val result = parsePlainStruckThroughOptions(rawBody).toMutableList()
            if (UNICODE_STRIKE.containsMatchIn(rawBody)) {
                rawBody.lineSequence().forEach { line ->
                    if (UNICODE_STRIKE.containsMatchIn(line)) addStruckOption(result, line, emptyList())
                }
            }
            return result.distinct()
        }

        val result = mutableListOf<String>()
        val knownOptions = try {
            PollFormat.parseAllCheckboxOptions(htmlToPlain(rawBody))
        } catch (_: Exception) {
            emptyList()
        }

        if (UNICODE_STRIKE.containsMatchIn(rawBody)) {
            rawBody.lineSequence().forEach { line ->
                if (UNICODE_STRIKE.containsMatchIn(line)) addStruckOption(result, line, knownOptions)
            }
        }

        // Jsoup handles nested tags and CSS styles more reliably than a tag-stripping regex.
        try {
            val document = Jsoup.parse(rawBody)
            val struckElements = document.select("strike, s, del, [style]").filter { element ->
                element.normalName() in setOf("strike", "s", "del") ||
                    element.attr("style").contains("line-through", ignoreCase = true)
            }
            for (element in struckElements) {
                val text = element.wholeText().trim()
                if (text.isBlank()) continue
                val checkboxOptions = PollFormat.parseAllCheckboxOptions(text)
                val candidates = if (checkboxOptions.isNotEmpty()) checkboxOptions else listOf(text)
                for (candidate in candidates) {
                    addStruckOption(result, candidate, knownOptions)
                }
            }
        } catch (_: Exception) {
            // The line fallback below still handles malformed or partial HTML.
        }

        // Also inspect each HTML block line. This covers clients that put the checkbox outside
        // the struck element, or that emit malformed markup which Jsoup cannot fully repair.
        val lines = rawBody.replace(BLOCK_BREAK, "\n").lineSequence().toList()
        for (line in lines) {
            if (!STRIKE_MARKUP.containsMatchIn(line)) continue
            val plain = try {
                Parser.unescapeEntities(HTML_TAG.replace(line, ""), false)
            } catch (_: Exception) {
                HTML_TAG.replace(line, "")
            }
            addStruckOption(result, plain, knownOptions)
        }

        return result
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "[ ]" }
            .distinct()
    }

    private fun parsePlainStruckThroughOptions(body: String): List<String> {
        val result = mutableListOf<String>()
        for (match in PLAIN_STRIKE.findAll(body)) {
            addStruckOption(result, match.groupValues[1], emptyList())
        }
        return result.distinct()
    }

    private fun addStruckOption(
        result: MutableList<String>,
        text: String,
        knownOptions: List<String>
    ) {
        val option = optionFromStruckText(text)
        if (option.isBlank() || option == "[ ]") return
        val normalized = normalizeOption(option)
        val known = knownOptions.firstOrNull { normalizeOption(it).equals(normalized, ignoreCase = true) }
        result.add(known ?: option)
    }

    private fun optionFromStruckText(text: String): String {
        var value = text.replace(UNICODE_STRIKE, "").trim()
        while (value.startsWith(">")) value = value.removePrefix(">").trim()

        // [ ] Option / [X] Option, including a quote prefix.
        val checkbox = CHECKBOX_IN_TEXT.find(value)
        if (checkbox != null) {
            val option = checkbox.groupValues[2].trim()
            if (option.isNotBlank()) return option
        }
        // Option [ ] is also produced by some HTML editors.
        val trailingCheckbox = TRAILING_CHECKBOX.find(value)
        if (trailingCheckbox != null) return trailingCheckbox.groupValues[1].trim()
        return value
    }

    private fun htmlToPlain(html: String): String = html.stripHtml()

    private fun normalizeOption(option: String): String =
        option.trim().replace(Regex("\\s+"), " ")
}
