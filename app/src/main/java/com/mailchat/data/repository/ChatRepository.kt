package com.mailchat.data.repository

import com.mailchat.data.dao.ChatDao
import com.mailchat.data.model.Chat
import com.mailchat.data.model.ChatWithCount
import com.mailchat.data.model.StickyNoteColorCount
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val chatDao: ChatDao
) {
    suspend fun getChatsByAccountSync(accountId: Long): List<Chat> = chatDao.getChatsByAccountSync(accountId)

    fun getAllChats(): Flow<List<Chat>> = chatDao.getAllChats()

    fun getAllChatsWithCount(): Flow<List<ChatWithCount>> = chatDao.getAllChatsWithCount()

    fun getStickyNoteColorCounts(): Flow<List<StickyNoteColorCount>> = chatDao.getStickyNoteColorCounts()

    fun getHiddenChats(): Flow<List<Chat>> = chatDao.getHiddenChats()

    fun getImportantChats(): Flow<List<Chat>> = chatDao.getImportantChats()

    suspend fun getChatById(id: Long): Chat? = chatDao.getChatById(id)

    suspend fun findByEmailAndAccount(email: String, accountId: Long): Chat? =
        chatDao.findByEmailAndAccount(email, accountId)

    /**
     * Finds the chat for [email] on [accountId], matching the primary participant address or any
     * merged alias address (see [Chat.aliasEmails]). Use this for routing incoming/outgoing mail
     * so that mail from any address of a merged chat lands in the existing chat.
     */
    suspend fun findByEmailOrAlias(email: String, accountId: Long): Chat? {
        chatDao.findByEmailAndAccount(email, accountId)?.let { return it }
        val normalized = email.trim().lowercase()
        if (normalized.isBlank()) return null
        return chatDao.getChatsByAccountSync(accountId).firstOrNull { chat ->
            chat.aliasList.contains(normalized)
        }
    }

    suspend fun getFavoriteCount(): Int = chatDao.getFavoriteCount()

    suspend fun getImportantCount(): Int = chatDao.getImportantCount()

    suspend fun insertChat(chat: Chat): Long = chatDao.insertChat(chat)

    suspend fun updateChat(chat: Chat) = chatDao.updateChat(chat)

    suspend fun renameCustomTag(oldTag: String, newTag: String) = chatDao.renameCustomTag(oldTag, newTag)

    suspend fun setChatHidden(chatId: Long, hidden: Boolean) = chatDao.setChatHidden(chatId, hidden)

    suspend fun setChatFavorite(chatId: Long, favorite: Boolean) = chatDao.setChatFavorite(chatId, favorite)

    suspend fun setChatImportant(chatId: Long, important: Boolean) = chatDao.setChatImportant(chatId, important)

    suspend fun replaceBackgroundImageUri(oldUri: String, newUri: String) =
        chatDao.replaceBackgroundImageUri(oldUri, newUri)

    suspend fun deleteChat(chat: Chat) = chatDao.deleteChat(chat)
}