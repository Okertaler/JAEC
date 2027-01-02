package com.mailchat.data.dao

import androidx.room.*
import com.mailchat.data.model.Message
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun getMessagesByChat(chatId: Long): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId")
    suspend fun getMessagesByChatSync(chatId: Long): List<Message>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestMessageByChat(chatId: Long): Message?

    /** The [limit] most recent messages across all chats (newest first) — used by the home-screen widget. */
    @Query("SELECT * FROM messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getLatestMessages(limit: Int): List<Message>

    /** The [limit] most recent UNREAD messages across all chats (newest first) — used by the home-screen widget. */
    @Query("SELECT * FROM messages WHERE isRead = 0 ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getUnreadMessages(limit: Int): List<Message>

    @Query("SELECT * FROM messages WHERE isTodo = 1 ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getTodoMessages(limit: Int): List<Message>

    @Query("SELECT * FROM messages WHERE isProcessed = 1 ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getProcessedMessages(limit: Int): List<Message>

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun getMessageById(id: Long): Message?

    /** All messages linked to a poll (pollId = the poll-ID or the group-ID). */
    @Query("SELECT * FROM messages WHERE pollId = :pollId")
    suspend fun getMessagesByPollId(pollId: String): List<Message>

    /** Reactive version: re-emits when a message's pollId changes (e.g. the result email is linked). */
    @Query("SELECT * FROM messages WHERE pollId = :pollId")
    fun getMessagesByPollIdFlow(pollId: String): Flow<List<Message>>

    @Query("UPDATE messages SET isRead = 1 WHERE chatId = :chatId AND isRead = 0")
    suspend fun markAllRead(chatId: Long)

    @Query("UPDATE messages SET isRead = 0 WHERE chatId = :chatId AND isRead = 1")
    suspend fun markAllUnread(chatId: Long)

    @Query("SELECT COUNT(*) FROM messages WHERE chatId = :chatId AND isRead = 0")
    suspend fun getUnreadCount(chatId: Long): Int

    /** Total number of unread messages across all chats. */
    @Query("SELECT COUNT(*) FROM messages WHERE isRead = 0")
    suspend fun getTotalUnreadCount(): Int

    /** The IDs of all chats that have at least one unread message. */
    @Query("SELECT DISTINCT chatId FROM messages WHERE isRead = 0")
    suspend fun getChatIdsWithUnreadMessages(): List<Long>

    @Query("SELECT DISTINCT chatId FROM messages WHERE summary != ''")
    suspend fun getChatIdsWithSummary(): List<Long>

    data class SpamCategoryEntry(val chatId: Long, val spamCategory: String)

    @Query("SELECT DISTINCT chatId, spamCategory FROM messages WHERE isSpam = 1 AND spamCategory != ''")
    fun getSpamCategories(): Flow<List<SpamCategoryEntry>>

    data class CustomTagEntry(val chatId: Long, val customTag: String)

    @Query("SELECT DISTINCT chatId, customTag FROM messages WHERE customTag != ''")
    fun getCustomTags(): Flow<List<CustomTagEntry>>

    /** One-time tag rename: replaces [oldTag] with [newTag] in every message's customTag. */
    @Query("UPDATE messages SET customTag = REPLACE(customTag, :oldTag, :newTag) WHERE customTag LIKE '%' || :oldTag || '%'")
    suspend fun renameCustomTag(oldTag: String, newTag: String)

    @Query("SELECT COUNT(*) FROM messages WHERE messageId = :messageId AND messageId != ''")
    suspend fun countByMessageId(messageId: String): Int

    @Query("SELECT * FROM messages WHERE messageId = :messageId AND messageId != '' LIMIT 1")
    suspend fun findByMessageId(messageId: String): Message?

    @Query(
        "SELECT * FROM messages WHERE accountId = :accountId AND isIncoming = 1 AND messageId != '' " +
            "AND bodyFull LIKE '%cid:%' " +
            "AND NOT EXISTS (SELECT 1 FROM attachments a WHERE a.messageId = messages.id AND a.contentId != '') " +
            "ORDER BY timestamp DESC LIMIT 30"
    )
    suspend fun getBrokenCidMessages(accountId: Long): List<Message>

    @Query(
        "SELECT * FROM messages WHERE timestamp >= :since AND (subject LIKE '%' || :q || '%' OR bodyFull LIKE '%' || :q || '%' OR `from` LIKE '%' || :q || '%') " +
            "ORDER BY timestamp DESC LIMIT :limit"
    )
    suspend fun searchAll(q: String, since: Long, limit: Int): List<Message>

    @Query(
        "SELECT * FROM messages WHERE timestamp >= :since " +
            "AND (:accountId IS NULL OR accountId = :accountId) " +
            "AND (:chatId IS NULL OR chatId = :chatId) " +
            "AND (instr(',' || :excludedAccountIds || ',', ',' || accountId || ',') = 0) " +
            "AND (subject LIKE '%' || :q || '%' OR bodyFull LIKE '%' || :q || '%' OR `from` LIKE '%' || :q || '%') " +
            "ORDER BY timestamp DESC LIMIT :limit"
    )
    suspend fun searchAllFiltered(
        q: String,
        since: Long,
        limit: Int,
        accountId: Long?,
        chatId: Long?,
        excludedAccountIds: String
    ): List<Message>

    /**
     * All emails within a time range, newest first. Used by the data assistant to
     * pre-select emails via SQL BEFORE evaluation (e.g. "overview of the last 24h"),
     * so the model only ever sees the selected (summarized) emails.
     */
    @Query("SELECT * FROM messages WHERE timestamp >= :since ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(since: Long, limit: Int): List<Message>

    @Query(
        "SELECT * FROM messages WHERE timestamp >= :since " +
            "AND (:accountId IS NULL OR accountId = :accountId) " +
            "AND (:chatId IS NULL OR chatId = :chatId) " +
            "AND (instr(',' || :excludedAccountIds || ',', ',' || accountId || ',') = 0) " +
            "ORDER BY timestamp DESC LIMIT :limit"
    )
    suspend fun getRecentMessagesFiltered(
        since: Long,
        limit: Int,
        accountId: Long?,
        chatId: Long?,
        excludedAccountIds: String
    ): List<Message>

    @Query(
        "SELECT * FROM messages WHERE timestamp >= :since AND (isSpam = 1 OR isTodo = 1) " +
            "ORDER BY timestamp DESC LIMIT :limit"
    )
    suspend fun getFlaggedMessages(since: Long, limit: Int): List<Message>

    @Query(
        "SELECT * FROM messages WHERE timestamp >= :since AND (isSpam = 1 OR isTodo = 1) " +
            "AND (:accountId IS NULL OR accountId = :accountId) " +
            "AND (:chatId IS NULL OR chatId = :chatId) " +
            "AND (instr(',' || :excludedAccountIds || ',', ',' || accountId || ',') = 0) " +
            "ORDER BY timestamp DESC LIMIT :limit"
    )
    suspend fun getFlaggedMessagesFiltered(
        since: Long,
        limit: Int,
        accountId: Long?,
        chatId: Long?,
        excludedAccountIds: String
    ): List<Message>

    /**
     * Candidate rating system emails (subject contains " Rating:" / " Bewertung:"). This is a
     * broad SQL pre-filter only — the exact check ("subject starts with a known rating emoji")
     * happens in Kotlin in [MessageRepository.getRatingEmails] via
     * [com.mailchat.util.EmailRating.isRatingEmail]. Reason: a long chain of OR-ed LIKE
     * conditions (one per emoji) makes Room's ANTLR SQL parser blow up during KSP (endless
     * ParserATNSimulator.closure_ recursion), so the emoji enumeration lives in Kotlin instead.
     */
    @Query(
        "SELECT * FROM messages WHERE subject LIKE '% Rating:%' OR subject LIKE '% Bewertung:%'"
    )
    suspend fun getRatingEmailCandidates(): List<Message>

    @Query(
        "SELECT m.* FROM messages m LEFT JOIN message_embeddings e ON e.messageId = m.id " +
            "WHERE e.messageId IS NULL AND m.timestamp >= :since ORDER BY m.timestamp DESC LIMIT :limit"
    )
    suspend fun getMessagesNeedingEmbedding(since: Long, limit: Int): List<Message>

    @Query("SELECT COUNT(*) FROM messages WHERE chatId = :chatId AND `from` = :from AND subject = :subject AND timestamp = :timestamp")
    suspend fun countByFromSubjectTimestamp(chatId: Long, from: String, subject: String, timestamp: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message): Long

    @Update
    suspend fun updateMessage(message: Message)

    @Delete
    suspend fun deleteMessage(message: Message)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun deleteMessagesByChat(chatId: Long)

    @Query("UPDATE messages SET chatId = :newChatId WHERE chatId = :oldChatId")
    suspend fun moveMessagesToChat(oldChatId: Long, newChatId: Long)

    /**
     * Moves all INCOMING messages from [from] in [oldChatId] to [newChatId]. Used to split a
     * previously merged chat back apart: the messages of one sender are moved to their own chat.
     * Returns the number of moved messages.
     */
    @Query(
        "UPDATE messages SET chatId = :newChatId " +
            "WHERE chatId = :oldChatId AND isIncoming = 1 AND LOWER(`from`) = LOWER(:from)"
    )
    suspend fun moveIncomingByFromToChat(oldChatId: Long, newChatId: Long, from: String): Int

    data class UsageStatsRow(
        val accountId: Long,
        val incoming: Int,
        val outgoing: Int,
        val spam: Int,
        val phishing: Int,
        val unwantedAd: Int,
        val newsletter: Int
    )

    /** Aggregated email and spam counts for the usage-statistics screen. */
    @Query(
        "SELECT accountId, " +
            "SUM(CASE WHEN isIncoming = 1 THEN 1 ELSE 0 END) AS incoming, " +
            "SUM(CASE WHEN isIncoming = 0 THEN 1 ELSE 0 END) AS outgoing, " +
            "SUM(CASE WHEN isSpam = 1 THEN 1 ELSE 0 END) AS spam, " +
            "SUM(CASE WHEN spamCategory = 'phishing' THEN 1 ELSE 0 END) AS phishing, " +
            "SUM(CASE WHEN spamCategory = 'unwanted_ad' THEN 1 ELSE 0 END) AS unwantedAd, " +
            "SUM(CASE WHEN spamCategory = 'newsletter' THEN 1 ELSE 0 END) AS newsletter " +
            "FROM messages WHERE timestamp >= :since GROUP BY accountId"
    )
    suspend fun getUsageStats(since: Long): List<UsageStatsRow>

    data class UsageDailyRow(
        val accountId: Long,
        val day: String,
        val incoming: Int,
        val outgoing: Int,
        val spam: Int,
        val phishing: Int,
        val unwantedAd: Int,
        val newsletter: Int
    )

    /** Daily aggregates for the interactive ten-day XY chart. */
    @Query(
        "SELECT accountId, strftime('%Y-%m-%d', timestamp / 1000, 'unixepoch', 'localtime') AS day, " +
            "SUM(CASE WHEN isIncoming = 1 THEN 1 ELSE 0 END) AS incoming, " +
            "SUM(CASE WHEN isIncoming = 0 THEN 1 ELSE 0 END) AS outgoing, " +
            "SUM(CASE WHEN isSpam = 1 THEN 1 ELSE 0 END) AS spam, " +
            "SUM(CASE WHEN spamCategory = 'phishing' THEN 1 ELSE 0 END) AS phishing, " +
            "SUM(CASE WHEN spamCategory = 'unwanted_ad' THEN 1 ELSE 0 END) AS unwantedAd, " +
            "SUM(CASE WHEN spamCategory = 'newsletter' THEN 1 ELSE 0 END) AS newsletter " +
            "FROM messages WHERE timestamp >= :since " +
            "GROUP BY accountId, day ORDER BY day ASC"
    )
    suspend fun getUsageDailyStats(since: Long): List<UsageDailyRow>
}