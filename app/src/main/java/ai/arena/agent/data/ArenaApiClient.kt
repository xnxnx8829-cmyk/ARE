package ai.arena.agent.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A single function call returned by the Arena model. */
data class ToolCall(val id: String, val name: String, val arguments: String)

/**
 * One conversation turn for the Arena API (OpenAI-compatible shape).
 * [toolCalls] is set for assistant messages that requested tools;
 * [toolCallId] is set for tool-role results.
 */
data class ApiMessage(
    val role: String, // "system" | "user" | "assistant" | "tool"
    val content: String = "",
    val toolCalls: List<ToolCall> = emptyList(),
    val toolCallId: String? = null,
)

/**
 * Real Arena AI client — OpenAI-compatible Chat Completions with SSE
 * streaming and function/tool calling.
 *
 * Point [baseUrl] at any OpenAI-compatible endpoint:
 *   Arena AI cloud:  https://api.arena.ai/v1
 *   Local Ollama:    http://<LAN-IP>:11434/v1   (localhost = the phone itself)
 *   Any other provider with the same API shape.
 *
 * When no key is configured the app never calls this — it falls back to
 * the on-device AgentEngine, so the app always works offline.
 */
object ArenaApiClient {

    interface StreamListener {
        fun onDelta(text: String)
        fun onToolCalls(calls: List<ToolCall>)
        fun onDone()
        fun onError(error: Exception)
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val TOOLS_JSON = JSONArray().apply {
        put(tool("list_files", "List all files in the sandbox workspace.", JSONObject()))
        put(
            tool(
                "read_file",
                "Read the content of a file in the sandbox workspace.",
                JSONObject().put("type", "object").apply {
                    put("properties", JSONObject().put("path", JSONObject().put("type", "string")))
                    put("required", JSONArray().put("path"))
                },
            )
        )
        put(
            tool(
                "write_file",
                "Create or overwrite a file in the sandbox workspace.",
                JSONObject().put("type", "object").apply {
                    put(
                        "properties",
                        JSONObject()
                            .put("path", JSONObject().put("type", "string"))
                            .put("content", JSONObject().put("type", "string")),
                    )
                    put("required", JSONArray().put("path").put("content"))
                },
            )
        )
        put(
            tool(
                "delete_file",
                "Delete a file from the sandbox workspace.",
                JSONObject().put("type", "object").apply {
                    put("properties", JSONObject().put("path", JSONObject().put("type", "string")))
                    put("required", JSONArray().put("path"))
                },
            )
        )
    }

    private fun tool(name: String, description: String, parameters: JSONObject) = JSONObject().apply {
        put("type", "function")
        put(
            "function",
            JSONObject().put("name", name).put("description", description).put("parameters", parameters),
        )
    }

    private fun buildBody(settings: AppSettings, messages: List<ApiMessage>, stream: Boolean): JSONObject =
        JSONObject().apply {
            put("model", settings.model)
            put("stream", stream)
            put("temperature", 0.7)
            put("tools", TOOLS_JSON)
            val arr = JSONArray()
            for (m in messages) {
                val obj = JSONObject().put("role", m.role)
                if (m.toolCalls.isNotEmpty()) {
                    val tc = JSONArray()
                    for (call in m.toolCalls) {
                        tc.put(
                            JSONObject()
                                .put("id", call.id)
                                .put("type", "function")
                                .put(
                                    "function",
                                    JSONObject().put("name", call.name).put("arguments", call.arguments),
                                ),
                        )
                    }
                    obj.put("tool_calls", tc)
                } else {
                    obj.put("content", m.content)
                }
                if (m.toolCallId != null) obj.put("tool_call_id", m.toolCallId)
                arr.put(obj)
            }
            put("messages", arr)
        }

    private fun post(settings: AppSettings, body: JSONObject): Request {
        val base = settings.arenaBaseUrl.trimEnd('/')
        return Request.Builder()
            .url("$base/chat/completions")
            .header("Authorization", "Bearer ${settings.arenaApiKey}")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
    }

