package io.github.thebinh9905.vitek.smart

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GeminiClientTest {
    private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
    private var sentHead = ""
    private var sentBody = ""

    /** Answers one request on a raw socket; the Android classpath has no built-in HTTP server. */
    private fun serve(answer: (Socket) -> Unit) = thread {
        server.accept().use { socket ->
            val input = socket.getInputStream()
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
            sentHead = head.toString()
            val length = Regex("(?i)content-length: (\\d+)").find(head)!!.groupValues[1].toInt()
            val body = ByteArray(length)
            var at = 0
            while (at < length) at += input.read(body, at, length - at)
            sentBody = String(body)
            answer(socket)
        }
    }

    private fun client() = GeminiClient("secret-key", GeminiSettings.MODEL_FLASH, "http://127.0.0.1:${server.localPort}/v1beta/interactions")

    private fun client(status: Int, body: String): GeminiClient {
        serve { socket ->
            val bytes = body.toByteArray()
            socket.getOutputStream().apply {
                write("HTTP/1.1 $status X\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                write(bytes)
                flush()
            }
        }
        return client()
    }

    private fun GeminiClient.ask(request: GeminiRequest = GeminiPrompt.build("Dịch", "xin chào")): String =
        StringBuilder().also { out -> stream(request, GeminiCall()) { out.append(it) } }.toString()

    @After
    fun stop() = server.close()

    @Test
    fun streamsOnlyModelText() {
        val answer = client(
            200,
            """
            event: interaction.created
            data: {"interaction":{"id":"i","status":"in_progress"},"event_type":"interaction.created"}

            event: step.delta
            data: {"index":0,"delta":{"type":"thought_summary","text":"NGHĨ"},"event_type":"step.delta"}

            event: step.delta
            data: {"index":1,"delta":{"type":"text","text":"Xin "},"event_type":"step.delta"}

            event: step.delta
            data: {"index":1,"delta":{"type":"text","text":"chào 👋"},"event_type":"step.delta"}

            event: interaction.completed
            data: {"interaction":{"id":"i","status":"completed"},"event_type":"interaction.completed"}

            """.trimIndent() + "\n"
        ).ask()
        assertEquals("Xin chào 👋", answer)
    }

    @Test
    fun requestIsNotStoredAndKeyStaysInHeader() {
        assertThrows(GeminiException::class.java) {
            client(200, "").ask(GeminiPrompt.build("Đọc ảnh", image = GeminiImage(byteArrayOf(1, 2, 3), "image/jpeg")))
        }
        val body = JSONObject(sentBody)
        assertFalse(body.getBoolean("store"))
        assertTrue(body.getBoolean("stream"))
        assertEquals("gemini-3.8-flash", body.getString("model"))
        assertEquals("low", body.getJSONObject("generation_config").getString("thinking_level"))
        val image = body.getJSONArray("input").getJSONObject(0)
        assertEquals("image", image.getString("type"))
        assertEquals("AQID", image.getString("data"))
        assertTrue(sentHead.startsWith("POST /v1beta/interactions?alt=sse HTTP/1.1"))
        assertTrue(sentHead.contains("x-goog-api-key: secret-key", ignoreCase = true))
        assertFalse(sentBody.contains("secret-key"))
    }

    @Test
    fun droppedConnectionIsNotReportedAsAnAnswer() {
        val e = assertThrows(GeminiException::class.java) {
            client(200, "data: {\"event_type\":\"step.delta\",\"delta\":{\"type\":\"text\",\"text\":\"nửa\"}}\n\n").ask()
        }
        assertTrue(e.message!!.contains("ngắt"))
    }

    @Test
    fun errorEventIsReported() {
        val e = assertThrows(GeminiException::class.java) {
            client(200, "data: {\"event_type\":\"error\",\"error\":{\"code\":\"x\",\"message\":\"boom\"}}\n\n").ask()
        }
        assertTrue(e.message!!.contains("boom"))
    }

    @Test
    fun badKeyAndQuotaHaveUsefulMessages() {
        val bad = """{"error":{"code":400,"message":"API key not valid.","status":"INVALID_ARGUMENT"}}"""
        assertTrue(GeminiClient.describeHttpError(400, bad).contains("Khóa Gemini"))
        assertTrue(GeminiClient.describeHttpError(429, "").contains("hạn mức"))
        assertTrue(GeminiClient.describeHttpError(503, "<html>").contains("quá tải"))
    }

    @Test
    fun cancelInterruptsARunningRequest() {
        val arrived = CountDownLatch(1)
        val release = CountDownLatch(1)
        serve {
            arrived.countDown()
            release.await(10, TimeUnit.SECONDS)
        }
        val call = GeminiCall()
        var error: String? = null
        val t = thread {
            try {
                client().stream(GeminiRequest("x"), call) {}
            } catch (e: GeminiException) {
                error = e.message
            }
        }
        assertTrue(arrived.await(5, TimeUnit.SECONDS))
        call.cancel()
        t.join(5_000)
        release.countDown()
        assertFalse(t.isAlive)
        assertEquals("Đã dừng.", error)
    }

    @Test
    fun keyIsCleanedAndNeverStoredInPlainText() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val settings = GeminiSettings(context, FakeBox)
        assertFalse(settings.enabled)
        settings.apiKey = " abc\n123 "
        assertEquals("abc123", settings.apiKey)
        val raw = context.getSharedPreferences("vitek_gemini_v1", 0).getString("api_key", null)
        assertFalse(raw!!.contains("abc123"))
        settings.apiKey = null
        assertNull(settings.apiKey)
    }
}

/** Reverses the text: enough to prove the raw key is not what gets written. */
internal object FakeBox : SecretBox {
    override fun seal(plain: String) = plain.reversed()
    override fun open(sealed: String) = sealed.reversed()
}
