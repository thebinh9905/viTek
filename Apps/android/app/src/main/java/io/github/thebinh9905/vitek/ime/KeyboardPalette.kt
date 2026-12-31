package io.github.thebinh9905.vitek.ime

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import io.github.thebinh9905.vitek.R
import io.github.thebinh9905.vitek.ui.VitekTheme

/** Theme colors and type resolved for the View-based keyboard. */
class KeyboardPalette(context: Context) {
    val dark = VitekTheme.isDark(context)
    private val s: ColorScheme = VitekTheme.colors(context, dark)
    private val wallpaper = VitekTheme.usesWallpaper(context)

    val board = s.surfaceContainer.toArgb()
    val key = (if (dark) s.surfaceContainerHighest else s.surfaceContainerLowest).toArgb()
    val onKey = s.onSurface.toArgb()
    val hint = s.onSurfaceVariant.toArgb()
    val modifier = s.secondaryContainer.toArgb()
    val onModifier = s.onSecondaryContainer.toArgb()
    val primary = s.primary.toArgb()
    val onPrimary = s.onPrimary.toArgb()

    /** The one gold action on a surface: Enter, or "Dùng bản này". */
    val accent = (if (wallpaper) s.primary else VitekTheme.GOLD).toArgb()
    val onAccent = (if (wallpaper) s.onPrimary else VitekTheme.ON_GOLD).toArgb()
    val highlight = s.tertiaryContainer.toArgb()
    val onHighlight = s.onTertiaryContainer.toArgb()
    val card = (if (dark) s.surfaceContainerHigh else s.surfaceContainerLowest).toArgb()
    val outlineVariant = s.outlineVariant.toArgb()

    val regular: Typeface = font(context, R.font.be_vietnam_pro_regular)
    val medium: Typeface = font(context, R.font.be_vietnam_pro_medium)
    val semibold: Typeface = font(context, R.font.be_vietnam_pro_semibold)

    /** The side of a keycap, seen as a darker lip under its face. */
    fun edge(face: Int): Int = over(if (dark) Color.Black else Color(0xFF0B2A5B), if (dark) 0.42f else 0.22f, face)

    /** M3 pressed state layer: 12% of the content color over the container. */
    fun pressed(container: Int, content: Int): Int = over(Color(content), 0.12f, container)

    private fun over(top: Color, alpha: Float, base: Int) = top.copy(alpha = alpha).compositeOver(Color(base)).toArgb()

    private fun font(context: Context, id: Int) = ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT
}
