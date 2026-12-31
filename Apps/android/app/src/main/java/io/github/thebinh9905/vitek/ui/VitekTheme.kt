package io.github.thebinh9905.vitek.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.thebinh9905.vitek.R

/**
 * viTek's Material 3 theme: the owl's blue as primary and the gold of its brow as tertiary. The user can
 * switch to wallpaper colors on Android 12+.
 */
object VitekTheme {
    /** Brand gold for the one key action on a surface; always paired with [ON_GOLD]. */
    val GOLD = Color(0xFFF7B529)
    val ON_GOLD = Color(0xFF2B1D00)

    fun usesWallpaper(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Appearance(context).wallpaperColors

    fun colors(context: Context, dark: Boolean = isDark(context)): ColorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Appearance(context).wallpaperColors ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DARK
        else -> LIGHT
    }

    fun isDark(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    private val LIGHT = lightColorScheme(
        primary = Color(0xFF0A58CF), onPrimary = Color.White,
        primaryContainer = Color(0xFFD6E5FF), onPrimaryContainer = Color(0xFF001B47),
        secondary = Color(0xFF4A5E80), onSecondary = Color.White,
        secondaryContainer = Color(0xFFC9DBF8), onSecondaryContainer = Color(0xFF0B2A5B),
        tertiary = Color(0xFF7A5900), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE2A3), onTertiaryContainer = Color(0xFF2B1D00),
        background = Color(0xFFF5F9FF), onBackground = Color(0xFF0F1B2E),
        surface = Color(0xFFF5F9FF), onSurface = Color(0xFF0F1B2E),
        surfaceVariant = Color(0xFFDCE5F3), onSurfaceVariant = Color(0xFF43516A),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEFF5FE),
        surfaceContainer = Color(0xFFE6EEFB), surfaceContainerHigh = Color(0xFFDEE8F7),
        surfaceContainerHighest = Color(0xFFD6E1F3), surfaceBright = Color(0xFFF5F9FF),
        outline = Color(0xFF6C7A94), outlineVariant = Color(0xFFBCC9DE)
    )

    private val DARK = darkColorScheme(
        primary = Color(0xFFA6C8FF), onPrimary = Color(0xFF002F69),
        primaryContainer = Color(0xFF0B4396), onPrimaryContainer = Color(0xFFD6E5FF),
        secondary = Color(0xFFB4C7E8), onSecondary = Color(0xFF1D3050),
        secondaryContainer = Color(0xFF2A4472), onSecondaryContainer = Color(0xFFD8E5FF),
        tertiary = Color(0xFFF9C24F), onTertiary = Color(0xFF402D00),
        tertiaryContainer = Color(0xFF5C4300), onTertiaryContainer = Color(0xFFFFE2A3),
        background = Color(0xFF0A111E), onBackground = Color(0xFFE2EAF7),
        surface = Color(0xFF0A111E), onSurface = Color(0xFFE2EAF7),
        surfaceVariant = Color(0xFF37445B), onSurfaceVariant = Color(0xFFB7C4DA),
        surfaceContainerLowest = Color(0xFF060B15), surfaceContainerLow = Color(0xFF0E1626),
        surfaceContainer = Color(0xFF111B2E), surfaceContainerHigh = Color(0xFF1A2740),
        surfaceContainerHighest = Color(0xFF243452), surfaceBright = Color(0xFF30425F),
        outline = Color(0xFF8290A8), outlineVariant = Color(0xFF37445B)
    )

    private val BE_VIETNAM = FontFamily(
        Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
        Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
        Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold)
    )

    internal val TYPE = Typography().run {
        fun TextStyle.own(weight: FontWeight? = null) = copy(fontFamily = BE_VIETNAM, fontWeight = weight ?: fontWeight)
        copy(
            headlineLarge = headlineLarge.own(FontWeight.SemiBold), headlineMedium = headlineMedium.own(FontWeight.SemiBold),
            headlineSmall = headlineSmall.own(FontWeight.SemiBold), titleLarge = titleLarge.own(FontWeight.SemiBold),
            titleMedium = titleMedium.own(FontWeight.SemiBold), titleSmall = titleSmall.own(FontWeight.SemiBold),
            bodyLarge = bodyLarge.own(), bodyMedium = bodyMedium.own(), bodySmall = bodySmall.own(),
            labelLarge = labelLarge.own(), labelMedium = labelMedium.own(), labelSmall = labelSmall.own()
        )
    }
}

@Composable
fun VitekTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(VitekTheme.colors(LocalContext.current, dark), typography = VitekTheme.TYPE, content = content)
}
