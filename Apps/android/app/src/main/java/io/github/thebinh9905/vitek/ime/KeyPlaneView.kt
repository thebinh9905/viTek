package io.github.thebinh9905.vitek.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.PopupWindow
import android.widget.TextView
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
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private var page = KeyLayout.Page.LETTERS
    private var shift = Shift.OFF
    private var lastShiftAt = 0L
    private var vietnamese = true
    private var enterAction = EnterAction.NEW_LINE

    private var backspaceHeld = false
    private var spacePointer = -1
    private var spaceStartX = 0f
    private var spaceCursorMoved = false
    private var previewPointer = -1
    private var altArmed = false

    private val previewLabel = TextView(context).apply {
        gravity = Gravity.CENTER
        typeface = regular
        setTextColor(palette.onKey)
        background = GradientDrawable().apply {
            setColor(palette.preview)
            cornerRadius = 16 * density
        }
        elevation = 3 * density
    }
    private val preview = PopupWindow(previewLabel).apply {
        isTouchable = false
        isClippingEnabled = false
        animationStyle = 0
    }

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
        previewLabel.text = alt
        previewLabel.setTextColor(palette.primary)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    init {
        setBackgroundColor(palette.board)
    }

    fun setVietnamese(enabled: Boolean) {
        vietnamese = enabled
        invalidate()
    }

    fun setEnterAction(action: EnterAction) {
        enterAction = action
        invalidate()
    }

    /** Back to plain letters, as a new field expects. */
    fun reset() {
        shift = Shift.OFF
        showPage(KeyLayout.Page.LETTERS)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), preferredHeight())

    fun preferredHeight(): Int {
        val screen = resources.displayMetrics
        val landscape = screen.widthPixels > screen.heightPixels
        // 56dp per row on phones. In landscape keep at least half of the screen for the app.
        val rowHeight = if (landscape) min(56f, screen.heightPixels / density * 0.5f / ROWS) else 56f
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
            gapX = 5f * density, gapY = 9f * density, split = split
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
        KeyIds.LANGUAGE -> R.drawable.ic_language
        KeyIds.ENTER -> enterAction.icon
        else -> 0
    }

    override fun onDraw(canvas: Canvas) {
        val pressed = router.currentHighlights()
        for (k in keys) {
            val shiftOn = k.spec.id == KeyIds.SHIFT && shift != Shift.OFF
            val container = when {
                k.spec.role == KeyRole.ENTER || shiftOn -> palette.primary
                k.spec.role == KeyRole.MODIFIER -> palette.modifier
                else -> palette.key
            }
            val content = when {
                k.spec.role == KeyRole.ENTER || shiftOn -> palette.onPrimary
                k.spec.role == KeyRole.MODIFIER -> palette.onModifier
                else -> palette.onKey
            }
            fill.color = if (k.spec.id in pressed) palette.pressed(container, content) else container
            // Letters use a small corner; wide function keys are full pills.
            val radius = if (k.spec.role == KeyRole.LETTER) 8 * density else (k.bottom - k.top) / 2
            canvas.drawRoundRect(k.left, k.top, k.right, k.bottom, radius, radius, fill)

            val cx = (k.left + k.right) / 2
            val cy = (k.top + k.bottom) / 2
            val icon = iconOf(k.spec)
            if (icon != 0) {
                drawIcon(canvas, icon, cx, cy, content)
                continue
            }
            val label = labelOf(k.spec)
            text.color = if (k.spec.role == KeyRole.SPACE) palette.hint else content
            text.typeface = if (k.spec.role == KeyRole.MODIFIER && label.length > 1) medium else regular
            text.textSize = density * when {
                k.spec.role == KeyRole.SPACE -> 14f
                label.length > 1 -> 15f
                else -> 23f
            }
            canvas.drawText(label, cx, cy - (text.descent() + text.ascent()) / 2f, text)
            k.spec.alt?.let {
                text.color = palette.hint
                text.textSize = 11f * density
                canvas.drawText(it, k.right - 7 * density, k.top + 13 * density, text)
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

    private fun cancelTouches() {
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
        if (windowToken == null) return
        val w = (key.right - key.left + 12 * density).toInt()
        val h = (56 * density).toInt()
        previewLabel.text = labelOf(key.spec)
        previewLabel.setTextColor(palette.onKey)
        previewLabel.textSize = 28f
        preview.width = w
        preview.height = h
        val origin = IntArray(2).also(::getLocationInWindow)
        val x = origin[0] + ((key.left + key.right) / 2 - w / 2f).toInt().coerceIn(0, width - w)
        preview.showAtLocation(this, Gravity.NO_GRAVITY, x, origin[1] + key.top.toInt() - h - (4 * density).toInt())
    }

    private fun hidePreview() {
        handler.removeCallbacks(showAlt)
        previewPointer = -1
        altArmed = false
        if (preview.isShowing) preview.dismiss()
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
        const val PAD_TOP = 2f
        const val PAD_BOTTOM = 4f
        const val PAD_SIDE = 3f
        const val LONG_PRESS_MS = 350L
        const val DOUBLE_TAP_MS = 350L
    }
}
