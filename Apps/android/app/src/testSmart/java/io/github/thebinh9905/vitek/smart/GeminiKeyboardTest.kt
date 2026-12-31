package io.github.thebinh9905.vitek.smart

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.os.PersistableBundle
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.widget.EditText
import android.widget.TextView
import io.github.thebinh9905.vitek.ime.KeyLayout
import io.github.thebinh9905.vitek.ime.KeyPlaneView
import io.github.thebinh9905.vitek.ime.VitekInputMethodService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Runs the real input method service and typing engine against a fake app field and a fake Gemini. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class GeminiKeyboardTest {
    private lateinit var service: VitekInputMethodService
    private lateinit var smart: GeminiKeyboard
    private lateinit var root: View
    private lateinit var field: AppField
    private val requests = LinkedBlockingQueue<GeminiRequest>()
    private var reply: (GeminiRequest, (String) -> Unit) -> Unit = { _, out -> out("Kết quả") }

    /** Stands in for the text field of another app. */
    class AppField(context: Context) {
        val edit = EditText(context)
        val connection: InputConnection = object : BaseInputConnection(edit, true) {
            override fun getEditable(): Editable = edit.text
            override fun getExtractedText(request: ExtractedTextRequest?, flags: Int) = ExtractedText().apply {
                text = edit.text.toString()
                selectionStart = edit.selectionStart
                selectionEnd = edit.selectionEnd
            }
        }

        fun set(text: String, from: Int = text.length, to: Int = from) {
            edit.setText(text)
            Selection.setSelection(edit.text, from, to)
        }

        val text get() = edit.text.toString()
    }

    @Before
    fun setUp() {
        assumeTrue("Set VITEK_JNI_LIB_DIR to run keyboard tests", System.getenv("VITEK_JNI_LIB_DIR") != null)
        SmartInbox.take()
        service = Robolectric.buildService(VitekInputMethodService::class.java).create().get()
        val settings = GeminiSettings(service, FakeBox).apply {
            enabled = true
            apiKey = "k"
        }
        smart = GeminiKeyboard(service, settings) { _, _ ->
            GeminiTransport { request, _, onText ->
                requests.add(request)
                reply(request, onText)
            }
        }
        VitekInputMethodService::class.java.getDeclaredField("smart").apply { isAccessible = true }.set(service, smart)
        field = AppField(service)
        InputMethodService::class.java.getDeclaredField("mInputConnection")
            .apply { isAccessible = true }.set(service, field.connection)
        root = service.onCreateInputView()
        start()
    }

    @After
    fun tearDown() {
        if (::smart.isInitialized) smart.destroy()
    }

    private fun start(id: Int = 1, type: Int = InputType.TYPE_CLASS_TEXT, options: Int = 0) =
        service.onStartInputView(
            EditorInfo().apply {
                packageName = "app"
                fieldId = id
                inputType = type
                imeOptions = options
            },
            false
        )

    private fun type(keys: String) = keys.forEach(service::onCharacter)

    private fun visible(v: View = root): List<View> = when {
        v.visibility != View.VISIBLE -> emptyList()
        v is ViewGroup -> (0 until v.childCount).flatMap { visible(v.getChildAt(it)) }
        else -> listOf(v)
    }

    private val View.name get() = ((this as? TextView)?.text ?: contentDescription ?: "").toString()

    private fun shows(text: String) = visible().any { it.name.contains(text) }

    private fun tap(label: String) {
        visible().first { it.name == label }.performClick()
    }

    /** Opens the writing tools page first, as "Viết lại" is not on the toolbar. */
    private fun tapTool(label: String) {
        tap("Công cụ viết")
        tap(label)
    }

    private fun await(done: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        throw AssertionError("Timed out; visible: ${visible().map { it.name }}")
    }

    private fun sent(): GeminiRequest = requests.poll(3, TimeUnit.SECONDS)!!

    private fun screenshot(name: String) {
        val dir = System.getenv("VITEK_SCREENSHOT_DIR") ?: return
        shadowOf(Looper.getMainLooper()).idle()
        val width = service.resources.displayMetrics.widthPixels
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val bitmap = Bitmap.createBitmap(root.measuredWidth, root.measuredHeight, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun telexGoesToThePromptWhileThePanelIsOpen() {
        type("chaof ")
        assertEquals("chào ", field.text)
        screenshot("1-toolbar")
        tap("Hỏi Gemini")
        type("dichj tuwf xin chaof")
        screenshot("2-panel")
        service.onEnter()
        assertTrue(sent().userText.contains("dịch từ xin chào"))
        await { shows("Chèn") }
        assertEquals("chào ", field.text)
        tap("Chèn")
        assertEquals("chào Kết quả", field.text)
        assertNull(smart.captureConnection)
        type("vieetj")
        assertEquals("chào Kết quảviệt", field.text)
    }

    @Test
    fun fixReplacesOnlyTheSelection() {
        field.set("Alo toi di hoc nhe", 4, 14)
        tap("Sửa lỗi")
        assertTrue(sent().userText.contains("<tai_lieu>\ntoi di hoc\n</tai_lieu>"))
        await { shows("Dùng bản này") }
        tap("Dùng bản này")
        assertEquals("Alo Kết quả nhe", field.text)
    }

    @Test
    fun wholeFieldIsUsedWhenNothingIsSelected() {
        field.set("toi di hoc")
        tapTool("Viết lại")
        assertTrue(sent().userText.contains("toi di hoc"))
        await { shows("Dùng bản này") }
        tap("Dùng bản này")
        assertEquals("Kết quả", field.text)
    }

    @Test
    fun replaceRefusesWhenTheFieldChanged() {
        field.set("toi di hoc")
        tapTool("Viết lại")
        await { shows("Dùng bản này") }
        field.set("nội dung khác")
        tap("Dùng bản này")
        assertEquals("nội dung khác", field.text)
        assertTrue(shows("đã thay đổi"))
    }

    @Test
    fun insertKeepsTheSelectedText() {
        field.set("một hai", 0, 3)
        tap("Dịch sang Anh")
        await { shows("Chèn") }
        tap("Chèn")
        assertEquals("mộtKết quả hai", field.text)
    }

    @Test
    fun followUpSendsTheDraftAndTheRequest() {
        field.set("toi di hoc")
        tapTool("Viết lại")
        sent()
        await { shows("Chèn") }
        type("ngawns hown")
        service.onEnter()
        val second = sent().userText
        assertTrue(second.contains("<ban_nhap>\nKết quả"))
        assertTrue(second.contains("ngắn hơn"))
        assertTrue(second.contains("toi di hoc"))
    }

    @Test
    fun failureDropsThePartialAnswerAndOffersRetry() {
        reply = { _, out ->
            out("nửa câu")
            throw GeminiException("Lỗi mạng")
        }
        field.set("abc")
        tapTool("Viết lại")
        await { shows("Lỗi mạng") }
        assertFalse(shows("nửa câu"))
        assertFalse(shows("Chèn"))
        reply = { _, out -> out("Xong") }
        tap("Thử lại")
        await { shows("Xong") }
    }

    @Test
    fun geminiIsHiddenForPasswordAndIncognito() {
        start(id = 2, type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertFalse(shows("Hỏi Gemini"))
        start(id = 3, options = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        assertFalse(shows("Hỏi Gemini"))
        start(id = 4)
        assertTrue(shows("Gemini"))
    }

    @Test
    fun movingToAPasswordFieldStopsCapturingAndDropsTheAnswer() {
        reply = { _, out -> Thread.sleep(150); out("trễ") }
        field.set("abc")
        tapTool("Viết lại")
        sent()
        start(id = 2, type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertNull(smart.captureConnection)
        Thread.sleep(300)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(shows("trễ"))
        assertEquals("abc", field.text)
    }

    @Test
    fun clipboardIsUsedButNeverWhenMarkedSensitive() {
        val clipboard = service.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("", "tin nhắn"))
        tap("Hỏi Gemini")
        tap("Clipboard")
        tap("Tóm tắt")
        assertTrue(sent().userText.contains("tin nhắn"))
        await { shows("Hỏi mới") }
        assertFalse(shows("Dùng bản này"))
        tap("Hỏi mới")
        clipboard.setPrimaryClip(
            ClipData.newPlainText("", "mat-khau").apply {
                description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            }
        )
        tap("Tóm tắt")
        assertTrue(shows("Clipboard không có văn bản dùng được"))
        assertNull(requests.poll())
    }

    @Test
    fun receivedImageOpensThePanel() {
        SmartInbox.put(SmartInbox.Item(null, GeminiImage(byteArrayOf(1), "image/jpeg")))
        start(id = 9)
        assertTrue(shows("Ảnh đã chọn"))
        tap("Trích dữ liệu")
        assertNotNull(sent().image)
        await { shows("Chèn") }
    }

    @Test
    fun sharedContentWaitsWhileTheFieldIsSensitive() {
        SmartInbox.put(SmartInbox.Item("chia sẻ", null))
        start(id = 2, type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertNull(smart.captureConnection)
        start(id = 3)
        assertTrue(visible().first { it.name == "Nội dung nhận" }.isSelected)
    }

    @Test
    fun nothingIsSentUntilGeminiIsSetUp() {
        GeminiSettings(service, FakeBox).enabled = false
        field.set("abc")
        tap("Sửa lỗi")
        assertTrue(shows("Gemini đang tắt"))
        assertNull(smart.captureConnection)
        type("d")
        assertEquals("abcd", field.text)
        assertNull(requests.poll())
        GeminiSettings(service, FakeBox).enabled = true
        start()
        assertFalse(shows("Gemini đang tắt"))
        assertNotNull(smart.captureConnection)
    }

    @Test
    fun undoRestoresTheOriginal() {
        field.set("Alo toi di hoc nhe", 4, 14)
        tap("Sửa lỗi")
        await { shows("Dùng bản này") }
        tap("Dùng bản này")
        tap("Hoàn tác")
        assertEquals("Alo toi di hoc nhe", field.text)
        assertFalse(shows("Hoàn tác"))
    }

    @Test
    fun anotherStyleReusesTheOriginalText() {
        field.set("toi di hoc")
        tapTool("Viết lại")
        sent()
        await { shows("Dùng bản này") }
        tap("Trang trọng")
        val second = sent().userText
        assertTrue(second.contains("<tai_lieu>\ntoi di hoc\n</tai_lieu>"))
        assertFalse(second.contains("Kết quả"))
    }

    @Test
    fun resultTakesThePlaceOfTheKeysUntilThePromptIsTapped() {
        val keys = visible().first { it is KeyPlaneView }
        field.set("abc")
        tapTool("Viết lại")
        await { shows("Dùng bản này") }
        assertEquals(View.GONE, keys.visibility)
        visible().first { it is PromptField }.performClick()
        assertEquals(View.VISIBLE, keys.visibility)
        tap("Đóng Gemini")
        assertEquals(View.VISIBLE, keys.visibility)
    }

    @Test
    fun longPressDigitIsNotReadAsAVniTone() {
        type("ma")
        service.onLiteral("1")
        assertEquals("ma1", field.text)
    }

    private fun useGeminiApp() {
        GeminiSettings(service, FakeBox).route = GeminiRoute.APP
        shadowOf(service.application).checkActivities(true)
        shadowOf(service.packageManager).addActivityIfNotPresent(ComponentName(GeminiApp.PACKAGE, "Share"))
        shadowOf(service.packageManager).addIntentFilterForActivity(
            ComponentName(GeminiApp.PACKAGE, "Share"),
            IntentFilter(Intent.ACTION_SEND).apply { addCategory(Intent.CATEGORY_DEFAULT); addDataType("text/plain") }
        )
    }

    private fun copyInGemini(text: String, at: Long = System.currentTimeMillis() + 1000) {
        service.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", text))
        val copied = service.getSystemService(ClipboardManager::class.java).primaryClipDescription!!
        ClipDescription::class.java.getDeclaredMethod("setTimestamp", Long::class.java).invoke(copied, at)
    }

    @Test
    fun geminiAppGetsTheRequestAndItsAnswerComesBack() {
        useGeminiApp()
        field.set("Alo toi di hoc nhe", 4, 14)
        tap("Sửa lỗi")
        val sent = shadowOf(service.application).nextStartedActivity
        assertEquals(GeminiApp.PACKAGE, sent.`package`)
        assertTrue(sent.getStringExtra(Intent.EXTRA_TEXT)!!.contains("Văn bản:\ntoi di hoc"))
        assertNull(requests.poll())
        start()
        assertFalse(shows("Dán từ Gemini"))
        copyInGemini("tôi đi học")
        start()
        tap("Dán từ Gemini")
        assertEquals("Alo toi di hoc nhe", field.text)
        assertTrue(shows("tôi đi học"))
        tap("Dùng bản này")
        assertEquals("Alo tôi đi học nhe", field.text)
        start()
        assertFalse(shows("Dán từ Gemini"))
    }

    @Test
    fun missingGeminiAppIsExplainedAndKeepsTheQuestion() {
        useGeminiApp()
        shadowOf(service.packageManager).removeActivity(ComponentName(GeminiApp.PACKAGE, "Share"))
        tap("Hỏi Gemini")
        type("xin chaof")
        service.onEnter()
        assertTrue(shows("Máy chưa có ứng dụng Gemini"))
        assertTrue(shows("xin chào"))
    }

    @Test
    fun withoutAKeyTheGeminiAppIsTheDefault() {
        val settings = GeminiSettings(service, FakeBox)
        assertEquals(GeminiRoute.KEY, settings.route)
        settings.apiKey = null
        assertEquals(GeminiRoute.APP, settings.route)
    }

    @Test
    fun toneBarEditsTheWordBeingTyped() {
        type("vieet")
        assertFalse(shows("Hỏi Gemini"))
        assertTrue(visible().first { it.name == "viêt" }.isSelected)
        tap("việt")
        assertEquals("việt", field.text)
        tap("viết")
        assertEquals("viết", field.text)
        tap("viêt")
        assertEquals("viêt", field.text)
        type(" ")
        assertTrue(shows("Hỏi Gemini"))
        type("ma")
        assertEquals(listOf("ma", "má", "mà", "mả", "mã", "mạ"), visible().map { it.name }.filter { it.length == 2 })
    }

    @Test
    fun wordDiffMarksOnlyWhatChanged() {
        val after = "Tôi đi học rồi nhé"
        assertEquals(listOf("Tôi", "rồi"), WordDiff.changed("Toi đi học nhé", after).map { after.substring(it) })
        assertTrue(WordDiff.changed("a b", "a b").isEmpty())
    }

    private fun layOut(): KeyPlaneView {
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        return visible().first { it is KeyPlaneView } as KeyPlaneView
    }

    private fun touch(keys: View, action: Int, xDp: Float, yDp: Float) {
        val density = service.resources.displayMetrics.density
        keys.dispatchTouchEvent(MotionEvent.obtain(0, 0, action, xDp * density, yDp * density, 0))
    }

    @Test
    fun hidingTheKeyboardStopsAHeldDelete() {
        field.set("một hai ba bốn")
        val keys = layOut()
        touch(keys, MotionEvent.ACTION_DOWN, 395f, 145f)
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS)
        assertTrue(field.text.length < "một hai ba bố".length)
        service.onFinishInputView(false)
        val left = field.text
        shadowOf(Looper.getMainLooper()).idleFor(5, TimeUnit.SECONDS)
        assertEquals(left, field.text)
    }

    @Test
    fun aRestingFingerDoesNotRedrawTheKeys() {
        val keys = layOut()
        touch(keys, MotionEvent.ACTION_DOWN, 60f, 30f)
        shadowOf(keys).clearWasInvalidated()
        repeat(20) { touch(keys, MotionEvent.ACTION_MOVE, 60f + it / 10f, 30f) }
        assertFalse(shadowOf(keys).wasInvalidated())
        touch(keys, MotionEvent.ACTION_UP, 62f, 30f)
        assertTrue(shadowOf(keys).wasInvalidated())
        assertEquals("ư", field.text)
    }

    @Test
    fun toneBarKeepsItsViewsWhileTyping() {
        type("ma")
        val before = visible().filter { it.name in listOf("ma", "má") }
        assertEquals(2, before.size)
        type("n")
        assertEquals(before, visible().filter { it.name in listOf("man", "mán") })
    }

    @Test
    fun aRequestStopsSoonAfterTheKeyboardIsHidden() {
        val release = CountDownLatch(1)
        reply = { _, out -> out("một phần"); release.await(5, TimeUnit.SECONDS); out(" còn lại") }
        field.set("abc")
        tapTool("Viết lại")
        sent()
        service.onFinishInputView(false)
        shadowOf(Looper.getMainLooper()).idleFor(29, TimeUnit.SECONDS)
        assertFalse(shows("bị ẩn"))
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        release.countDown()
        start()
        assertTrue(shows("bị ẩn"))
        assertTrue(shows("Thử lại"))
    }

    @Test
    fun aRequestSurvivesAShortGlanceAway() {
        val release = CountDownLatch(1)
        reply = { _, out -> release.await(5, TimeUnit.SECONDS); out("Xong") }
        field.set("abc")
        tapTool("Viết lại")
        sent()
        service.onFinishInputView(false)
        shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.SECONDS)
        start()
        release.countDown()
        await { shows("Xong") }
    }

    @Test
    fun keysFillTheRowAndSplitOnWideScreens() {
        for (page in KeyLayout.Page.entries) {
            val placed = KeyLayout.place(page, 400f, 224f, 5f, 9f, 0f)
            assertTrue(placed.all { it.left >= 0f && it.right <= 400f && it.right > it.left })
        }
        val split = KeyLayout.place(KeyLayout.Page.LETTERS, 800f, 224f, 5f, 9f, 72f).associateBy { it.spec.id }
        assertTrue(split.getValue("y").left - split.getValue("t").right >= 72f)
        assertTrue(split.getValue("g").right - split.getValue("g").left < 80f)
    }
}
