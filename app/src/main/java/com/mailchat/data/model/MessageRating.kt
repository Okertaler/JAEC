package com.mailchat.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One rating (smiley) for a message, given by one person. In group chats several people can rate
 * the same message; each rater has at most one rating (unique per messageId + raterEmail — a new
 * rating from the same person replaces the old one).
 *
 * Ratings travel between devices as rating system emails (X-MailChat-Rating headers); the
 * Message-ID of the rated message is the cross-device key (local row ids differ per device).
 * [raterEmail] "" means the rater is unknown (e.g. a rating email without the
 * X-MailChat-Rating-From header, or a rating migrated from the old single Message.rating field).
 */
@Entity(
    tableName = "message_ratings",
    indices = [Index(value = ["messageId", "raterEmail"], unique = true)]
)
data class MessageRating(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Message-ID of the rated message (the `<...>` form, same as [Message.messageId]). */
    val messageId: String,
    /** Email address of the person who rated ("" = unknown). */
    val raterEmail: String = "",
    /** Display name of the rater ("" = unknown). */
    val raterName: String = "",
    /** The smiley (one of [com.mailchat.util.EmailRating.ALL]). */
    val rating: String,
    /** When the rating was given (epoch millis). */
    val timestamp: Long = 0L
)