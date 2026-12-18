package com.mailchat.util

/**
 * Smiley rating for emails and sticky notes. A rating is the emoji itself ("" = not rated):
 * 😄 (lach/freu), 😂 (tränen lach), 😭 (wein/heul), 👍 (daumen hoch), 🚀 (rakete),
 * 💩 (kackhaufen), 😉 (zwinker), ❤️ (herz), 👎 (daumen runter), 😢 (traurig),
 * 😋 (lecker), 😮 (überrascht), 🤯 (Gehirn explodiert).
 *
 * IMPORTANT: the position (index) of each smiley in [ALL] is transmitted to the chat partner via
 * the X-MailChat-Rating-Value header and mapped back through [ALL] on sync. New smileys must
 * therefore always be APPENDED to the end of the list — inserting one in the middle would shift
 * the indices and make already-sent rating emails resolve to the wrong smiley.
 *
 * The rating is stored on the [com.mailchat.data.model.Message], shown below the message in the
 * chat, and — for emails only — forwarded as a system email (plain text, readable in Thunderbird)
 * to the chat partner. The partner's app does not store the system email; its sync instead applies
 * the rating to the message it references (matched by Message-ID via the X-MailChat-Rating-Ref
 * header, smiley index via X-MailChat-Rating-Value). Sticky notes are rated locally only (no email).
 */
object EmailRating {
    const val NONE = ""

    /** All smileys in display order (for the rating dialog). Append new smileys at the end only
     *  (see the class comment — the index is transmitted via X-MailChat-Rating-Value). */
    val ALL: List<String> = listOf(
        "😄", "😂", "😭", "👍", "🚀", "💩", "😉", "❤️",
        "👎", "😢", "😋", "😮", "🤯"
    )

    fun isValid(rating: String): Boolean = rating in ALL

    /**
     * True when the subject looks like one of our rating system emails
     * ("<emoji> Rating: ..." / "<emoji> Bewertung: ..."). Fallback detection for servers
     * that strip the X-MailChat-Rating header.
     */
    fun isRatingEmail(subject: String): Boolean {
        val s = subject.trimStart()
        return ALL.any { emoji ->
            s.startsWith("$emoji Rating:") || s.startsWith("$emoji Bewertung:")
        }
    }
}
