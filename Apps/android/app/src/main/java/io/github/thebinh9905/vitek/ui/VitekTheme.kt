package io.github.thebinh9905.vitek.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * One Material 3 color scheme for both the app and the keyboard: the wallpaper-based scheme on
 * Android 12+, and a blue scheme on older versions.
 */
object VitekTheme {
    fun colors(context: Context, dark: Boolean = isDark(context)): ColorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DARK
        else -> LIGHT
    }

    fun isDark(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    internal val LIGHT = lightColorScheme(
        primary = Color(0xFF0061A4), onPrimary = Color.White,
        primaryContainer = Color(0xFFD1E4FF), onPrimaryContainer = Color(0xFF001D36),
        secondary = Color(0xFF535F70), onSecondary = Color.White,
        secondaryContainer = Color(0xFFD7E3F7), onSecondaryContainer = Color(0xFF101C2B),
        tertiary = Color(0xFF6B5778), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF2DAFF), onTertiaryContainer = Color(0xFF251431),
        background = Color(0xFFF8F9FF), onBackground = Color(0xFF191C20),
        surface = Color(0xFFF8F9FF), onSurface = Color(0xFF191C20),
        surfaceVariant = Color(0xFFDFE2EB), onSurfaceVariant = Color(0xFF43474E),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF2F3FA),
        surfaceContainer = Color(0xFFECEEF4), surfaceContainerHigh = Color(0xFFE6E8EE),
        surfaceContainerHighest = Color(0xFFE1E2E8),
        outline = Color(0xFF73777F), outlineVariant = Color(0xFFC3C7CF)
    )

    internal val DARK = darkColorScheme(
        primary = Color(0xFF9ECAFF), onPrimary = Color(0xFF003258),
        primaryContainer = Color(0xFF00497D), onPrimaryContainer = Color(0xFFD1E4FF),
        secondary = Color(0xFFBBC7DB), onSecondary = Color(0xFF253140),
        secondaryContainer = Color(0xFF3B4858), onSecondaryContainer = Color(0xFFD7E3F7),
        tertiary = Color(0xFFD6BEE4), onTertiary = Color(0xFF3B2948),
        tertiaryContainer = Color(0xFF523F5F), onTertiaryContainer = Color(0xFFF2DAFF),
        background = Color(0xFF111418), onBackground = Color(0xFFE1E2E8),
        surface = Color(0xFF111418), onSurface = Color(0xFFE1E2E8),
        surfaceVariant = Color(0xFF43474E), onSurfaceVariant = Color(0xFFC3C7CF),
        surfaceContainerLowest = Color(0xFF0B0E13), surfaceContainerLow = Color(0xFF191C20),
        surfaceContainer = Color(0xFF1D2024), surfaceContainerHigh = Color(0xFF272A2F),
        surfaceContainerHighest = Color(0xFF32353A),
        outline = Color(0xFF8D9199), outlineVariant = Color(0xFF43474E)
    )
}

@Composable
fun VitekTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = VitekTheme.colors(LocalContext.current, dark), content = content)
}
