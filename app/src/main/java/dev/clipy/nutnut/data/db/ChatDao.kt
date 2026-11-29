package dev.clipy.nutnut.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSession>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observeSession(id: String): Flow<ChatSession?>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSession(id: String): ChatSession?

    @Insert
    suspend fun insertSession(session: ChatSession)

    @Query("UPDATE sessions SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSessionMeta(id: String, title: String, updatedAt: Long)

    @Query("UPDATE sessions SET providerId = :providerId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setProvider(id: String, providerId: String, updatedAt: Long)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun observeMessages(sessionId: String): Flow<List<ChatMessage>>

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    suspend fun getMessages(sessionId: String): List<ChatMessage>

    @Insert
    suspend fun insertMessage(message: ChatMessage)

    @Query("UPDATE messages SET content = :content WHERE id = :id")
    suspend fun updateContent(id: String, content: String)

    @Query("UPDATE messages SET content = :content, status = :status, toolCallsJson = :toolCallsJson WHERE id = :id")
    suspend fun finishMessage(id: String, content: String, status: String, toolCallsJson: String?)

    @Query(
        "UPDATE messages SET status = :status, content = content || :suffix " +
            "WHERE status = :streaming",
    )
    suspend fun failDanglingStreams(status: String, suffix: String, streaming: String)

    @Query("UPDATE messages SET toolCallsJson = NULL, content = :content, status = :status WHERE id = :id")
    suspend fun clearToolCalls(id: String, content: String, status: String)

    @Query("DELETE FROM messages WHERE sessionId = :sessionId AND createdAt > :after")
    suspend fun deleteAfter(sessionId: String, after: Long)
}
