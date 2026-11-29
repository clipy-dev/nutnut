package dev.clipy.nutnut.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object Role {
    const val USER = "user"
    const val ASSISTANT = "assistant"
    const val TOOL = "tool"
}

object MessageStatus {
    const val COMPLETE = "complete"
    const val STREAMING = "streaming"
    const val ERROR = "error"
    const val CANCELLED = "cancelled"
}

object TranscriptNotes {
    const val INTERRUPTED_SUFFIX = "\n（行程中斷，這次回合未完成）"
    const val CANCELLED_SUFFIX = "\n（已停止）"
    const val ROUND_LIMIT = "已達工具回合上限。請再傳一次訊息以繼續。"
}

@Entity(tableName = "sessions")
data class ChatSession(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val providerId: String,
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("createdAt")],
)
data class ChatMessage(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,
    val content: String,
    val toolCallId: String?,
    val toolName: String?,
    val toolCallsJson: String?,
    val createdAt: Long,
    val status: String,
)
