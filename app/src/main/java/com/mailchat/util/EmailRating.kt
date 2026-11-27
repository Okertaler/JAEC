package com.mailchat.util

/**
 * Smiley rating for emails. A rating is an Int in 1..5 (0 = not rated):
 * 1 = 😠, 2 = 😕, 3 = 😐, 4 = 🙂, 5 = 😄.
 *
 * The rating is stored on the [com.mailchat.data.model.Message], shown below the email in the
 * chat, and forwarded as a system email (plain text, readable in Thunderbird) to the user's own
 * address. The system email references the original subject + timestamp and carries the smiley
 * in its subject line.
 */
object EmailRating {
    const val NONE = 0
    const val MIN = 1
    const val MAX = 5

    fun isValid(rating: Int): Boolean = rating in MIN..MAX

    fun emoji(rating: Int): String = when (rating) {
        1 -> "😠"
        2 -> "😕"
        3 -> "😐"
        4 -> "🙂"
        5 -> "😄"
        else -> ""
    }

    /** All smileys in ascending order (for the rating dialog). */
    fun all(): List<Int> = (MIN..MAX).toList()
}
