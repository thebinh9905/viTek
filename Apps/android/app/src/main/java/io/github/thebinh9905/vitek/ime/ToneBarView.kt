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
 * Between words the row offers common marks and the owl. Its views are made once and reused, because the
 * bar changes with every letter typed.
 */
class ToneBarView(
    context: Context,
    private val palette: KeyboardPalette,
    private val onOwl: () -> Unit,
    private val onMark: (String) -> Unit,
    private val onPick: (ToneOptions.Option) -> Unit
) : LinearLayout(context) {
    private val density = resources.displayMetrics.density
    private var shown = emptyList<ToneOptions.Option>()
    private val choices = ArrayList<TextView>(6)
    private val plainFace = face(palette.key, palette.onKey)
    private val chosenFace = face(palette.accent, palette.onAccent)

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), 0, dp(4), 0)
        addIdle()
    }

    private fun addIdle() {
        addView(
            ImageView(context).apply {
                setImageResource(R.drawable.vitek_owl_face)
                setPadding(dp(6), dp(6), dp(6), dp(6))
                contentDescription = "Mở viTek"
                setOnClickListener { onOwl() }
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
                    setOnClickListener { onMark(mark) }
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
        while (choices.size < options.size) choices += addChoice(choices.size)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val at = choices.indexOf(child)
            val show = if (at < 0) options.isEmpty() else at < options.size
            child.visibility = if (show) VISIBLE else GONE
        }
        options.forEachIndexed { i, option ->
            choices[i].apply {
                val chosen = option.selected
                if (text.toString() != option.word) text = option.word
                textSize = if (option.word.length > 5) 14f else 16f
                if (isSelected != chosen || background == null) {
                    isSelected = chosen
                    typeface = if (chosen) palette.semibold else palette.medium
                    setTextColor(if (chosen) palette.onAccent else palette.onKey)
                    background = if (chosen) chosenFace() else plainFace()
                }
            }
        }
    }

    private fun addChoice(index: Int) = TextView(context).apply {
        includeFontPadding = false
        gravity = Gravity.CENTER
        maxLines = 1
        setOnClickListener { shown.getOrNull(index)?.let(onPick) }
        addView(this, LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
    }

    private fun face(color: Int, ink: Int): () -> KeycapDrawable {
        val pressed = palette.pressed(color, ink)
        val edge = palette.edge(color)
        return { KeycapDrawable(color, pressed, edge, density) }
    }

    private fun dp(v: Int) = (v * density).toInt()

    companion object {
        const val HEIGHT_DP = 48
        private val MARKS = listOf("?", "!", ":", "-", "@", "/", "\"", "₫")
    }
}
