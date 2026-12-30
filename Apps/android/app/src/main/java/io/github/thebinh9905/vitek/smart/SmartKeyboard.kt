package io.github.thebinh9905.vitek.smart

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

/**
 * Seam between the offline keyboard and the optional Smart edition.
 * The `offline` flavor supplies no implementation, so its APK contains no network code.
 */
interface SmartKeyboard {
    /** Non-null while typed keys must go to the prompt box instead of the host app. */
    val captureConnection: InputConnection?

    fun createView(): View
    fun onStartInput(info: EditorInfo?, allowed: Boolean, restarting: Boolean)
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
}
