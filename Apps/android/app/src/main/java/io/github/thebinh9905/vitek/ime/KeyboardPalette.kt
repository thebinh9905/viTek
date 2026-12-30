package io.github.thebinh9905.vitek.ime

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import io.github.thebinh9905.vitek.ui.VitekTheme

/** Material 3 color roles resolved to ARGB for the View-based keyboard. */
class KeyboardPalette(context: Context) {
    val dark = VitekTheme.isDark(context)
    private val s: ColorScheme = VitekTheme.colors(context, dark)

    val board = s.surfaceContainer.toArgb()

    /** Letter keys sit one step above the board: white on light, a lighter gray on dark. */
    val key = (if (dark) s.surfaceContainerHighest else s.surfaceContainerLowest).toArgb()
    val onKey = s.onSurface.toArgb()
    val hint = s.onSurfaceVariant.toArgb()
    val modifier = s.secondaryContainer.toArgb()
    val onModifier = (if (dark) s.onSecondaryContainer else s.primary).toArgb()
    val primary = s.primary.toArgb()
    val onPrimary = s.onPrimary.toArgb()
    val card = (if (dark) s.surfaceContainerHigh else s.surfaceContainerLowest).toArgb()
    val outline = s.outline.toArgb()
    val outlineVariant = s.outlineVariant.toArgb()
    val preview = (if (dark) s.surfaceBright else s.surfaceContainerLowest).toArgb()

    /** M3 pressed state layer: 12% of the content color over the container. */
    fun pressed(container: Int, content: Int): Int =
        androidx.compose.ui.graphics.Color(content).copy(alpha = 0.12f)
            .compositeOver(androidx.compose.ui.graphics.Color(container)).toArgb()
}
