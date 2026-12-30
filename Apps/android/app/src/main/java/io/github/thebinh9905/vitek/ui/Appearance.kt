package io.github.thebinh9905.vitek.ui

import android.content.Context

/** Look-and-feel choices shared by the app and the keyboard. */
class Appearance(context: Context) {
    private val prefs = context.getSharedPreferences("vitek_appearance_v1", Context.MODE_PRIVATE)

    /** Off by default, so viTek keeps its own blue and gold. */
    var wallpaperColors: Boolean
        get() = prefs.getBoolean("wallpaper_colors", false)
        set(value) = prefs.edit().putBoolean("wallpaper_colors", value).apply()

    var toneBar: Boolean
        get() = prefs.getBoolean("tone_bar", true)
        set(value) = prefs.edit().putBoolean("tone_bar", value).apply()
}
