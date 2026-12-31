package io.github.thebinh9905.vitek.smart

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

/**
 * Hands a request to Google's own Gemini app through the standard share intent. The user is signed in
 * there, so their plan (such as Google AI Pro) applies. viTek never sees that account.
 */
object GeminiApp {
    const val PACKAGE = "com.google.android.apps.bard"

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Returns null when the Gemini app was opened, otherwise why it was not. */
    fun open(context: Context, text: String, image: GeminiImage?): String? = try {
        val intent = Intent(Intent.ACTION_SEND)
            .setPackage(PACKAGE)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Only the latest image is kept, and only as long as the Gemini app may need it.
        val folder = File(context.cacheDir, "gemini").apply { deleteRecursively() }
        if (image != null) {
            folder.mkdirs()
            val file = File(folder, "${System.nanoTime()}.jpg").apply { writeBytes(image.bytes) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.gemini", file)
            intent.setType(image.mimeType).putExtra(Intent.EXTRA_STREAM, uri)
            intent.clipData = ClipData.newRawUri(null, uri)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        null
    } catch (_: ActivityNotFoundException) {
        "Máy chưa có ứng dụng Gemini, hoặc bản đang cài không nhận nội dung chia sẻ."
    } catch (_: IOException) {
        "Không chuẩn bị được ảnh để gửi sang Gemini."
    }
}
