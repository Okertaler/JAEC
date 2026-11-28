package com.mailchat.util

/**
 * Smiley rating for emails and sticky notes. A rating is the emoji itself ("" = not rated):
 * 😄 (lach/freu), 😂 (tränen lach), 😭 (wein/heul), 👍 (daumen hoch), 🚀 (rakete),
 * 💩 (kackhaufen), 😉 (zwinker), ❤️ (herz).
 *
 * The rating is stored on the [com.mailchat.data.model.Message], shown below the message in the
 * chat, and — for emails only — forwarded as a system email (plain text, readable in Thunderbird)
 * to the user's own address. The system email references the original subject + timestamp and
 * carries the smiley in its subject line. Sticky notes are rated locally only (no email).
 */
object EmailRating {
    const val NONE = ""

    /** All smileys in display order (for the rating dialog). */
    val ALL: List<String> = listOf("😄", "😂", "😭", "👍", "🚀", "💩", "😉", "❤️")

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
