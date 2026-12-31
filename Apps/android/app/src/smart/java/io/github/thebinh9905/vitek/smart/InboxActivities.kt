package io.github.thebinh9905.vitek.smart

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat
import java.io.IOException
import kotlin.concurrent.thread

/** Reads the image off the main thread, stores it for the keyboard, then closes the activity. */
private fun ComponentActivity.deliverImage(uri: Uri, text: String?, doneMessage: String?) {
    thread(name = "vitek-image") {
        val image = try {
            SmartImages.load(contentResolver, uri)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        if (image != null) SmartInbox.put(SmartInbox.Item(text, image))
        runOnUiThread {
            val message = if (image == null) "viTek không đọc được ảnh này." else doneMessage
            if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            finish()
        }
    }
}

private const val RECEIVED = "Đã gửi tới bàn phím viTek. Chạm vào một ô nhập để dùng với Gemini."

class ImagePickActivity : ComponentActivity() {
    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) finish() else deliverImage(uri, text = null, doneMessage = null)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }
}

class ReceiveActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = when (intent.action) {
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        }?.toString()?.takeIf { it.isNotBlank() }
        val image = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            // Only content URIs: a file URI from another app could point into viTek's own storage.
            ?.takeIf { it.scheme == "content" && it.authority?.startsWith(packageName) != true }
        when {
            image != null && intent.type?.startsWith("image/") == true -> deliverImage(image, text, RECEIVED)
            text != null -> {
                SmartInbox.put(SmartInbox.Item(text, null))
                Toast.makeText(this, RECEIVED, Toast.LENGTH_LONG).show()
                finish()
            }
            else -> {
                Toast.makeText(this, "Không có nội dung để gửi tới viTek.", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
}