    private fun parseError(body: String?, code: Int): IOException {
        val msg = try {
            JSONObject(body ?: "").optJSONObject("error")?.optString("message")
                ?: body?.take(200)
        } catch (_: Exception) {
            null
        }
        return IOException("Arena API $code${msg?.let { ": $it" } ?: ""}")
    }

    /** Streaming chat. All callbacks are posted to the main thread. */
    fun streamChat(
        settings: AppSettings,
        messages: List<ApiMessage>,
        listener: StreamListener,
    ) {
        val request = post(settings, buildBody(settings, messages, stream = true))
        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                mainThread { listener.onError(e) }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val err = parseError(resp.body?.string(), resp.code)
                        mainThread { listener.onError(err) }
                        return
                    }
                    try {
                        val source = resp.body?.source() ?: return
                        val builders = sortedMapOf<Int, ToolCallBuilder>()
                        var sawToolCalls = false
                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val payload = line.removePrefix("data:").trim()
                            if (payload == "[DONE]") break
                            val chunk = try {
                                JSONObject(payload)
                            } catch (_: Exception) {
                                continue
                            }
                            val choice = chunk.optJSONArray("choices")?.optJSONObject(0) ?: continue
                            val delta = choice.optJSONObject("delta") ?: continue
                            val text = delta.optString("content")
                            if (text.isNotEmpty()) mainThread { listener.onDelta(text) }
                            val tcArr = delta.optJSONArray("tool_calls")
                            if (tcArr != null && tcArr.length() > 0) {
                                sawToolCalls = true
                                for (i in 0 until tcArr.length()) {
                                    val tc = tcArr.getJSONObject(i)
                                    val idx = tc.optInt("index", 0)
                                    val b = builders.getOrPut(idx) { ToolCallBuilder() }
                                    tc.optString("id").takeIf { it.isNotBlank() }?.let { b.id = it }
                                    val fn = tc.optJSONObject("function")
                                    if (fn != null) {
                                        fn.optString("name").takeIf { it.isNotBlank() }?.let { b.name = it }
                                        b.args.append(fn.optString("arguments"))
                                    }
                                }
                            }
                            if (choice.optString("finish_reason") == "tool_calls") break
                        }
                        if (sawToolCalls && builders.isNotEmpty()) {
                            val calls = builders.values.map {
                                ToolCall(it.id.ifBlank { "call_${System.currentTimeMillis()}" }, it.name, it.args.toString())
                            }
                            mainThread { listener.onToolCalls(calls) }
                        } else {
                            mainThread { listener.onDone() }
                        }
                    } catch (e: Exception) {
                        mainThread { listener.onError(e) }
                    }
                }
            }
        })
    }

    /** Single non-streaming request (used for connection tests). */
    fun chatOnce(
        settings: AppSettings,
        messages: List<ApiMessage>,
        listener: (Result<String>) -> Unit,
    ) {
        val request = post(settings, buildBody(settings, messages, stream = false))
        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                mainThread { listener(Result.failure(e)) }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        mainThread { listener(Result.failure(parseError(resp.body?.string(), resp.code))) }
                        return
                    }
                    val text = try {
                        val json = JSONObject(resp.body?.string() ?: "")
                        json.optJSONArray("choices")?.optJSONObject(0)
                            ?.optJSONObject("message")?.optString("content") ?: ""
                    } catch (e: Exception) {
                        mainThread { listener(Result.failure(e)) }
                        return
                    }
                    mainThread { listener(Result.success(text)) }
                }
            }
        })
    }

    private class ToolCallBuilder {
        var id: String = ""
        var name: String = ""
        val args = StringBuilder()
    }

    private fun mainThread(block: () -> Unit) {
        android.os.Handler(android.os.Looper.getMainLooper()).post(block)
    }
}
