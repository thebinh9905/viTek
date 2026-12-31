package io.github.thebinh9905.vitek.ime

import kotlin.math.max

enum class KeyRole { LETTER, SPACE, MODIFIER, ENTER }

/**
 * One key of a layout. [weight] is in tenths of the row width. [alt] is typed on long press and shown as
 * a small hint. A row whose weights do not add up to 10 is centered.
 */
data class KeySpec(
    val id: String,
    val weight: Float = 1f,
    val role: KeyRole = KeyRole.LETTER,
    val alt: String? = null
)

class PlacedKey(val spec: KeySpec, val left: Float, val top: Float, val right: Float, val bottom: Float) {
    /** Squared distance from a touch to the key's edge; zero inside it. */
    fun distance(x: Float, y: Float): Float {
        val dx = max(0f, max(left - x, x - right))
        val dy = max(0f, max(top - y, y - bottom))
        return dx * dx + dy * dy
    }
}

object KeyIds {
    const val SHIFT = "SHIFT"
    const val DELETE = "DELETE"
    const val SYMBOLS = "SYMBOLS"
    const val MORE_SYMBOLS = "MORE_SYMBOLS"
    const val LETTERS = "LETTERS"
    const val LANGUAGE = "LANGUAGE"
    const val ENTER = "ENTER"
    const val SPACE = " "
}

/** Standard phone key arrangement, plus a VI/EN key next to the space bar. */
object KeyLayout {
    enum class Page { LETTERS, SYMBOLS, MORE_SYMBOLS }

    private fun keys(chars: String, alts: String = "") =
        chars.mapIndexed { i, c -> KeySpec(c.toString(), alt = alts.getOrNull(i)?.toString()) }

    private fun wide(id: String) = KeySpec(id, 1.5f, KeyRole.MODIFIER)

    fun rows(page: Page): List<List<KeySpec>> = when (page) {
        Page.LETTERS -> listOf(
            keys("qwertyuiop", "1234567890"),
            keys("asdfghjkl", "@#\$_&-+()"),
            listOf(wide(KeyIds.SHIFT)) + keys("zxcvbnm", "*\"':;!?") + wide(KeyIds.DELETE)
        )
        Page.SYMBOLS -> listOf(
            keys("1234567890"),
            keys("@#₫_&-+()/"),
            listOf(wide(KeyIds.MORE_SYMBOLS)) + keys("*\"':;!?") + wide(KeyIds.DELETE)
        )
        Page.MORE_SYMBOLS -> listOf(
            keys("~`|•√π÷×§∆"),
            keys("£€$¢^°={}\\"),
            listOf(wide(KeyIds.SYMBOLS)) + keys("%©®™✓[]") + wide(KeyIds.DELETE)
        )
    } + listOf(
        listOf(
            wide(if (page == Page.LETTERS) KeyIds.SYMBOLS else KeyIds.LETTERS),
            KeySpec(",", role = KeyRole.MODIFIER),
            KeySpec(KeyIds.LANGUAGE, 1.2f, KeyRole.MODIFIER),
            KeySpec(KeyIds.SPACE, 3.8f, KeyRole.SPACE),
            KeySpec(".", role = KeyRole.MODIFIER),
            KeySpec(KeyIds.ENTER, 1.5f, KeyRole.ENTER)
        )
    )

    /** Places [page] in a [width] x [height] area. [split] opens a gap in the middle on wide screens. */
    fun place(page: Page, width: Float, height: Float, gapX: Float, gapY: Float, split: Float): List<PlacedKey> {
        val rows = rows(page)
        val pitchY = height / rows.size
        val unit = (width - split) / 10f
        return rows.flatMapIndexed { r, row ->
            val total = row.sumOf { it.weight.toDouble() }.toFloat()
            var at = (10f - total) / 2f
            row.map { spec ->
                val start = at
                at += spec.weight
                // Keys whose center is past the middle move right; the space bar spans the gap.
                val moved = (start + at) / 2 >= 5f
                val shiftLeft = if (moved && spec.role != KeyRole.SPACE) split else 0f
                val shiftRight = if (moved) split else 0f
                PlacedKey(
                    spec,
                    start * unit + shiftLeft + gapX / 2, r * pitchY + gapY / 2,
                    at * unit + shiftRight - gapX / 2, (r + 1) * pitchY - gapY / 2
                )
            }
        }
    }
}
