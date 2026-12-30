package io.github.thebinh9905.vitek.ime

import android.content.Context
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.thebinh9905.vitek.R
import io.github.thebinh9905.vitek.core.ToneOptions

/**
 * Shows the word being typed with every tone it can take; a tap picks one. The current one is gold.
 * When [idle] marks are given, the row offers them and the owl between words.
 */
class ToneBarView(
    context: Context,
    private val palette: KeyboardPalette,
    private val idle: Idle?,
    private val onPick: (ToneOptions.Option) -> Unit
) : LinearLayout(context) {
    class Idle(val onOwl: () -> Unit, val onMark: (String) -> Unit)

    private val density = resources.displayMetrics.density
    private var shown = emptyList<ToneOptions.Option>()

    init {
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(palette.board)
        setPadding(dp(4), 0, dp(4), 0)
        showIdle()
    }

    private fun showIdle() {
        val actions = idle ?: return
        addView(
            ImageView(context).apply {
                setImageResource(R.drawable.vitek_owl_face)
                setPadding(dp(6), dp(6), dp(6), dp(6))
                contentDescription = "Mở viTek"
                setOnClickListener { actions.onOwl() }
            },
            LayoutParams(dp(48), dp(48))
        )
        for (mark in MARKS) {
            addView(
                TextView(context).apply {
                    text = mark
                    textSize = 19f
                    typeface = palette.medium
                    gravity = Gravity.CENTER
                    setTextColor(palette.hint)
                    setOnClickListener { actions.onMark(mark) }
                },
                LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            )
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(HEIGHT_DP), MeasureSpec.EXACTLY))

    fun render(options: List<ToneOptions.Option>) {
        if (options == shown) return
        shown = options
        removeAllViews()
        if (options.isEmpty()) showIdle()
        for (option in options) {
            val face = if (option.selected) palette.accent else palette.key
            val ink = if (option.selected) palette.onAccent else palette.onKey
            addView(
                TextView(context).apply {
                    text = option.word
                    textSize = if (option.word.length > 5) 14f else 16f
                    typeface = if (option.selected) palette.semibold else palette.medium
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setTextColor(ink)
                    background = KeycapDrawable(face, palette.pressed(face, ink), palette.edge(face), density)
                    isSelected = option.selected
                    setOnClickListener { onPick(option) }
                },
                LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), 0, dp(2), 0) }
            )
        }
    }

    private fun dp(v: Int) = (v * density).toInt()

    companion object {
        const val HEIGHT_DP = 48
        private val MARKS = listOf("?", "!", ":", "-", "@", "/", "\"", "₫")
    }
}
