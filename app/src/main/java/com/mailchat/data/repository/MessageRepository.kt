package com.mailchat.data.repository

import com.mailchat.data.dao.AttachmentDao
import com.mailchat.data.dao.MessageDao
import com.mailchat.data.dao.MessageEmbeddingDao
import com.mailchat.data.dao.MessageRatingDao
import com.mailchat.data.model.Attachment
import com.mailchat.data.model.Message
import com.mailchat.data.model.MessageEmbedding
import com.mailchat.data.model.MessageRating
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessageRepository @Inject constructor(
    private val messageDao: MessageDao,
    private val attachmentDao: AttachmentDao,
    private val messageEmbeddingDao: MessageEmbeddingDao,
    private val messageRatingDao: MessageRatingDao
) {
    fun getMessagesByChat(chatId: Long): Flow<List<Message>> = messageDao.getMessagesByChat(chatId)

    suspend fun getMessagesByChatSync(chatId: Long): List<Message> = messageDao.getMessagesByChatSync(chatId)

    /**
     * Reactive ratings (one per rater, e.g. in group chats) for all messages of a chat, keyed by
     * the rated message's Message-ID. Sticky notes (no Message-ID) are not covered — they use the
     * legacy single [Message.rating] field.
     */
    fun getRatingsByChatFlow(chatId: Long): Flow<List<MessageRating>> =
        messageRatingDao.getRatingsByChatFlow(chatId)

    suspend fun getLatestMessageByChat(chatId: Long): Message? = messageDao.getLatestMessageByChat(chatId)

    suspend fun getLatestMessages(limit: Int): List<Message> = messageDao.getLatestMessages(limit)

    suspend fun getMessageById(id: Long): Message? = messageDao.getMessageById(id)

    suspend fun getMessagesByPollId(pollId: String): List<Message> = messageDao.getMessagesByPollId(pollId)

    fun getMessagesByPollIdFlow(pollId: String): Flow<List<Message>> = messageDao.getMessagesByPollIdFlow(pollId)

    suspend fun markAllRead(chatId: Long) = messageDao.markAllRead(chatId)

    /** The [limit] most recent unread messages across all chats (newest first). */
    suspend fun getUnreadMessages(limit: Int): List<Message> = messageDao.getUnreadMessages(limit)

    /** Total number of unread messages across all chats. */
    suspend fun getTotalUnreadCount(): Int = messageDao.getTotalUnreadCount()

    /** The IDs of all chats that have at least one unread message. */
    suspend fun getChatIdsWithUnreadMessages(): List<Long> = messageDao.getChatIdsWithUnreadMessages()

    suspend fun getChatIdsWithSummary(): List<Long> = messageDao.getChatIdsWithSummary()

    fun getSpamCategories(): Flow<Map<Long, String>> = messageDao.getSpamCategories().map { list ->
        list.groupBy { it.chatId }.mapValues { (_, entries) ->
            entries.map { it.spamCategory }.maxByOrNull { cat ->
                when (cat) {
                    "phishing" -> 3
                    "unwanted_ad" -> 2
                    "newsletter" -> 1
                    else -> 0
                }
            } ?: ""
        }
    }

    fun getCustomTags(): Flow<Map<Long, String>> = messageDao.getCustomTags().map { list ->
        list.associate { it.chatId to it.customTag }
    }

    suspend fun renameCustomTag(oldTag: String, newTag: String) = messageDao.renameCustomTag(oldTag, newTag)

    suspend fun countByMessageId(messageId: String): Int = messageDao.countByMessageId(messageId)

    suspend fun findByMessageId(messageId: String): Message? = messageDao.findByMessageId(messageId)

    suspend fun getBrokenCidMessages(accountId: Long): List<Message> = messageDao.getBrokenCidMessages(accountId)

    suspend fun searchAll(q: String, since: Long, limit: Int): List<Message> = messageDao.searchAll(q, since, limit)

    suspend fun searchAllFiltered(
        q: String,
        since: Long,
        limit: Int,
        accountId: Long?,
        chatId: Long?,
        excludedAccountIds: Set<Long>
    ): List<Message> = messageDao.searchAllFiltered(
        q, since, limit, accountId, chatId, excludedAccountIds.joinToString(",")
    )

    suspend fun getRecentMessages(since: Long, limit: Int): List<Message> = messageDao.getRecentMessages(since, limit)

    suspend fun getRecentMessagesFiltered(
        since: Long,
        limit: Int,
        accountId: Long?,
        chatId: Long?,
        excludedAccountIds: Set<Long>
    ): List<Message> = messageDao.getRecentMessagesFiltered(
        since, limit, accountId, chatId, excludedAccountIds.joinToString(",")
    )

    suspend fun getFlaggedMessages(since: Long, limit: Int): List<Message> = messageDao.getFlaggedMessages(since, limit)

    suspend fun getFlaggedMessagesFiltered(
        since: Long,
        limit: Int,
        accountId: Long?,
        chatId: Long?,
        excludedAccountIds: Set<Long>
    ): List<Message> = messageDao.getFlaggedMessagesFiltered(
        since, limit, accountId, chatId, excludedAccountIds.joinToString(",")
    )

    /**
     * Rating system emails for the one-time cleanup in SyncEngine (they are invisible in the
     * app). Two-stage: broad SQL pre-filter ([MessageDao.getRatingEmailCandidates]) narrowed
     * down in Kotlin with [com.mailchat.util.EmailRating.isRatingEmail] — a long OR-ed LIKE
     * chain in SQL would make Room's ANTLR parser blow up during KSP.
     */
    suspend fun getRatingEmails(): List<Message> =
        messageDao.getRatingEmailCandidates()
            .filter { com.mailchat.util.EmailRating.isRatingEmail(it.subject) }

    suspend fun getEmbeddingsByMessageIds(ids: List<Long>): List<MessageEmbedding> =
        messageEmbeddingDao.getByMessageIds(ids)

    suspend fun upsertEmbedding(embedding: MessageEmbedding) = messageEmbeddingDao.upsert(embedding)

    suspend fun deleteEmbeddingForMessage(messageId: Long) = messageEmbeddingDao.deleteForMessage(messageId)

    suspend fun getMessagesNeedingEmbedding(since: Long, limit: Int): List<Message> =
        messageDao.getMessagesNeedingEmbedding(since, limit)

    suspend fun countByFromSubjectTimestamp(chatId: Long, from: String, subject: String, timestamp: Long): Int =
        messageDao.countByFromSubjectTimestamp(chatId, from, subject, timestamp)

    suspend fun insertMessage(message: Message): Long = messageDao.insertMessage(message)

    suspend fun updateMessage(message: Message) = messageDao.updateMessage(message)

    /** Stores (or replaces) one person's rating for a message (group chats: several raters). */
    suspend fun upsertMessageRating(
        messageId: String,
        raterEmail: String,
        raterName: String,
        rating: String,
        timestamp: Long
    ) = messageRatingDao.upsert(messageId, raterEmail, raterName, rating, timestamp)

    /** Removes the legacy placeholder row (rater unknown) once a real rater is known. */
    suspend fun deleteUnknownRaterForMessage(messageId: String) = messageRatingDao.deleteUnknownRater(messageId)

    suspend fun deleteMessage(message: Message) = messageDao.deleteMessage(message)

    suspend fun deleteMessagesByChat(chatId: Long) = messageDao.deleteMessagesByChat(chatId)

    suspend fun moveMessagesToChat(oldChatId: Long, newChatId: Long) =
        messageDao.moveMessagesToChat(oldChatId, newChatId)

    suspend fun moveIncomingByFromToChat(oldChatId: Long, newChatId: Long, from: String): Int =
        messageDao.moveIncomingByFromToChat(oldChatId, newChatId, from)

    fun getAttachmentsByMessage(messageId: Long): Flow<List<Attachment>> =
        attachmentDao.getAttachmentsByMessage(messageId)

    suspend fun getAttachmentsByMessageSync(messageId: Long): List<Attachment> =
        attachmentDao.getAttachmentsByMessageSync(messageId)

    suspend fun getAttachmentsByChatSync(chatId: Long): List<Attachment> =
        attachmentDao.getAttachmentsByChatSync(chatId)

    suspend fun insertAttachment(attachment: Attachment): Long =
        attachmentDao.insertAttachment(attachment)

    suspend fun deleteAttachmentsByMessage(messageId: Long) =
        attachmentDao.deleteAttachmentsByMessage(messageId)

    suspend fun getAttachmentsByAccount(accountId: Long): List<Attachment> =
        attachmentDao.getAttachmentsByAccount(accountId)

    suspend fun getBrokenUriAttachments(): List<Attachment> =
        attachmentDao.getBrokenUriAttachments()

    suspend fun updateAttachmentUri(id: Long, uri: String) =
        attachmentDao.updateUri(id, uri)
}