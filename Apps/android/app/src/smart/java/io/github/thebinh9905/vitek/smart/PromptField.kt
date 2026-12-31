package io.github.thebinh9905.vitek.smart

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.view.MotionEvent
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.widget.EditText

/**
 * Prompt box inside the keyboard window. An IME window never takes focus, so the field exposes its own
 * [InputConnection] for the typing engine to write to and draws the caret itself.
 */
class PromptField(context: Context, caretColor: Int) : EditText(context) {
    private val caret = Paint().apply { color = caretColor }

    /** False while the keys are hidden, when a caret would suggest that typing is possible. */
    var showsCaret = true

    var capturing = false
        set(value) {
            field = value
            invalidate()
        }

    val connection: InputConnection = object : BaseInputConnection(this, true) {
        override fun getEditable(): Editable = this@PromptField.text

        override fun getExtractedText(request: ExtractedTextRequest?, flags: Int) = ExtractedText().apply {
            text = this@PromptField.text.toString()
            selectionStart = this@PromptField.selectionStart.coerceAtLeast(0)
            selectionEnd = this@PromptField.selectionEnd.coerceAtLeast(0)
        }
    }

    init {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        showSoftInputOnFocus = false
        isFocusable = false
        isFocusableInTouchMode = false
        isLongClickable = false
        maxLines = 3
    }

    /** Without focus EditText does not move its caret on tap, so do it here. */
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            Selection.setSelection(text, getOffsetForPosition(event.x, event.y).coerceIn(0, text.length))
            invalidate()
        }
        return super.onTouchEvent(event)
    }

    fun moveCaret(delta: Int) {
        val target = (selectionEnd.coerceAtLeast(0) + delta).coerceIn(0, text.length)
        Selection.setSelection(text, target)
        invalidate()
    }

    fun clear() {
        text.clear()
        Selection.setSelection(text, 0)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val l = layout ?: return
        if (!capturing || !showsCaret) return
        val at = selectionEnd.coerceIn(0, text.length)
        val line = l.getLineForOffset(at)
        val x = totalPaddingLeft + l.getPrimaryHorizontal(at)
        val w = 2f * resources.displayMetrics.density
        val top = totalPaddingTop.toFloat()
        canvas.drawRect(x, top + l.getLineTop(line), x + w, top + l.getLineBottom(line), caret)
    }
}
