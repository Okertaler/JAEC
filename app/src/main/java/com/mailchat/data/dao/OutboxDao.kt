package com.mailchat.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mailchat.data.model.OutboxItem
import kotlinx.coroutines.flow.Flow

@Dao
interface OutboxDao {

    @Insert
    suspend fun insert(item: OutboxItem): Long

    @Query("SELECT * FROM outbox ORDER BY createdAt ASC")
    fun getAll(): Flow<List<OutboxItem>>

    @Query("SELECT * FROM outbox ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<OutboxItem>

    @Query("SELECT COUNT(*) FROM outbox")
    fun count(): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun countOnce(): Int

    /** Local chat-copy ids of all queued emails (for the "sending…" indicator in chats). */
    @Query("SELECT localMessageId FROM outbox")
    fun getLocalMessageIds(): Flow<List<Long>>

    @Query("UPDATE outbox SET attempts = attempts + 1, lastError = :error WHERE id = :id")
    suspend fun markFailed(id: Long, error: String)

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun deleteById(id: Long)
}