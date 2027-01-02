package com.mailchat.util

import org.json.JSONObject

/** Visual settings for a poll, appointment or checklist. Zero means the app default. */
data class PollAppearance(
    val backgroundColor: Long = 0L,
    val textColor: Long = 0L,
    val fontSizeSp: Float = 0f
) {
    fun isDefault(): Boolean = backgroundColor == 0L && textColor == 0L && fontSizeSp == 0f

    fun toJson(): String = JSONObject()
        .put("bg", backgroundColor)
        .put("fg", textColor)
        .put("size", fontSizeSp)
        .toString()

    companion object {
        private val MARKER = Regex("\\[\\[poll-appearance:([A-Za-z0-9+/=]+)\\]\\]")
        private val MARKER_LINE = Regex(
            "(?m)^[ \\t]*\\[\\[poll-appearance:[A-Za-z0-9+/=]+\\]\\][ \\t]*(?:\\r?\\n)?"
        )

        fun fromJson(json: String): PollAppearance = try {
            val obj = JSONObject(json)
            PollAppearance(
                backgroundColor = obj.optLong("bg", 0L),
                textColor = obj.optLong("fg", 0L),
                fontSizeSp = obj.optDouble("size", 0.0).toFloat().let {
                    if (it in 10f..40f) it else 0f
                }
            )
        } catch (_: Exception) {
            PollAppearance()
        }

        fun fromBody(body: String): PollAppearance? {
            val encoded = MARKER.find(body)?.groupValues?.get(1) ?: return null
            return try {
                val json = String(
                    java.util.Base64.getDecoder().decode(encoded),
                    Charsets.UTF_8
                )
                fromJson(json).takeUnless { it.isDefault() }
            } catch (_: Exception) {
                null
            }
        }

        fun appendToBody(body: String, appearance: PollAppearance): String {
            val clean = stripFromBody(body).trimEnd()
            if (appearance.isDefault()) return clean
            val json = appearance.toJson().toByteArray(Charsets.UTF_8)
            val encoded = java.util.Base64.getEncoder().encodeToString(json)
            return clean + "\n[[poll-appearance:$encoded]]"
        }

        /** Removes the machine-readable appearance marker from human-readable message text. */
        fun stripFromBody(body: String): String {
            val stripped = body.replace(MARKER_LINE, "")
            return if (stripped != body) stripped.removeSuffix("\n").removeSuffix("\r") else body
        }
    }
}
