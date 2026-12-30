package io.github.thebinh9905.vitek.smart

import androidx.compose.runtime.Composable

/** Offline edition: no Gemini, no network code, no INTERNET permission. */
object Edition {
    const val TAGLINE = "100% offline • Không xin quyền INTERNET • Hỗ trợ 16 KB memory page"

    fun createSmartKeyboard(@Suppress("UNUSED_PARAMETER") host: SmartKeyboardHost): SmartKeyboard? = null

    @Composable
    fun SettingsSection() = Unit
}
