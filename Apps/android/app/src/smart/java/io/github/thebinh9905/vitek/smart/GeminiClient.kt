package io.github.thebinh9905.vitek.smart

import android.util.Base64
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class GeminiException(message: String) : Exception(message)

/** Handle that lets the UI abort a request running on another thread. */
class GeminiCall {
    @Volatile
    var cancelled = false
        private set
    private var connection: HttpURLConnection? = null

    @Synchronized
    internal fun attach(c: HttpURLConnection) {
        connection = c
        if (cancelled) c.disconnect()
    }

    /** Closes the socket, so call it off the main thread. */
    @Synchronized
    fun cancel() {
        cancelled = true
        connection?.disconnect()
    }
}

/**
 * Minimal streaming client for the Gemini Interactions API using only platform classes.
 * Sends `store: false` so the interaction is not kept for later retrieval, and passes the key in a
 * header so it never appears in a URL.
 * Reference: https://ai.google.dev/gemini-api/docs/text-generation
 */
class GeminiClient(
    private val apiKey: String,
    private val model: String,
    private val endpoint: String = ENDPOINT
) {
    /** Blocks until the answer is complete. [onText] receives each new piece of text. */
    @Throws(GeminiException::class)
    fun stream(request: GeminiRequest, call: GeminiCall, onText: (String) -> Unit) {
        val connection = URL("$endpoint?alt=sse").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "text/event-stream")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            call.attach(connection)
            connection.outputStream.use { it.write(requestBody(model, request).toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                val body = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw GeminiException(describeHttpError(status, body))
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { readEvents(it, onText) }
        } catch (e: IOException) {
            throw GeminiException(if (call.cancelled) "Đã dừng." else "Không kết nối được tới Gemini. Hãy kiểm tra mạng.")
        } catch (e: JSONException) {
            throw GeminiException("Gemini trả về dữ liệu không đọc được. Hãy thử lại.")
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"

        fun requestBody(model: String, request: GeminiRequest): String {
            val content = JSONArray()
            request.image?.let {
                content.put(
                    JSONObject()
                        .put("type", "image")
                        .put("mime_type", it.mimeType)
                        .put("data", Base64.encodeToString(it.bytes, Base64.NO_WRAP))
                )
            }
            content.put(JSONObject().put("type", "text").put("text", request.userText))
            val body = JSONObject()
                .put("model", model)
                .put("system_instruction", GeminiPrompt.SYSTEM)
                .put("input", content)
                .put("stream", true)
                .put("store", false)
            // Short edits need little reasoning; "low" is the lowest level 3.8 Flash accepts.
            if (model == GeminiSettings.MODEL_FLASH) {
                body.put("generation_config", JSONObject().put("thinking_level", "low"))
            }
            return body.toString()
        }

        internal fun readEvents(reader: BufferedReader, onText: (String) -> Unit) {
            val data = StringBuilder()
            var received = false
            var finished = false

            fun dispatch() {
                val payload = data.toString()
                data.setLength(0)
                if (payload.isBlank() || payload == "[DONE]") return
                val event = JSONObject(payload)
                when (event.optString("event_type")) {
                    "step.delta" -> {
                        val delta = event.optJSONObject("delta")
                        // Thoughts and signatures use other delta types and must never be inserted.
                        if (delta?.optString("type") == "text") {
                            val text = delta.optString("text")
                            if (text.isNotEmpty()) {
                                received = true
                                onText(text)
                            }
                        }
                    }
                    "error" -> {
                        val message = event.optJSONObject("error")?.optString("message").orEmpty()
                        throw GeminiException("Gemini báo lỗi: ${message.ifEmpty { "không rõ nguyên nhân" }}")
                    }
                    "interaction.completed" -> {
                        finished = true
                        when (event.optJSONObject("interaction")?.optString("status").orEmpty()) {
                            "", "completed" -> Unit
                            "incomplete" -> throw GeminiException("Câu trả lời bị cắt giữa chừng. Hãy thử nội dung ngắn hơn.")
                            else -> throw GeminiException("Gemini không hoàn tất được yêu cầu này.")
                        }
                    }
                }
            }

            while (true) {
                val line = reader.readLine() ?: break
                when {
                    line.isEmpty() -> dispatch()
                    line.startsWith("data:") -> {
                        if (data.isNotEmpty()) data.append('\n')
                        data.append(line.substring(5).removePrefix(" "))
                    }
                }
            }
            dispatch()
            if (!finished) throw GeminiException("Kết nối bị ngắt trước khi Gemini trả lời xong.")
            if (!received) throw GeminiException("Gemini không trả về nội dung nào cho yêu cầu này.")
        }

        internal fun describeHttpError(status: Int, body: String): String {
            val detail = try {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            } catch (_: JSONException) {
                ""
            }
            val badKey = body.contains("API_KEY_INVALID") || detail.contains("API key", ignoreCase = true)
            return when {
                status == 401 || status == 403 || badKey ->
                    "Khóa Gemini không dùng được. Hãy kiểm tra khóa trong cài đặt viTek."
                status == 404 -> "Khóa này không dùng được mô hình đã chọn. Hãy đổi mô hình trong cài đặt viTek."
                status == 429 -> "Đã hết hạn mức Gemini. Hãy đợi một lát rồi thử lại."
                status >= 500 -> "Gemini đang quá tải. Hãy thử lại sau."
                else -> "Gemini từ chối yêu cầu ($status). ${detail.take(160)}".trim()
            }
        }
    }
}
