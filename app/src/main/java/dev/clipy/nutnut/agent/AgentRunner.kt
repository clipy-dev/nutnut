package dev.clipy.nutnut.agent

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import dev.clipy.nutnut.data.MonotonicClock
import dev.clipy.nutnut.data.db.ChatDao
import dev.clipy.nutnut.data.db.ChatMessage
import dev.clipy.nutnut.data.db.MessageStatus
import dev.clipy.nutnut.data.db.Role
import dev.clipy.nutnut.data.db.TranscriptNotes
import dev.clipy.nutnut.data.provider.ProviderStore
import dev.clipy.nutnut.data.workspace.WorkspaceFs
import dev.clipy.nutnut.logic.TranscriptLine
import dev.clipy.nutnut.logic.trimTranscript
import dev.clipy.nutnut.service.AgentForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

class AgentRunner(
    private val appContext: Context,
    private val dao: ChatDao,
    private val providers: ProviderStore,
    private val files: WorkspaceFs,
    private val client: OpenAiClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val generation = AtomicInteger(0)
    private val jobs = HashMap<String, kotlinx.coroutines.Job>()
    private val _busySession = MutableStateFlow<String?>(null)
    val busySession: StateFlow<String?> = _busySession.asStateFlow()

    fun isBusy(): Boolean = _busySession.value != null

    /** Reserves the single run slot. Returns a generation token, or null if another run is active. */
    fun tryAcquire(sessionId: String): Int? {
        synchronized(lock) {
            if (_busySession.value != null) return null
            _busySession.value = sessionId
            return generation.incrementAndGet()
        }
    }

    fun startService(sessionId: String, token: Int) {
        val intent = Intent(appContext, AgentForegroundService::class.java)
            .putExtra(AgentForegroundService.EXTRA_SESSION_ID, sessionId)
            .putExtra(AgentForegroundService.EXTRA_GENERATION, token)
        try {
            ContextCompat.startForegroundService(appContext, intent)
        } catch (error: Exception) {
            Log.e(TAG, "foreground service not started", error)
            ensureRunning(sessionId, token)
        }
    }

    fun ensureRunning(sessionId: String, token: Int): kotlinx.coroutines.Job? {
        synchronized(lock) {
            if (generation.get() != token || _busySession.value != sessionId) return null
            jobs[sessionId]?.let { existing ->
                if (existing.isActive) return existing
            }
            val job = scope.launch {
                try {
                    runSession(sessionId)
                } finally {
                    finishSlot(sessionId, token)
                }
            }
            jobs[sessionId] = job
            return job
        }
    }

    fun cancel() {
        synchronized(lock) {
            generation.incrementAndGet()
            jobs.values.forEach { it.cancel() }
            jobs.clear()
            _busySession.value = null
        }
    }

    private fun finishSlot(sessionId: String, token: Int) {
        synchronized(lock) {
            jobs.remove(sessionId)
            if (generation.get() == token && _busySession.value == sessionId) {
                _busySession.value = null
            }
        }
    }

    private suspend fun runSession(sessionId: String) {
        var openId: String? = null
        var openText = ""
        try {
            val session = dao.getSession(sessionId) ?: return
            var round = 0
            while (round < MAX_ROUNDS) {
                val provider = providers.byId(session.providerId)
                    ?: throw ProviderException("找不到這個工作階段的供應商，請在設定裡重新新增。")
                val history = trimTranscript(
                    dao.getMessages(sessionId)
                        .filter { it.status != MessageStatus.STREAMING }
                        .map { it.toLine() },
                )
                val assistantId = UUID.randomUUID().toString()
                openId = assistantId
                openText = ""
                dao.insertMessage(
                    ChatMessage(
                        id = assistantId,
                        sessionId = sessionId,
                        role = Role.ASSISTANT,
                        content = "",
                        toolCallId = null,
                        toolName = null,
                        toolCallsJson = null,
                        createdAt = MonotonicClock.next(),
                        status = MessageStatus.STREAMING,
                    ),
                )
                var lastFlush = 0L
                val result = client.streamChat(provider, history) { text ->
                    openText = text
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastFlush >= 80) {
                        lastFlush = now
                        dao.updateContent(assistantId, text)
                    }
                }
                val calls = result.toolCalls
                val toolJson = if (calls.isEmpty()) null else OpenAiClient.toolCallsJson(calls)
                dao.finishMessage(
                    id = assistantId,
                    content = result.content,
                    status = MessageStatus.COMPLETE,
                    toolCallsJson = toolJson,
                )
                openId = null
                if (calls.isEmpty()) break
                for (call in calls) {
                    val output = runTool(call.name, call.arguments).take(MAX_TOOL_CHARS)
                    dao.insertMessage(
                        ChatMessage(
                            id = UUID.randomUUID().toString(),
                            sessionId = sessionId,
                            role = Role.TOOL,
                            content = output,
                            toolCallId = call.id,
                            toolName = call.name,
                            toolCallsJson = null,
                            createdAt = MonotonicClock.next(),
                            status = MessageStatus.COMPLETE,
                        ),
                    )
                }
                round += 1
                if (round >= MAX_ROUNDS) {
                    dao.insertMessage(
                        ChatMessage(
                            id = UUID.randomUUID().toString(),
                            sessionId = sessionId,
                            role = Role.ASSISTANT,
                            content = TranscriptNotes.ROUND_LIMIT,
                            toolCallId = null,
                            toolName = null,
                            toolCallsJson = null,
                            createdAt = MonotonicClock.next(),
                            status = MessageStatus.COMPLETE,
                        ),
                    )
                }
            }
            dao.updateSessionMeta(sessionId, session.title, MonotonicClock.next())
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            if (openId != null) {
                dao.finishMessage(
                    id = openId!!,
                    content = openText + TranscriptNotes.CANCELLED_SUFFIX,
                    status = MessageStatus.CANCELLED,
                    toolCallsJson = null,
                )
            } else {
                val history = dao.getMessages(sessionId)
                val pendingTools = history.lastOrNull { message ->
                    message.role == Role.ASSISTANT && !message.toolCallsJson.isNullOrBlank()
                }
                if (pendingTools != null) {
                    dao.deleteAfter(sessionId, pendingTools.createdAt)
                    dao.clearToolCalls(
                        id = pendingTools.id,
                        content = pendingTools.content + TranscriptNotes.CANCELLED_SUFFIX,
                        status = MessageStatus.CANCELLED,
                    )
                }
            }
            throw cancelled
        } catch (error: Exception) {
            Log.e(TAG, "run failed", error)
            val message = (error.message ?: "未知錯誤").take(800)
            if (openId != null) {
                val body = if (openText.isBlank()) message else "$openText\n$message"
                dao.finishMessage(openId!!, body, MessageStatus.ERROR, null)
            } else {
                dao.insertMessage(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        role = Role.ASSISTANT,
                        content = message,
                        toolCallId = null,
                        toolName = null,
                        toolCallsJson = null,
                        createdAt = MonotonicClock.next(),
                        status = MessageStatus.ERROR,
                    ),
                )
            }
        }
    }

    private fun runTool(name: String, arguments: String): String {
        val obj = try {
            JSONObject(arguments.ifBlank { "{}" })
        } catch (_: Exception) {
            return "參數不是 JSON。"
        }
        val path = obj.optString("path")
        return try {
            when (name) {
                "list_dir" -> files.listDir(path)
                "read_file" -> files.readFile(path, obj.optInt("offset", 1), obj.optInt("limit", 200))
                "write_file" -> files.writeFile(path, obj.optString("content"))
                "edit_file" -> files.editFile(path, obj.optString("old_string"), obj.optString("new_string"))
                "search_files" -> files.search(path, obj.optString("query"))
                else -> "未知的工具：$name"
            }
        } catch (error: Exception) {
            "錯誤：${error.message ?: "工具失敗"}"
        }
    }

    companion object {
        private const val TAG = "NutNut"
        private const val MAX_ROUNDS = 8
        private const val MAX_TOOL_CHARS = 16_000
    }
}

private fun ChatMessage.toLine(): TranscriptLine {
    return TranscriptLine(
        role = role,
        content = content,
        toolCallId = toolCallId,
        toolName = toolName,
        toolCallsJson = toolCallsJson,
    )
}
