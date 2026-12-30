package io.github.thebinh9905.vitek.ime

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/**
 * viTek's signature shape: the raised keycap the mascot leans on. A face sits on a darker lip and sinks
 * onto it when pressed. Used for keys, tone choices, and writing tools.
 */
object Keycap {
    const val RADIUS_DP = 10f
    const val DEPTH_DP = 2.5f

    /** Draws a keycap and returns how far its face has moved down, so content can follow. */
    fun draw(
        canvas: Canvas, paint: Paint, left: Float, top: Float, right: Float, bottom: Float,
        face: Int, edge: Int, pressed: Boolean, density: Float
    ): Float {
        val radius = RADIUS_DP * density
        val depth = DEPTH_DP * density
        val sink = if (pressed) depth * 0.8f else 0f
        paint.color = edge
        canvas.drawRoundRect(left, top + depth, right, bottom, radius, radius, paint)
        paint.color = face
        canvas.drawRoundRect(left, top + sink, right, bottom - depth + sink, radius, radius, paint)
        return sink
    }
}

class KeycapDrawable(
    private val face: Int, private val pressedFace: Int, private val edge: Int, private val density: Float
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pressed = false

    override fun draw(canvas: Canvas) {
        val b = bounds
        Keycap.draw(
            canvas, paint, b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
            if (pressed) pressedFace else face, edge, pressed, density
        )
    }

    override fun isStateful() = true

    override fun onStateChange(state: IntArray): Boolean {
        val now = android.R.attr.state_pressed in state
        if (now == pressed) return false
        pressed = now
        invalidateSelf()
        return true
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
