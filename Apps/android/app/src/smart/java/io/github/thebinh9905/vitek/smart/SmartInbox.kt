package io.github.thebinh9905.vitek.smart

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max

/**
 * Hands content from the share/pick activities to the keyboard, which lives in the same process.
 * Memory only: nothing is written to disk, and an item that is not collected expires.
 */
object SmartInbox {
    class Item(val text: String?, val image: GeminiImage?)

    private const val TTL_MS = 10 * 60_000L
    private var item: Item? = null
    private var putAt = 0L
    private val main = Handler(Looper.getMainLooper())

    /** Frees an image nobody collected, instead of holding it for as long as the keyboard runs. */
    private val expire = Runnable { take() }

    @Synchronized
    fun put(value: Item) {
        item = value
        putAt = SystemClock.elapsedRealtime()
        main.removeCallbacks(expire)
        main.postDelayed(expire, TTL_MS)
    }

    @Synchronized
    fun take(): Item? {
        val current = item
        item = null
        return current?.takeIf { SystemClock.elapsedRealtime() - putAt < TTL_MS }
    }
}

/** Decodes an image and re-encodes it as a small JPEG, which also drops EXIF data such as location. */
object SmartImages {
    private const val MAX_SIDE = 1536

    @Throws(IOException::class)
    fun load(resolver: ContentResolver, uri: Uri): GeminiImage {
        val bitmap = decode(resolver, uri)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        bitmap.recycle()
        return GeminiImage(out.toByteArray(), "image/jpeg")
    }

    private fun decode(resolver: ContentResolver, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies EXIF rotation itself.
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val side = max(info.size.width, info.size.height)
                if (side > MAX_SIDE) {
                    val scale = MAX_SIDE.toFloat() / side
                    decoder.setTargetSize(
                        max(1, (info.size.width * scale).toInt()),
                        max(1, (info.size.height * scale).toInt())
                    )
                }
            }
        }
        fun open() = resolver.openInputStream(uri) ?: throw IOException("Cannot open image")
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, options) }
        var sample = 1
        while (max(options.outWidth, options.outHeight) / sample > MAX_SIDE) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return open().use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Cannot decode image")
    }
}
