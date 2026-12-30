package io.github.thebinh9905.vitek.smart

import android.graphics.Bitmap
import android.graphics.Canvas
import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.thebinh9905.vitek.ime.VitekInputMethodService
import io.github.thebinh9905.vitek.ui.ViTekHomeScreen
import io.github.thebinh9905.vitek.ui.VitekTheme
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the keyboard and app to PNG files for design review when VITEK_SCREENSHOT_DIR is set. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class ScreenshotTest(private val mode: String) {
    private val dir = System.getenv("VITEK_SCREENSHOT_DIR")

    private fun save(view: View, name: String, height: Int? = null) {
        shadowOf(Looper.getMainLooper()).idle()
        val width = view.resources.displayMetrics.widthPixels
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            if (height != null) View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
            else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val bitmap = Bitmap.createBitmap(view.measuredWidth, view.measuredHeight, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(dir, "$name-$mode.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun find(v: View, name: String): View? = when {
        v.visibility != View.VISIBLE -> null
        v is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), name) }
        v.contentDescription == name || (v as? android.widget.TextView)?.text?.toString() == name -> v
        else -> null
    }

    @Test
    fun keyboard() {
        assumeTrue(dir != null && System.getenv("VITEK_JNI_LIB_DIR") != null)
        RuntimeEnvironment.setQualifiers("+$mode")
        val service = Robolectric.buildService(VitekInputMethodService::class.java).create().get()
        val settings = GeminiSettings(service, FakeBox).apply { enabled = true; apiKey = "k" }
        val smart = GeminiKeyboard(service, settings) { _, _ ->
            GeminiTransport { _, _, out ->
                out("Chào chị Lan, em gửi chị báo giá đã cập nhật. Chị xem giúp em và phản hồi trước thứ Sáu nhé. Em cảm ơn chị.")
            }
        }
        VitekInputMethodService::class.java.getDeclaredField("smart").apply { isAccessible = true }.set(service, smart)
        val field = GeminiKeyboardTest.AppField(service)
        InputMethodService::class.java.getDeclaredField("mInputConnection")
            .apply { isAccessible = true }.set(service, field.connection)
        val root = service.onCreateInputView()
        service.onStartInputView(
            EditorInfo().apply { packageName = "app"; inputType = InputType.TYPE_CLASS_TEXT; imeOptions = EditorInfo.IME_ACTION_SEARCH },
            false
        )
        save(root, "1-keyboard")
        find(root, "Hỏi Gemini")!!.performClick()
        "vieets loiwf chucs sinh nhaatj".forEach(service::onCharacter)
        save(root, "2-ask")
        find(root, "Đóng Gemini")!!.performClick()
        field.set("chi lan oi em gui bao gia moi, xem roi tra loi truoc thu 6 nha")
        find(root, "Công cụ viết")!!.performClick()
        save(root, "2-tools")
        find(root, "Viết lại")!!.performClick()
        repeat(100) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
        save(root, "3-result")
        find(root, "Dùng bản này")!!.performClick()
        save(root, "4-undo")
        smart.destroy()
    }

    @Test
    fun app() {
        assumeTrue(dir != null)
        RuntimeEnvironment.setQualifiers("+$mode")
        for (tab in 0..1) {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setContent { VitekTheme { ViTekHomeScreen(initialTab = tab) } }
            shadowOf(Looper.getMainLooper()).idle()
            save(activity.window.decorView, "5-app$tab", activity.resources.displayMetrics.heightPixels)
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun modes() = listOf("notnight", "night")
    }
}
