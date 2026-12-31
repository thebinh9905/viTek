package io.github.thebinh9905.vitek.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import io.github.thebinh9905.vitek.R
import io.github.thebinh9905.vitek.core.TouchInputRouter
import kotlin.math.abs
import kotlin.math.min

/**
 * Canvas key plane drawn with Material 3 color roles: multi-touch rollover, key previews, long-press
 * symbols, caps lock, hold-to-delete, space-bar cursor control, and a split layout on wide screens.
 */
class KeyPlaneView(
    context: Context,
    private val palette: KeyboardPalette,
    private val listener: KeyListener
) : View(context) {

    interface KeyListener {
        fun onCharacter(ch: Char)

        /** Text typed as is, bypassing Telex/VNI, such as a digit from a long press. */
        fun onLiteral(text: String)
        fun onBackspace()
        fun onEnter()
        fun onToggleLanguage()
        fun onMoveCursor(delta: Int)
    }

    /** What the Enter key does in the current field; decides its icon. */
    enum class EnterAction(val icon: Int) {
        NEW_LINE(R.drawable.ic_keyboard_return),
        GO(R.drawable.ic_arrow_forward),
        SEARCH(R.drawable.ic_search),
        SEND(R.drawable.ic_send),
        NEXT(R.drawable.ic_arrow_forward),
        DONE(R.drawable.ic_check)
    }

    private enum class Shift { OFF, ONCE, LOCKED }

    private val density = resources.displayMetrics.density
    private val router = TouchInputRouter()
    private val handler = Handler(Looper.getMainLooper())
    private var keys = emptyList<PlacedKey>()
    private val icons = HashMap<Int, Drawable>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    private var page = KeyLayout.Page.LETTERS
    private var shift = Shift.OFF
    private var lastShiftAt = 0L
    private var vietnamese = true
    private var enterAction = EnterAction.NEW_LINE

    /** Colors of a kind of key, worked out once so that drawing allocates nothing. */
    private inner class Look(val face: Int, val ink: Int) {
        val facePressed = palette.pressed(face, ink)
        val edge = palette.edge(face)
    }

    private val letterLook = Look(palette.key, palette.onKey)
    private val modifierLook = Look(palette.modifier, palette.onModifier)
    private val activeLook = Look(palette.primary, palette.onPrimary)
    private val enterLook = Look(palette.accent, palette.onAccent)

    private var backspaceHeld = false
    private var spacePointer = -1
    private var spaceStartX = 0f
    private var spaceCursorMoved = false
    private var previewPointer = -1
    private var altArmed = false

    private val preview = PreviewDrawable()

    private val backspaceRepeat = object : Runnable {
        override fun run() {
            if (!backspaceHeld) return
            listener.onBackspace()
            handler.postDelayed(this, 55L)
        }
    }

    private val showAlt = Runnable {
        val alt = keys.firstOrNull { it.spec.id == router.keyOf(previewPointer) }?.spec?.alt ?: return@Runnable
        altArmed = true
        preview.show(alt, enterLook)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun setVietnamese(enabled: Boolean) {
        if (vietnamese == enabled) return
        vietnamese = enabled
        invalidate()
    }

    fun setEnterAction(action: EnterAction) {
        if (enterAction == action) return
        enterAction = action
        invalidate()
    }

    /** Back to plain letters, as a new field expects. */
    fun reset() {
        if (shift != Shift.OFF) invalidate()
        shift = Shift.OFF
        if (page != KeyLayout.Page.LETTERS) showPage(KeyLayout.Page.LETTERS)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), preferredHeight())

    fun preferredHeight(): Int {
        val screen = resources.displayMetrics
        val landscape = screen.widthPixels > screen.heightPixels
        // 58dp per row on phones. In landscape keep at least half of the screen for the app.
        val rowHeight = if (landscape) min(58f, screen.heightPixels / density * 0.5f / ROWS) else 58f
        return ((rowHeight * ROWS + PAD_TOP + PAD_BOTTOM) * density).toInt()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys()
    }

    private fun layoutKeys() {
        if (width == 0) return
        val side = PAD_SIDE * density
        val split = if (width / density >= 600f) 72f * density else 0f
        keys = KeyLayout.place(
            page, width - side * 2, height - (PAD_TOP + PAD_BOTTOM) * density,
            gapX = 5f * density, gapY = 8f * density, split = split
        ).map { PlacedKey(it.spec, it.left + side, it.top + PAD_TOP * density, it.right + side, it.bottom + PAD_TOP * density) }
        invalidate()
    }

    private fun showPage(next: KeyLayout.Page) {
        page = next
        layoutKeys()
    }

    private fun labelOf(spec: KeySpec): String = when (spec.id) {
        KeyIds.SYMBOLS -> "?123"
        KeyIds.MORE_SYMBOLS -> "=\\<"
        KeyIds.LETTERS -> "ABC"
        KeyIds.LANGUAGE -> if (vietnamese) "VI" else "EN"
        KeyIds.SPACE -> if (vietnamese) "Tiếng Việt" else "English"
        else -> if (shift != Shift.OFF && spec.id[0].isLetter()) spec.id.uppercase() else spec.id
    }

    private fun iconOf(spec: KeySpec): Int = when (spec.id) {
        KeyIds.SHIFT -> when (shift) {
            Shift.OFF -> R.drawable.ic_shift
            Shift.ONCE -> R.drawable.ic_shift_fill1
            Shift.LOCKED -> R.drawable.ic_keyboard_capslock
        }
        KeyIds.DELETE -> R.drawable.ic_backspace
        KeyIds.ENTER -> enterAction.icon
        else -> 0
    }

    override fun onDraw(canvas: Canvas) {
        for (k in keys) {
            val on = (k.spec.id == KeyIds.LANGUAGE && vietnamese) || (k.spec.id == KeyIds.SHIFT && shift != Shift.OFF)
            val look = when {
                k.spec.role == KeyRole.ENTER -> enterLook
                on -> activeLook
                k.spec.role == KeyRole.MODIFIER -> modifierLook
                else -> letterLook
            }
            val content = look.ink
            val down = router.isDown(k.spec.id)
            val sink = Keycap.draw(
                canvas, fill, k.left, k.top, k.right, k.bottom,
                if (down) look.facePressed else look.face, look.edge, down, density
            )
            val cx = (k.left + k.right) / 2
            val cy = (k.top + k.bottom - Keycap.DEPTH_DP * density) / 2 + sink
            val icon = iconOf(k.spec)
            if (icon != 0) {
                drawIcon(canvas, icon, cx, cy, content)
                continue
            }
            val label = labelOf(k.spec)
            text.color = if (k.spec.role == KeyRole.SPACE) palette.hint else content
            text.typeface = if (k.spec.role == KeyRole.MODIFIER && label.length > 1) palette.semibold else palette.medium
            text.textSize = density * when {
                k.spec.role == KeyRole.SPACE -> 14f
                label.length > 1 -> 15f
                else -> 22f
            }
            canvas.drawText(label, cx, cy - (text.descent() + text.ascent()) / 2f, text)
            k.spec.alt?.let {
                text.color = palette.hint
                text.textSize = 10f * density
                canvas.drawText(it, k.right - 8 * density, k.top + 12 * density + sink, text)
            }
        }
    }

    private fun drawIcon(canvas: Canvas, id: Int, cx: Float, cy: Float, color: Int) {
        val icon = icons.getOrPut(id) { context.getDrawable(id)!!.mutate() }
        val half = (12 * density).toInt()
        icon.setTint(color)
        icon.setBounds(cx.toInt() - half, cy.toInt() - half, cx.toInt() + half, cy.toInt() + half)
        icon.draw(canvas)
    }

    private fun keyAt(x: Float, y: Float): PlacedKey? = keys.minByOrNull { it.distance(x, y) }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val pointer = event.getPointerId(index)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                keyAt(event.getX(index), event.getY(index))?.let { press(pointer, it, event.getX(index)) }
            MotionEvent.ACTION_MOVE -> {
                val at = event.findPointerIndex(spacePointer)
                if (at >= 0) dragSpace(event.getX(at))
                // Moving a finger changes nothing on screen, so do not redraw for it.
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> release(pointer)
            MotionEvent.ACTION_CANCEL -> cancelTouches()
            else -> return super.onTouchEvent(event)
        }
        invalidate()
        return true
    }

    private fun press(pointer: Int, key: PlacedKey, x: Float) {
        router.pointerDown(pointer, key.spec.id)
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        when {
            key.spec.id == KeyIds.DELETE -> {
                backspaceHeld = true
                listener.onBackspace()
                handler.postDelayed(backspaceRepeat, 380L)
            }
            key.spec.role == KeyRole.SPACE -> {
                spacePointer = pointer
                spaceStartX = x
                spaceCursorMoved = false
            }
            key.spec.role == KeyRole.LETTER -> showPreview(pointer, key)
        }
    }

    private fun dragSpace(x: Float) {
        val step = 14f * density
        val dx = x - spaceStartX
        if (abs(dx) < step) return
        val move = (dx / step).toInt()
        listener.onMoveCursor(move)
        spaceStartX += move * step
        spaceCursorMoved = true
    }

    private fun release(pointer: Int) {
        val id = router.pointerUp(pointer) ?: return
        val alt = if (pointer == previewPointer && altArmed) keys.firstOrNull { it.spec.id == id }?.spec?.alt else null
        if (pointer == previewPointer) hidePreview()
        val moved = pointer == spacePointer && spaceCursorMoved
        if (pointer == spacePointer) spacePointer = -1
        when {
            id == KeyIds.DELETE -> stopDeleting()
            alt != null -> listener.onLiteral(alt)
            !moved -> dispatchKey(id)
        }
    }

    /** Drops every held key. Also called when the keyboard hides, so a held delete cannot keep running. */
    fun cancelTouches() {
        invalidate()
        stopDeleting()
        hidePreview()
        spacePointer = -1
        router.cancelAll()
    }

    private fun stopDeleting() {
        backspaceHeld = false
        handler.removeCallbacks(backspaceRepeat)
    }

    private fun showPreview(pointer: Int, key: PlacedKey) {
        hidePreview()
        previewPointer = pointer
        if (key.spec.alt != null) handler.postDelayed(showAlt, LONG_PRESS_MS)
        val board = parent as? ViewGroup ?: return
        val half = (key.right - key.left) / 2 + 6 * density
        val cx = left + ((key.left + key.right) / 2).coerceIn(half, width - half)
        val bottom = top + key.top - 2 * density
        preview.setBounds(
            (cx - half).toInt(), (bottom - PREVIEW_DP * density).toInt().coerceAtLeast(0), (cx + half).toInt(), bottom.toInt()
        )
        preview.show(labelOf(key.spec), activeLook)
        board.overlay.add(preview)
    }

    private fun hidePreview() {
        handler.removeCallbacks(showAlt)
        previewPointer = -1
        altArmed = false
        (parent as? ViewGroup)?.overlay?.remove(preview)
    }

    /**
     * The enlarged character above a pressed key. It is drawn over the keyboard itself: a popup would
     * make the system create and destroy a window for every letter typed.
     */
    private inner class PreviewDrawable : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = palette.medium
            textSize = 28 * density
        }
        private var label = ""
        private var look = activeLook

        fun show(label: String, look: Look) {
            this.label = label
            this.look = look
            invalidateSelf()
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            Keycap.draw(
                canvas, paint, b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
                look.face, look.edge, false, density
            )
            glyph.color = look.ink
            canvas.drawText(label, b.exactCenterX(), b.exactCenterY() - (glyph.descent() + glyph.ascent()) / 2, glyph)
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(filter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    override fun onDetachedFromWindow() {
        cancelTouches()
        super.onDetachedFromWindow()
    }

    private fun dispatchKey(id: String) {
        when (id) {
            KeyIds.SHIFT -> toggleShift()
            KeyIds.SYMBOLS -> showPage(KeyLayout.Page.SYMBOLS)
            KeyIds.MORE_SYMBOLS -> showPage(KeyLayout.Page.MORE_SYMBOLS)
            KeyIds.LETTERS -> showPage(KeyLayout.Page.LETTERS)
            KeyIds.LANGUAGE -> listener.onToggleLanguage()
            KeyIds.ENTER -> listener.onEnter()
            else -> {
                val ch = id[0]
                listener.onCharacter(if (shift != Shift.OFF) ch.uppercaseChar() else ch)
                if (shift == Shift.ONCE && ch.isLetter()) shift = Shift.OFF
                // Like other phone keyboards, a space after symbols goes back to letters.
                if (ch == ' ' && page != KeyLayout.Page.LETTERS) showPage(KeyLayout.Page.LETTERS)
            }
        }
    }

    private fun toggleShift() {
        val now = SystemClock.uptimeMillis()
        shift = when {
            shift == Shift.ONCE && now - lastShiftAt < DOUBLE_TAP_MS -> Shift.LOCKED
            shift == Shift.OFF -> Shift.ONCE
            else -> Shift.OFF
        }
        lastShiftAt = now
    }

    private companion object {
        const val ROWS = 4

        /** Fits in the row that is always above the keys. */
        const val PREVIEW_DP = 50f
        const val PAD_TOP = 2f
        const val PAD_BOTTOM = 4f
        const val PAD_SIDE = 3f
        const val LONG_PRESS_MS = 350L
        const val DOUBLE_TAP_MS = 350L
    }
}
