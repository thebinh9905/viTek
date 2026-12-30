package io.github.thebinh9905.vitek.smart

import androidx.compose.runtime.Composable

/** Smart edition: opt-in Gemini features on top of the same offline typing engine. */
object Edition {
    const val TAGLINE = "Gõ tiếng Việt xử lý trên máy • Chỉ gửi nội dung tới Gemini khi bạn bấm"

    fun createSmartKeyboard(host: SmartKeyboardHost): SmartKeyboard? = GeminiKeyboard(host)

    @Composable
    fun SettingsSection() = GeminiSettingsSection()
}
