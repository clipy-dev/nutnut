package dev.clipy.nutnut.agent

import dev.clipy.nutnut.BuildConfig
import dev.clipy.nutnut.data.provider.Provider
import dev.clipy.nutnut.logic.SseParser
import dev.clipy.nutnut.logic.TranscriptLine
import dev.clipy.nutnut.logic.chatCompletionsUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext

data class ToolCallSpec(
    val id: String,
    val name: String,
    val arguments: String,
)

data class StreamResult(
    val content: String,
    val toolCalls: List<ToolCallSpec>,
)

class ProviderException(message: String) : Exception(message)

class OpenAiClient(private val http: OkHttpClient) {
    suspend fun streamChat(
        provider: Provider,
        transcript: List<TranscriptLine>,
        onDelta: suspend (String) -> Unit,
    ): StreamResult {
        val payload = JSONObject()
            .put("model", provider.model)
            .put("stream", true)
            .put("temperature", 0.2)
            .put("messages", messagesJson(transcript))
            .put("tools", toolDefinitions())
        val responseText = execute(provider, payload, stream = true, onDelta = onDelta)
        return responseText
    }

    suspend fun testConnection(provider: Provider): String? {
        val messages = JSONArray().put(
            JSONObject().put("role", "user").put("content", "ping"),
        )
        val payload = JSONObject()
            .put("model", provider.model)
            .put("stream", false)
            .put("max_tokens", 1)
            .put("messages", messages)
        return try {
            val client = http.newBuilder().callTimeout(25, TimeUnit.SECONDS).build()
            val body = post(client, provider, payload).trim()
            val json = JSONObject(body)
            if (json.has("error")) {
                errorMessage(json.get("error"))
            } else if (json.optJSONArray("choices") == null) {
                "回應沒有 choices。"
            } else {
                null
            }
        } catch (error: ProviderException) {
            error.message
        } catch (error: Exception) {
            error.message ?: "連線失敗"
        }
    }

    private suspend fun execute(
        provider: Provider,
        payload: JSONObject,
        stream: Boolean,
        onDelta: suspend (String) -> Unit,
    ): StreamResult {
        val request = buildRequest(provider, payload)
        val call = http.newCall(request)
        coroutineContext[Job]?.invokeOnCompletion { call.cancel() }
        coroutineContext.ensureActive()
        try {
            call.execute().use { response ->
                val body = response.body ?: throw ProviderException("空的回應")
                if (!response.isSuccessful) {
                    val err = body.string().take(800)
                    throw ProviderException("HTTP ${response.code} $err")
                }
                val type = response.header("Content-Type").orEmpty()
                val source = body.source()
                source.request(1)
                val looksLikeJson = !source.exhausted() &&
                    source.buffer.size > 0 &&
                    source.buffer[0L] == '{'.code.toByte()
                val sse = stream && (
                    type.contains("text/event-stream") ||
                        (!looksLikeJson && !type.contains("application/json"))
                    )
                if (!sse) {
                    val text = source.readUtf8()
                    if (text.trimStart().startsWith("data:")) return parseSse(text, onDelta)
                    val result = parseCompletion(text)
                    if (result.content.isNotEmpty()) onDelta(result.content)
                    return result
                }
                val accumulator = StreamAccumulator()
                val parser = SseParser()
                while (!source.exhausted()) {
                    coroutineContext.ensureActive()
                    val line = source.readUtf8Line() ?: break
                    parser.append(line + "\n") { data ->
                        if (data == "[DONE]") return@append
                        accumulator.consume(data)
                    }
                    val snapshot = accumulator.content.toString()
                    if (snapshot.isNotEmpty()) onDelta(snapshot)
                }
                return accumulator.toResult()
            }
        } catch (error: IOException) {
            if (!coroutineContext.isActive) throw CancellationException("stopped", error)
            throw ProviderException(error.message ?: "網路中斷")
        } catch (error: JSONException) {
            throw ProviderException(error.message ?: "無法解析回應")
        }
    }

    private suspend fun parseSse(text: String, onDelta: suspend (String) -> Unit): StreamResult {
        val accumulator = StreamAccumulator()
        val parser = SseParser()
        parser.append(if (text.endsWith("\n")) text else "$text\n") { data ->
            if (data != "[DONE]") accumulator.consume(data)
        }
        val snapshot = accumulator.content.toString()
        if (snapshot.isNotEmpty()) onDelta(snapshot)
        return accumulator.toResult()
    }

