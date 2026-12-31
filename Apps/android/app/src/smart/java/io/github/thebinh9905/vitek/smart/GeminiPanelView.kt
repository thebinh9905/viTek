package io.github.thebinh9905.vitek.smart

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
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
import io.github.thebinh9905.vitek.ime.KeycapDrawable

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
    val canUndo: Boolean = false,
    /** Something was copied since the user took a request to the Gemini app. */
    val canPasteBack: Boolean = false,
    /** Requests open the Gemini app instead of being answered here. */
    val usesApp: Boolean = false,
    /** Parts of [answer] to highlight. */
    val changes: List<IntRange> = emptyList()
) {
    data class Chip(val id: String, val label: String, val icon: Int, val selected: Boolean)

    val hasAnswer get() = answer.isNotEmpty()

    /** True once a request was made, so the card replaces the source choice. */
    val hasResult get() = busy || hasAnswer || canRetry

    /** The writing tools are laid out as a grid where the keys were. */
    val showsTools get() = !typing && !hasResult && setupMessage == null
}

/**
 * Toolbar and Gemini panel. Behavior and sizes follow Material 3 (chips, icon buttons, 48dp targets);
 * the look is viTek's own: the owl opens the tools, tools are keycaps, and gold marks the main action.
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
        fun onOpenInGemini()
        fun onPasteBack()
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
    private val regular = palette.regular
    private val medium = palette.medium
    private var state = PanelState()

    /** False while the tone bar uses the toolbar's row. */
    var toolbarVisible = true
        set(value) {
            field = value
            toolbar.show(!state.open && value)
        }

    val prompt = PromptField(context, palette.primary)

    private val toolbar = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), 0, dp(4), 0)
    }
    private val undo = button("Hoàn tác", palette.modifier, palette.onModifier) { listener.onUndo() }
    private val pasteBack = button("Dán từ Gemini", palette.accent, palette.onAccent) { listener.onPasteBack() }
    private val shortcuts = chipRow()
    private val shortcutScroll = scroller(shortcuts)
    private val panel = LinearLayout(context).apply { orientation = VERTICAL }
    private val title = label("Gemini", 16f, palette.semibold, palette.onKey)
    private val sourceRow = chipRow()
    private val sourceScroll = scroller(sourceRow)
    private val newQuestion = iconButton(R.drawable.ic_chat_add_on, "Hỏi mới") { listener.onNewQuestion() }
    private val actionRow = chipRow()
    private val actionScroll = scroller(actionRow)
    private val tools = ScrollView(context)
    private val notice = label("", 13f, regular, palette.hint).apply { setPadding(dp(20), dp(2), dp(20), dp(6)) }

    private val card = LinearLayout(context).apply {
        orientation = VERTICAL
        background = shape(palette.card, 20f)
        clipToOutline = true
    }
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        isIndeterminate = true
        indeterminateTintList = ColorStateList.valueOf(palette.accent)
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
    private val openInGemini = iconButton(R.drawable.ic_open_in_new, "Mở trong Gemini") { listener.onOpenInGemini() }
    private val insert = button("Chèn", Color.TRANSPARENT, palette.primary) { listener.onInsert() }
    private val insertFilled = button("Chèn", palette.accent, palette.onAccent) { listener.onInsert() }
    private val use = button("Dùng bản này", palette.accent, palette.onAccent) { listener.onReplace() }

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
        buildToolbar()
        buildPanel()
        render(PanelState(), 0)
    }

    private fun buildToolbar() {
        val owl = iconButton(R.drawable.vitek_owl_face, "Công cụ viết") { listener.onOpenTools() }.apply {
            imageTintList = null
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        toolbar.addView(owl, square(48))
        shortcuts.addView(chip("Hỏi Gemini", R.drawable.ic_auto_awesome, selected = true, outlined = false) { listener.onOpen() })
        for (a in listOf(GeminiAction.FIX, GeminiAction.REWRITE, GeminiAction.TO_ENGLISH, GeminiAction.REPLY)) {
            shortcuts.addView(chip(a.label, a.icon, selected = false, outlined = false) { listener.onAction(a) })
        }
        shortcuts.setPadding(dp(4), 0, dp(4), 0)
        toolbar.addView(shortcutScroll, LayoutParams(0, dp(48), 1f))
        toolbar.addView(undo, LayoutParams(WRAP_CONTENT, dp(48)))
        toolbar.addView(pasteBack, LayoutParams(WRAP_CONTENT, dp(48)))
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
        buttons.addView(openInGemini, square(48))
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
        state = s
        busy = s.busy
        val ready = s.setupMessage == null
        toolbar.show(!s.open && toolbarVisible)
        undo.show(s.canUndo)
        pasteBack.show(s.canPasteBack && !s.canUndo)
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
        if (s.showsTools && tools.childCount == 0) tools.addView(toolGrid())
        tools.show(s.showsTools)
        promptBox.show(ready)
        renderSources(s)
        renderActions(s)
        renderCard(s, ready)

        // While a card without an answer is up, the card shows the status itself.
        notice.show(ready && s.status != null && !s.busy && (!s.hasResult || s.hasAnswer))
        notice.text = s.status.orEmpty()

        prompt.hint = if (s.hasAnswer) "Bạn muốn chỉnh gì?" else if (s.usesApp) "Hỏi trong ứng dụng Gemini" else "Hỏi Gemini"
        send.setImageResource(when { s.busy -> R.drawable.ic_stop; s.usesApp -> R.drawable.ic_open_in_new; else -> R.drawable.ic_arrow_upward })
        send.contentDescription = if (s.busy) "Dừng" else "Gửi"
    }

    private fun renderSources(s: PanelState) {
        if (sourceRow.tag == s.sources) return
        sourceRow.tag = s.sources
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
        if (answer.text.toString() != shown || s.changes.isNotEmpty()) {
            answer.text = SpannableString(shown).apply {
                for (r in s.changes) {
                    setSpan(BackgroundColorSpan(palette.highlight), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(palette.onHighlight), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        answer.setTextColor(if (s.hasAnswer) palette.onKey else palette.hint)
        buttons.show(!s.busy)
        copy.show(s.hasAnswer)
        retry.show(s.canRetry)
        openInGemini.show(s.hasAnswer && !s.usesApp)
        insert.show(s.hasAnswer && s.canReplace)
        insertFilled.show(s.hasAnswer && !s.canReplace)
        use.show(s.canReplace)
    }

    /** Every tool as a keycap in a three-column pad, like the keys it stands in for. */
    private fun toolGrid() = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dp(4), 0, dp(4), dp(2))
        val tiles = GeminiAction.entries.map { a -> tile(a.label, a.icon) { listener.onAction(a) } } +
            tile("Hỏi về ảnh", R.drawable.ic_add_photo_alternate) { listener.onAddImage() } +
            tile("Cài đặt", R.drawable.ic_settings_fill1) { listener.onOpenSettings() }
        for (three in tiles.chunked(3)) {
            val line = LinearLayout(context)
            for (t in three) line.addView(t, LayoutParams(0, dp(62), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            addView(line)
        }
    }

    private fun tile(value: String, icon: Int, onTap: () -> Unit) = label(value, 13f, medium, palette.onKey).apply {
        gravity = Gravity.CENTER
        maxLines = 1
        includeFontPadding = false
        background = KeycapDrawable(palette.key, palette.pressed(palette.key, palette.onKey), palette.edge(palette.key), density)
        val glyph = context.getDrawable(icon)!!.mutate()
        glyph.setBounds(0, 0, dp(22), dp(22))
        glyph.setTint(palette.primary)
        setCompoundDrawables(null, glyph, null, null)
        compoundDrawablePadding = dp(3)
        setPadding(dp(4), dp(9), dp(4), dp(10))
        setOnClickListener { onTap() }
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
        isHorizontalFadingEdgeEnabled = true
        setFadingEdgeLength(dp(20))
        addView(content)
    }

    private companion object {
        /** Header, style chips and a one-line prompt. */
        const val COLLAPSED_DP = 154
    }
}
