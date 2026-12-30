package io.github.thebinh9905.vitek.ime

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import io.github.thebinh9905.vitek.core.VitekCoreBridge

/**
 * Suggestion strip: up to three candidates in equal columns separated by thin dividers, the best one in
 * medium weight. Inline results (=) and homophone fixes (✦) use the primary color.
 */
class SuggestionStripView(
    context: Context,
    private val palette: KeyboardPalette,
    private val onPick: (Int, VitekCoreBridge.Candidate) -> Unit
) : LinearLayout(context) {

    private val density = resources.displayMetrics.density

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(palette.board)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec((44 * density).toInt(), MeasureSpec.EXACTLY))

    fun render(candidates: List<VitekCoreBridge.Candidate>) {
        removeAllViews()
        candidates.take(3).forEachIndexed { index, candidate ->
            if (index > 0) {
                addView(
                    View(context).apply { setBackgroundColor(palette.outlineVariant) },
                    LayoutParams((1 * density).toInt(), (20 * density).toInt())
                )
            }
            addView(
                TextView(context).apply {
                    text = when (candidate.source) {
                        6 -> "= ${candidate.text}"
                        7 -> "✦ ${candidate.text}"
                        else -> candidate.text
                    }
                    textSize = 16f
                    maxLines = 1
                    gravity = Gravity.CENTER
                    typeface = Typeface.create(if (index == 0) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                    setTextColor(if (candidate.source == 6 || candidate.source == 7) palette.primary else palette.onKey)
                    setOnClickListener { onPick(index, candidate) }
                },
                LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            )
        }
    }
}
