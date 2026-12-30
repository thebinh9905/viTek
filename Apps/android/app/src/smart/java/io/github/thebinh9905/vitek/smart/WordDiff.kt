package io.github.thebinh9905.vitek.smart

/** Finds which words of a corrected text differ from the original, so they can be highlighted. */
object WordDiff {
    private const val MAX_WORDS = 600
    private val WORD = Regex("\\S+")

    fun changed(before: String, after: String): List<IntRange> {
        val a = WORD.findAll(before).map { it.value }.toList()
        val b = WORD.findAll(after).toList()
        if (a.size > MAX_WORDS || b.size > MAX_WORDS) return emptyList()
        // Longest common subsequence, filled from the end so it can be walked forwards.
        val lcs = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
            lcs[i][j] = if (a[i] == b[j].value) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        }
        val changed = mutableListOf<IntRange>()
        var i = 0
        var j = 0
        while (j < b.size) when {
            i < a.size && a[i] == b[j].value -> { i++; j++ }
            i < a.size && lcs[i + 1][j] >= lcs[i][j + 1] -> i++
            else -> changed += b[j++].range
        }
        return changed
    }
}
