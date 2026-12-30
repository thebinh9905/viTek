package io.github.thebinh9905.vitek.smart

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import io.github.thebinh9905.vitek.R
import io.github.thebinh9905.vitek.ime.KeyboardPalette

/** What the panel shows. The controller owns it; the view only draws it. */
data class PanelState(
    val open: Boolean = false,
    /** Keys are visible and the result card is compact. False gives the card the space of the keys. */
    val typing: Boolean = true,
    val setupMessage: String? = null,
    val sources: List<Chip> = emptyList(),
    val action: GeminiAction? = null,
    val answer: String = "",
    val status: String? = null,
    val busy: Boolean = false,
    val canReplace: Boolean = false,
    val canRetry: Boolean = false,
    val canUndo: Boolean = false
) {
    data class Chip(val id: String, val label: String, val icon: Int, val selected: Boolean)

    val hasAnswer get() = answer.isNotEmpty()

    /** True once a request was made, so the card replaces the source choice. */
    val hasResult get() = busy || hasAnswer || canRetry

    /** The writing tools are laid out as a grid where the keys were. */
    val showsTools get() = !typing && !hasResult && setupMessage == null
}

/**
 * Toolbar and Gemini panel, following Material 3 components (icon buttons, filter and assist chips,
 * filled buttons, 48dp targets) and the flow of Gboard's writing tools: pick a style, review the
 * suggestion in a card where the keys were, then use it or describe a change.
 */
