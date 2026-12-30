package io.github.thebinh9905.vitek.smart

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** What the panel shows. The controller owns it; the view only draws it. */
data class PanelState(
    val open: Boolean = false,
    val setupMessage: String? = null,
    val sources: List<Chip> = emptyList(),
    val answer: String = "",
    val status: String? = null,
    val busy: Boolean = false,
    val canReplace: Boolean = false,
    val canRetry: Boolean = false
) {
    data class Chip(val id: String, val label: String, val selected: Boolean)

    val hasAnswer get() = answer.isNotEmpty()
}

/** Toolbar plus the Gemini panel shown above the keys. */
class GeminiPanelView(context: Context, private val listener: Listener) : LinearLayout(context) {
    interface Listener {
        fun onOpen()
        fun onClose()
        fun onOpenSettings()
        fun onSource(id: String)
        fun onAction(action: GeminiAction)
        fun onSend()
        fun onStop()
        fun onInsert()
        fun onReplace()
        fun onCopy()
        fun onRetry()
        fun onNewQuestion()
    }

    private val d = resources.displayMetrics.density
    val prompt = PromptField(context)

    private val toolbar = row()
    private val panel = LinearLayout(context).apply { orientation = VERTICAL }
    private val sourceRow = row()
    private val actionRow = row()
    private val answerText = TextView(context)
    private val answerScroll = MaxHeightScrollView(context, (132 * d).toInt())
    private val status = TextView(context)
    private val resultRow = row()
    private val send = pill("Gửi", ACCENT, Color.WHITE) { if (busy) listener.onStop() else listener.onSend() }
    private val setup = LinearLayout(context).apply { orientation = VERTICAL }
    private val setupText = TextView(context)
    private val promptRow = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
    private val sourceScroll = scroller(sourceRow)
    private val actionScroll = scroller(actionRow)
    private val resultScroll = scroller(resultRow)
    private val toolbarScroll = scroller(toolbar)
    private var busy = false

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor("#DDE3EC"))

        toolbar.addView(pill("✦ Hỏi Gemini", ACCENT, Color.WHITE) { listener.onOpen() })
        for (a in listOf(GeminiAction.FIX, GeminiAction.REWRITE, GeminiAction.TO_ENGLISH, GeminiAction.REPLY)) {
            toolbar.addView(pill(a.label) { listener.onAction(a) })
        }
        addView(toolbarScroll)

        val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(sourceScroll, LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(pill("✕") { listener.onClose() }.apply { contentDescription = "Đóng Gemini" })
        panel.addView(header)

        GeminiAction.entries.forEach { a -> actionRow.addView(pill(a.label) { listener.onAction(a) }) }
        panel.addView(actionScroll)

        answerText.apply {
            textSize = 15f
            setTextColor(INK)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        answerScroll.addView(answerText)
        answerScroll.background = rounded(Color.WHITE)
        panel.addView(answerScroll, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(dp(6), dp(2), dp(6), dp(2)) })

        status.apply {
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(dp(12), dp(4), dp(12), dp(4))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        panel.addView(status)
        panel.addView(resultScroll)

        prompt.apply {
            hint = "Hỏi Gemini…"
            textSize = 15f
            setTextColor(INK)
            setHintTextColor(Color.parseColor("#64748B"))
            background = rounded(Color.WHITE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        promptRow.addView(prompt, LayoutParams(0, WRAP_CONTENT, 1f).apply { setMargins(dp(6), dp(4), dp(6), dp(6)) })
        promptRow.addView(send)
        panel.addView(promptRow)

        setupText.apply {
            textSize = 14f
            setTextColor(INK)
            setPadding(dp(12), dp(4), dp(12), dp(6))
        }
        setup.addView(setupText)
        setup.addView(
            pill("Mở cài đặt viTek", ACCENT, Color.WHITE) { listener.onOpenSettings() },
            LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(12), 0, 0, dp(8)) }
        )
        panel.addView(setup)
        addView(panel)
        render(PanelState())
    }

    fun render(s: PanelState) {
        busy = s.busy
        toolbarScroll.show(!s.open)
        panel.show(s.open)
        prompt.capturing = s.open && s.setupMessage == null
        if (!s.open) return

        val ready = s.setupMessage == null
        val choosing = ready && !s.busy && !s.hasAnswer
        setup.show(!ready)
        setupText.text = s.setupMessage.orEmpty()
        promptRow.show(ready)
        actionScroll.show(choosing)

        sourceRow.removeAllViews()
        if (!choosing) {
            sourceRow.addView(TextView(context).apply {
                text = "✦ Gemini"
                textSize = 15f
                setTextColor(ACCENT)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(6), dp(6), dp(6), dp(6))
            })
        }
        for (chip in if (choosing) s.sources else emptyList()) {
            val view = pill(
                if (chip.selected) "✓ ${chip.label}" else chip.label,
                if (chip.selected) Color.parseColor("#BAE6FD") else Color.WHITE
            ) { listener.onSource(chip.id) }
            view.isSelected = chip.selected
            sourceRow.addView(view)
        }

        answerScroll.show(s.hasAnswer)
        if (answerText.text.toString() != s.answer) answerText.text = s.answer
        status.show(s.status != null)
        status.text = s.status.orEmpty()

        resultScroll.show(!s.busy && (s.hasAnswer || s.canRetry))
        resultRow.removeAllViews()
        if (s.hasAnswer) addAnswerButtons(s)
        if (s.canRetry) resultRow.addView(pill("Thử lại") { listener.onRetry() })
        if (s.hasAnswer) resultRow.addView(pill("Hỏi mới") { listener.onNewQuestion() })

        prompt.hint = if (s.hasAnswer) "Chỉnh tiếp, ví dụ: ngắn hơn…" else "Hỏi Gemini…"
        send.text = if (s.busy) "Dừng" else "Gửi"
    }

    private fun addAnswerButtons(s: PanelState) {
        if (s.canReplace) resultRow.addView(pill("Thay thế", ACCENT, Color.WHITE) { listener.onReplace() })
        resultRow.addView(
            if (s.canReplace) pill("Chèn") { listener.onInsert() }
            else pill("Chèn", ACCENT, Color.WHITE) { listener.onInsert() }
        )
        resultRow.addView(pill("Sao chép") { listener.onCopy() })
    }

    private fun View.show(visible: Boolean) {
        visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun dp(v: Int) = (v * d).toInt()

    private fun row() = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(6), dp(3), dp(6), dp(3))
    }

    private fun scroller(content: View) = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        addView(content)
    }

    private fun rounded(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = 10f * d
    }

    private fun pill(label: String, fill: Int = Color.WHITE, ink: Int = INK, onTap: () -> Unit) =
        TextView(context).apply {
            text = label
            textSize = 14f
            setTextColor(ink)
            typeface = Typeface.create(Typeface.DEFAULT, if (ink == Color.WHITE) Typeface.BOLD else Typeface.NORMAL)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = rounded(fill)
            minHeight = dp(36)
            minWidth = dp(40)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(6) }
            isClickable = true
            setOnClickListener { onTap() }
        }

    private class MaxHeightScrollView(context: Context, private val maxPx: Int) : ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxPx, MeasureSpec.AT_MOST))
    }

    private companion object {
        val ACCENT = Color.parseColor("#0369A1")
        val INK = Color.parseColor("#0F172A")
    }
}
