package io.github.thebinh9905.vitek.smart

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import io.github.thebinh9905.vitek.ime.KeyboardPalette

/**
 * Seam between the offline keyboard and the optional Smart edition.
 * The `offline` flavor supplies no implementation, so its APK contains no network code.
 */
interface SmartKeyboard {
    /** Non-null while typed keys must go to the prompt box instead of the host app. */
    val captureConnection: InputConnection?

    /** The toolbar row can lend its place to the tone bar while a word is being typed. */
    fun setToolbarVisible(visible: Boolean)

    fun createView(palette: KeyboardPalette): View
    fun onStartInput(info: EditorInfo?, allowed: Boolean, restarting: Boolean)
    /** The keyboard is no longer on screen. */
    fun onHidden()
    fun onSubmit()
    fun onMoveCursor(delta: Int)
    fun destroy()
}

interface SmartKeyboardHost {
    val service: InputMethodService

    /** The host app's connection, never the prompt box. */
    val appConnection: InputConnection?

    /** Commits the word being composed; must run before the typing target changes. */
    fun commitPendingWord()

    /** Called when [SmartKeyboard.captureConnection] may have changed. */
    fun onCaptureChanged()

    /** Hides the keys while the Smart panel shows a result in their place. */
    fun setKeysVisible(visible: Boolean)

    /** Height of the key area in pixels, so a panel can fill the same space. */
    val keysHeight: Int
}