class GeminiPanelView(
    context: Context,
    private val palette: KeyboardPalette,
    private val listener: Listener
) : LinearLayout(context) {
    interface Listener {
        fun onOpen()
        fun onOpenTools()
        fun onClose()
        fun onOpenSettings()
        fun onAddImage()
        fun onUndo()
        fun onSource(id: String)
        fun onAction(action: GeminiAction)
        fun onPromptTap()
        fun onSend()
        fun onStop()
        fun onInsert()
        fun onReplace()
        fun onCopy()
        fun onRetry()
        fun onNewQuestion()
    }

    private val density = resources.displayMetrics.density
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    val prompt = PromptField(context, palette.primary)

    private val toolbar = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), 0, dp(4), 0)
    }
    private val undo = button("Hoàn tác", palette.modifier, palette.onModifier) { listener.onUndo() }
    private val panel = LinearLayout(context).apply { orientation = VERTICAL }
    private val title = label("Gemini", 16f, medium, palette.onKey)
    private val sourceRow = chipRow()
    private val sourceScroll = scroller(sourceRow)
    private val newQuestion = iconButton(R.drawable.ic_chat_add_on, "Hỏi mới") { listener.onNewQuestion() }
    private val actionRow = chipRow()
    private val actionScroll = scroller(actionRow)
    private val tools = ScrollView(context).apply { addView(toolGrid()) }
    private val notice = label("", 13f, regular, palette.hint).apply { setPadding(dp(20), dp(2), dp(20), dp(6)) }

    private val card = LinearLayout(context).apply {
        orientation = VERTICAL
        background = shape(palette.card, 20f)
        clipToOutline = true
    }
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        isIndeterminate = true
        indeterminateTintList = ColorStateList.valueOf(palette.primary)
    }
    private val answer = label("", 16f, regular, palette.onKey).apply {
        setPadding(dp(16), dp(14), dp(16), dp(14))
        setLineSpacing(0f, 1.15f)
    }
    private val answerScroll = ScrollView(context).apply { addView(answer) }
    private val buttons = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), 0, dp(12), dp(4))
    }
    private val copy = iconButton(R.drawable.ic_content_copy, "Sao chép") { listener.onCopy() }
    private val retry = iconButton(R.drawable.ic_refresh, "Thử lại") { listener.onRetry() }
    private val insert = button("Chèn", Color.TRANSPARENT, palette.primary) { listener.onInsert() }
    private val insertFilled = button("Chèn", palette.primary, palette.onPrimary) { listener.onInsert() }
    private val use = button("Dùng bản này", palette.primary, palette.onPrimary) { listener.onReplace() }

    private val promptBox = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = shape(palette.key, 26f)
    }
    private val send = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER
        background = InsetDrawable(ripple(shape(palette.primary, 20f), palette.onPrimary), dp(4))
        imageTintList = ColorStateList.valueOf(palette.onPrimary)
        setOnClickListener { if (busy) listener.onStop() else listener.onSend() }
    }

    private val setup = LinearLayout(context).apply {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(24), dp(4), dp(24), dp(16))
    }
    private val setupText = label("", 14f, regular, palette.hint).apply {
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, dp(12))
    }
    private var busy = false

    init {
        orientation = VERTICAL
        setBackgroundColor(palette.board)
        buildToolbar()
        buildPanel()
        render(PanelState(), 0)
    }

    private fun buildToolbar() {
        fun add(view: View) = toolbar.addView(view, LayoutParams(0, dp(48), 1f))
        val gemini = iconButton(R.drawable.ic_auto_awesome, "Hỏi Gemini") { listener.onOpen() }
        gemini.background = InsetDrawable(ripple(shape(palette.modifier, 20f), palette.onModifier), dp(4))
        gemini.imageTintList = ColorStateList.valueOf(palette.onModifier)
        toolbar.addView(gemini, square(48))
        add(iconButton(R.drawable.ic_edit_note, "Công cụ viết") { listener.onOpenTools() })
        for (a in listOf(GeminiAction.FIX, GeminiAction.TO_ENGLISH, GeminiAction.REPLY)) {
            add(iconButton(a.icon, a.label) { listener.onAction(a) })
        }
        add(iconButton(R.drawable.ic_add_photo_alternate, "Hỏi về một ảnh") { listener.onAddImage() })
        add(iconButton(R.drawable.ic_settings_fill1, "Cài đặt viTek") { listener.onOpenSettings() })
        toolbar.addView(undo, LayoutParams(WRAP_CONTENT, dp(48)))
        addView(toolbar, LayoutParams(MATCH_PARENT, dp(48)))
    }

    private fun buildPanel() {
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
        }
        header.addView(iconButton(R.drawable.ic_close, "Đóng Gemini") { listener.onClose() }, square(48))
        header.addView(title, LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(4) })
        header.addView(sourceScroll, LayoutParams(0, dp(48), 1f))
        header.addView(newQuestion, square(48))
        panel.addView(header, LayoutParams(MATCH_PARENT, dp(48)))
        panel.addView(actionScroll, LayoutParams(MATCH_PARENT, dp(44)))
        panel.addView(tools, LayoutParams(MATCH_PARENT, 0, 1f))

        card.addView(progress, LayoutParams(MATCH_PARENT, dp(4)))
        card.addView(answerScroll, LayoutParams(MATCH_PARENT, 0, 1f))
        buttons.addView(copy, square(48))
        buttons.addView(retry, square(48))
        buttons.addView(View(context), LayoutParams(0, 1, 1f))
        for (b in listOf(insert, insertFilled, use)) {
            buttons.addView(b, LayoutParams(WRAP_CONTENT, dp(48)).apply { marginStart = dp(4) })
        }
        card.addView(buttons, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        panel.addView(card, LayoutParams(MATCH_PARENT, 0, 1f).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) })
        notice.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        panel.addView(notice)

        prompt.apply {
            textSize = 16f
            typeface = regular
            setTextColor(palette.onKey)
            setHintTextColor(palette.hint)
            background = null
            setPadding(dp(20), dp(12), dp(8), dp(12))
            setOnClickListener { listener.onPromptTap() }
        }
        promptBox.addView(prompt, LayoutParams(0, WRAP_CONTENT, 1f))
        promptBox.addView(send, square(48).apply { gravity = Gravity.BOTTOM; marginEnd = dp(2) })
        panel.addView(promptBox, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(dp(8), dp(4), dp(8), dp(6)) })

        setup.addView(setupText)
        setup.addView(
            button("Mở cài đặt", palette.primary, palette.onPrimary) { listener.onOpenSettings() },
            LayoutParams(WRAP_CONTENT, dp(48))
        )
        panel.addView(setup)
        addView(panel)
    }

    /** [keysHeight] is the height the keys leave free when [PanelState.typing] is false. */
    fun render(s: PanelState, keysHeight: Int) {
        busy = s.busy
        val ready = s.setupMessage == null
        toolbar.show(!s.open)
        undo.show(s.canUndo)
        panel.show(s.open)
        prompt.showsCaret = s.typing
        prompt.capturing = s.open && ready
        if (!s.open) return

        // Reading mode fills the space of the keys, so the keyboard does not change height.
        val height = when {
            !ready || (s.typing && !s.hasResult) -> WRAP_CONTENT
            s.typing -> dp(COLLAPSED_DP + 132)
            else -> keysHeight + dp(COLLAPSED_DP)
        }
        if (panel.layoutParams.height != height) {
            panel.layoutParams = LayoutParams(MATCH_PARENT, height)
        }

        setup.show(!ready)
        setupText.text = s.setupMessage.orEmpty()
        title.show(!ready || s.hasResult)
        sourceScroll.show(ready && !s.hasResult)
        newQuestion.show(ready && s.hasResult)
        actionScroll.show(ready && !s.showsTools)
        tools.show(s.showsTools)
        promptBox.show(ready)
        renderSources(s)
        renderActions(s)
        renderCard(s, ready)

        // While a card without an answer is up, the card shows the status itself.
        notice.show(ready && s.status != null && !s.busy && (!s.hasResult || s.hasAnswer))
        notice.text = s.status.orEmpty()

        prompt.hint = if (s.hasAnswer) "Bạn muốn chỉnh gì?" else "Hỏi Gemini"
        send.setImageResource(if (s.busy) R.drawable.ic_stop else R.drawable.ic_arrow_upward)
        send.contentDescription = if (s.busy) "Dừng" else "Gửi"
    }

    private fun renderSources(s: PanelState) {
        sourceRow.removeAllViews()
        for (c in s.sources) {
            val view = chip(c.label, if (c.selected) R.drawable.ic_check else c.icon, c.selected, outlined = true) {
                listener.onSource(c.id)
            }
            sourceRow.addView(view)
        }
    }

    private fun renderActions(s: PanelState) {
        if (actionRow.childCount == 0 || actionRow.tag != s.action) {
            actionRow.tag = s.action
            actionRow.removeAllViews()
            for (a in GeminiAction.entries) {
                actionRow.addView(chip(a.label, a.icon, a == s.action, outlined = false) { listener.onAction(a) })
            }
        }
    }

    private fun renderCard(s: PanelState, ready: Boolean) {
        card.show(ready && s.hasResult)
        progress.visibility = if (s.busy) VISIBLE else INVISIBLE
        // With no answer yet, the card itself carries the progress or error message.
        val shown = s.answer.ifEmpty { s.status.orEmpty() }
        if (answer.text.toString() != shown) answer.text = shown
        answer.setTextColor(if (s.hasAnswer) palette.onKey else palette.hint)
        buttons.show(!s.busy)
        copy.show(s.hasAnswer)
        retry.show(s.canRetry)
        insert.show(s.hasAnswer && s.canReplace)
        insertFilled.show(s.hasAnswer && !s.canReplace)
        use.show(s.canReplace)
    }

    /** Two columns of icon-and-label pills, like Gboard's Material 3 Expressive shortcuts page. */
    private fun toolGrid() = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dp(8), 0, dp(8), 0)
        for (pair in GeminiAction.entries.chunked(2)) {
            val line = LinearLayout(context)
            for (a in pair) {
                val item = label(a.label, 16f, regular, palette.onKey).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    maxLines = 1
                    background = ripple(shape(palette.key, 24f), palette.onKey, 24f)
                    val glyph = context.getDrawable(a.icon)!!.mutate()
                    glyph.setBounds(0, 0, dp(24), dp(24))
                    glyph.setTint(palette.primary)
                    setCompoundDrawables(glyph, null, null, null)
                    compoundDrawablePadding = dp(12)
                    setPadding(dp(18), 0, dp(12), 0)
                    setOnClickListener { listener.onAction(a) }
                }
                line.addView(item, LayoutParams(0, dp(48), 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
            }
            addView(line)
        }
    }

    // Material 3 building blocks

    private fun dp(v: Int) = (v * density).toInt()

    private fun square(size: Int) = LayoutParams(dp(size), dp(size))

    private fun View.show(visible: Boolean) {
        visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun label(value: String, sp: Float, face: Typeface, color: Int) = TextView(context).apply {
        text = value
        textSize = sp
        typeface = face
        setTextColor(color)
    }

    private fun shape(color: Int, radiusDp: Float, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusDp * density
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun ripple(content: Drawable?, ink: Int, radiusDp: Float = 20f) = RippleDrawable(
        ColorStateList.valueOf(Color.argb(31, Color.red(ink), Color.green(ink), Color.blue(ink))),
        content, shape(Color.WHITE, radiusDp)
    )

    private fun iconButton(icon: Int, description: String, onTap: () -> Unit) = ImageView(context).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(palette.hint)
        scaleType = ImageView.ScaleType.CENTER
        background = InsetDrawable(ripple(null, palette.onKey), dp(4))
        contentDescription = description
        tooltipText = description
        setOnClickListener { onTap() }
    }

    /** 40dp tall pill inside a 48dp touch target. */
    private fun button(value: String, fill: Int, ink: Int, onTap: () -> Unit) = label(value, 14f, medium, ink).apply {
        gravity = Gravity.CENTER
        background = InsetDrawable(ripple(shape(fill, 20f), ink), 0, dp(4), 0, dp(4))
        setPadding(dp(20), 0, dp(20), 0)
        maxLines = 1
        setOnClickListener { onTap() }
    }

    private fun chip(value: String, icon: Int, selected: Boolean, outlined: Boolean, onTap: () -> Unit): TextView {
        val ink = if (selected) palette.onModifier else palette.onKey
        val fill = when {
            selected -> palette.modifier
            outlined -> Color.TRANSPARENT
            else -> palette.key
        }
        return label(value, 14f, medium, ink).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            background = InsetDrawable(
                ripple(shape(fill, 18f, palette.outlineVariant.takeIf { outlined && !selected }), ink, 18f),
                0, dp(4), 0, dp(4)
            )
            val glyph = context.getDrawable(icon)!!.mutate()
            glyph.setBounds(0, 0, dp(18), dp(18))
            glyph.setTint(if (selected) palette.onModifier else palette.primary)
            setCompoundDrawables(glyph, null, null, null)
            compoundDrawablePadding = dp(8)
            setPadding(dp(12), 0, dp(16), 0)
            isSelected = selected
            layoutParams = LayoutParams(WRAP_CONTENT, dp(44)).apply { marginEnd = dp(8) }
            setOnClickListener { onTap() }
        }
    }

    private fun chipRow() = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), 0, dp(8), 0)
    }

    private fun scroller(content: View) = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isFillViewport = true
        addView(content)
    }

    private companion object {
        /** Header, style chips and a one-line prompt. */
        const val COLLAPSED_DP = 154
    }
}
