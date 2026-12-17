package com.mailchat.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.mailchat.data.model.MessageRating
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageRatingDao {

    /** All ratings for the given messages (oldest first), for attaching to a message list. */
    @Query("SELECT * FROM message_ratings WHERE messageId IN (:messageIds) ORDER BY timestamp ASC")
    suspend fun getRatingsForMessageIds(messageIds: List<String>): List<MessageRating>

    @Query("SELECT * FROM message_ratings WHERE messageId = :messageId ORDER BY timestamp ASC")
    suspend fun getRatingsForMessage(messageId: String): List<MessageRating>

    /**
     * Reactive: all ratings for the messages of one chat (joined over the rated message's
     * Message-ID), oldest first. Emits again whenever a rating is inserted/updated/deleted.
     */
    @Query(
        "SELECT mr.* FROM message_ratings mr " +
            "INNER JOIN messages m ON m.messageId = mr.messageId " +
            "WHERE m.chatId = :chatId ORDER BY mr.timestamp ASC"
    )
    fun getRatingsByChatFlow(chatId: Long): Flow<List<MessageRating>>

    /**
     * Inserts a rating, or replaces the rating of the same rater for the same message
     * (unique index on messageId + raterEmail).
     */
    @Query(
        "INSERT INTO message_ratings (messageId, raterEmail, raterName, rating, timestamp) " +
            "VALUES (:messageId, :raterEmail, :raterName, :rating, :timestamp) " +
            "ON CONFLICT(messageId, raterEmail) DO UPDATE SET " +
            "rating = excluded.rating, raterName = excluded.raterName, timestamp = excluded.timestamp"
    )
    suspend fun upsert(
        messageId: String,
        raterEmail: String,
        raterName: String,
        rating: String,
        timestamp: Long
    )

    /**
     * Removes the legacy placeholder row (rater unknown) for a message, once a rating with a
     * known rater arrives for the same message.
     */
    @Query("DELETE FROM message_ratings WHERE messageId = :messageId AND raterEmail = ''")
    suspend fun deleteUnknownRater(messageId: String)

    @Query("DELETE FROM message_ratings WHERE messageId = :messageId")
    suspend fun deleteByMessageId(messageId: String)
}