    private fun parseCompletion(text: String): StreamResult {
        val json = JSONObject(text)
        if (json.has("error")) throw ProviderException(errorMessage(json.get("error")))
        val accumulator = StreamAccumulator()
        accumulator.consume(text)
        return accumulator.toResult()
    }

    private fun post(client: OkHttpClient, provider: Provider, payload: JSONObject): String {
        client.newCall(buildRequest(provider, payload)).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ProviderException("HTTP ${response.code} ${text.take(800)}")
            }
            return text
        }
    }

    private fun buildRequest(provider: Provider, payload: JSONObject): Request {
        val builder = Request.Builder()
            .url(chatCompletionsUrl(provider.baseUrl))
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream, application/json")
            .header("User-Agent", "NutNut/${BuildConfig.VERSION_NAME}")
        if (provider.apiKey.isNotBlank()) {
            builder.header("Authorization", "Bearer ${provider.apiKey}")
        }
        if (provider.baseUrl.contains("openrouter.ai")) {
            builder.header("HTTP-Referer", "https://github.com/clipy-dev/nutnut")
            builder.header("X-Title", "NutNut")
        }
        return builder.post(payload.toString().toRequestBody(JSON_MEDIA)).build()
    }

    private fun messagesJson(transcript: List<TranscriptLine>): JSONArray {
        val array = JSONArray()
        array.put(JSONObject().put("role", "system").put("content", Prompts.system))
        transcript.forEach { line ->
            val obj = JSONObject().put("role", line.role)
            when (line.role) {
                "tool" -> {
                    obj.put("content", line.content)
                    obj.put("tool_call_id", line.toolCallId ?: "")
                    if (!line.toolName.isNullOrBlank()) obj.put("name", line.toolName)
                }
                "assistant" -> {
                    obj.put("content", line.content)
                    if (!line.toolCallsJson.isNullOrBlank()) {
                        obj.put("tool_calls", JSONArray(line.toolCallsJson))
                    }
                }
                else -> obj.put("content", line.content)
            }
            array.put(obj)
        }
        return array
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun toolCallsJson(calls: List<ToolCallSpec>): String {
            val array = JSONArray()
            calls.forEach { call ->
                array.put(
                    JSONObject()
                        .put("id", call.id)
                        .put("type", "function")
                        .put(
                            "function",
                            JSONObject()
                                .put("name", call.name)
                                .put("arguments", call.arguments.ifBlank { "{}" }),
                        ),
                )
            }
            return array.toString()
        }
    }
}

private class PartialTool {
    var id: String = ""
    var name: String = ""
    val arguments: StringBuilder = StringBuilder()
}

private class StreamAccumulator {
    val content = StringBuilder()
    private val calls = sortedMapOf<Int, PartialTool>()

    fun consume(data: String) {
        val root = JSONObject(data)
        if (root.has("error")) {
            throw ProviderException(errorMessage(root.get("error")))
        }
        val choice = root.optJSONArray("choices")?.optJSONObject(0) ?: return
        val delta = choice.optJSONObject("delta") ?: choice.optJSONObject("message") ?: return
        val piece = delta.opt("content")
        if (piece is String) content.append(piece)
        val tools = delta.optJSONArray("tool_calls") ?: return
        for (index in 0 until tools.length()) {
            val item = tools.getJSONObject(index)
            val slot = item.optInt("index", index)
            val partial = calls.getOrPut(slot) { PartialTool() }
            val id = item.optString("id")
            if (id.isNotEmpty()) partial.id = id
            val function = item.optJSONObject("function") ?: continue
            val name = function.optString("name")
            if (name.isNotEmpty()) partial.name += name
            when (val args = function.opt("arguments")) {
                is String -> partial.arguments.append(args)
                is JSONObject -> partial.arguments.append(args.toString())
                is JSONArray -> partial.arguments.append(args.toString())
            }
        }
    }

    fun toResult(): StreamResult {
        val specs = calls.entries.map { (index, partial) ->
            ToolCallSpec(
                id = partial.id.ifBlank { "call_$index" },
                name = partial.name,
                arguments = partial.arguments.toString().ifBlank { "{}" },
            )
        }.filter { it.name.isNotBlank() }
        return StreamResult(content = content.toString(), toolCalls = specs)
    }
}

private fun errorMessage(error: Any): String {
    return when (error) {
        is JSONObject -> error.optString("message").ifBlank { error.toString() }
        else -> error.toString()
    }.take(800)
}
