package io.github.thebinh9905.vitek.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.LinearLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import io.github.thebinh9905.vitek.core.InputConnectionAdapter
import io.github.thebinh9905.vitek.core.ToneOptions
import io.github.thebinh9905.vitek.core.VitekCoreBridge
import io.github.thebinh9905.vitek.smart.Edition
import io.github.thebinh9905.vitek.smart.SmartKeyboard
import io.github.thebinh9905.vitek.smart.SmartKeyboardHost
import io.github.thebinh9905.vitek.ui.Appearance
import io.github.thebinh9905.vitek.ui.MainActivity

/**
 * Android InputMethodService backed by CoreRust/vitek-core via JNI. Typing is fully on-device; the
 * `offline` edition has zero INTERNET permission, the `smart` edition adds an opt-in Gemini panel.
 * Strict password/incognito protection, 120Hz Canvas key plane, and Bluetooth/DeX hardware keyboard support (Tab accept, Alt+1..5, Esc raw-key restore).
 */
class VitekInputMethodService : InputMethodService(), KeyPlaneView.KeyListener, SmartKeyboardHost {
    private var bridge: VitekCoreBridge? = null
    private val directState = InputConnectionAdapter.DirectCommittedState()
    private lateinit var stripView: SuggestionStripView
    private lateinit var keyPlane: KeyPlaneView
    private var currentCandidates: List<VitekCoreBridge.Candidate> = emptyList()
    private var vietnameseEnabled = true
    private var showSuggestions = false
    private var incognitoOrSensitive = false
    private var smart: SmartKeyboard? = null
    private var fieldInfo: EditorInfo? = null
    private var tones: ToneOptions? = null
    private var toneBar: ToneBarView? = null
    private var toneBarOn = true

    override val service: InputMethodService get() = this
    override val appConnection: InputConnection? get() = currentInputConnection

    /** Where typed keys go: the Smart prompt box while it is open, otherwise the host app. */
    private val typingConnection: InputConnection?
        get() = smart?.captureConnection ?: currentInputConnection

    override fun commitPendingWord() {
        val b = bridge ?: return
        InputConnectionAdapter.applyDirectCommands(typingConnection, directState, b.flush())
        directState.reset()
        clearSuggestions()
    }

    override fun onCaptureChanged() {
        if (!::keyPlane.isInitialized) return
        val capturing = smart?.captureConnection != null
        keyPlane.setEnterAction(if (capturing) KeyPlaneView.EnterAction.SEND else enterActionOf(fieldInfo))
    }

    override fun setKeysVisible(visible: Boolean) {
        if (::keyPlane.isInitialized) keyPlane.visibility = if (visible) View.VISIBLE else View.GONE
    }

    override val keysHeight: Int get() = if (::keyPlane.isInitialized) keyPlane.preferredHeight() else 0

    override fun onCreate() {
        super.onCreate()
        bridge = VitekCoreBridge()
        tones = ToneOptions()
        smart = Edition.createSmartKeyboard(this)
    }

    override fun onDestroy() {
        smart?.destroy()
        smart = null
        tones?.close()
        tones = null
        bridge?.close()
        bridge = null
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val palette = KeyboardPalette(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.board)
            // Edge-to-edge windows (targetSdk 35) draw behind the navigation bar.
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = WindowInsetsCompat.toWindowInsetsCompat(insets, v)
                    .getInsets(WindowInsetsCompat.Type.navigationBars())
                v.setPadding(bars.left, 0, bars.right, bars.bottom)
                insets
            }
        }
        window?.window?.let { w ->
            @Suppress("DEPRECATION") // Still needed below Android 15.
            w.navigationBarColor = palette.board
            WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightNavigationBars = !palette.dark
        }
        stripView = SuggestionStripView(this, palette) { _, cand -> acceptCandidate(cand) }
        stripView.visibility = if (showSuggestions) View.VISIBLE else View.GONE
        keyPlane = KeyPlaneView(this, palette, this)
        smart?.let { root.addView(it.createView(palette)) }
        toneBar = ToneBarView(this, palette, ::openApp, ::onLiteral, ::pickTone).also(root::addView)
        root.addView(stripView)
        root.addView(keyPlane)
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        directState.reset()
        fieldInfo = info
        toneBarOn = Appearance(this).toneBar
        val b = bridge ?: return
        val prefs = getSharedPreferences("vitek_backup_v1", MODE_PRIVATE)
        b.setVocabularyPacks(prefs.getString("vocabulary_packs", "") ?: "")
        incognitoOrSensitive = InputConnectionAdapter.isIncognitoOrSensitive(info)
        val forceEnglish = InputConnectionAdapter.shouldForceEnglish(info)
        val effective = !forceEnglish && vietnameseEnabled
        b.setVietnamese(effective)
        if (::keyPlane.isInitialized) {
            keyPlane.setVietnamese(effective)
            keyPlane.setEnterAction(enterActionOf(info))
            if (!restarting) keyPlane.reset()
        }
        smart?.onStartInput(info, allowed = !incognitoOrSensitive, restarting = restarting)
        updateSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        val b = bridge
        if (b != null) {
            InputConnectionAdapter.applyDirectCommands(typingConnection, directState, b.flush())
        }
        directState.reset()
        clearSuggestions()
        if (::keyPlane.isInitialized) keyPlane.cancelTouches()
        smart?.onHidden()
        super.onFinishInputView(finishingInput)
    }

    override fun onCharacter(ch: Char) {
        val b = bridge ?: return
        val ic = typingConnection ?: return
        val res = b.handleKey(ch.code, VitekCoreBridge.EVENT_CHARACTER)
        InputConnectionAdapter.applyDirectCommands(ic, directState, res.commands)
        if (res.passThrough) {
            directState.reset()
            ic.commitText(ch.toString(), 1)
        }
        updateSuggestions()
    }

    override fun onBackspace() {
        val b = bridge ?: return
        val ic = typingConnection ?: return
        val res = b.handleKey(0, VitekCoreBridge.EVENT_BACKSPACE)
        InputConnectionAdapter.applyDirectCommands(ic, directState, res.commands)
        if (res.passThrough) {
            directState.reset()
            ic.deleteSurroundingText(1, 0)
        }
        updateSuggestions()
    }

    override fun onEnter() {
        val b = bridge ?: return
        val ic = typingConnection ?: return
        val res = b.handleKey(0, VitekCoreBridge.EVENT_BOUNDARY)
        InputConnectionAdapter.applyDirectCommands(ic, directState, res.commands)
        directState.reset()
        if (smart?.captureConnection != null) {
            smart?.onSubmit()
            return
        }
        clearSuggestions()
        val action = editorActionOf(fieldInfo)
        if (action == null) ic.commitText("\n", 1) else ic.performEditorAction(action)
    }

    override fun onLiteral(text: String) {
        commitPendingWord()
        typingConnection?.commitText(text, 1)
    }

    /** The action the field asks Enter to perform, or null when Enter should insert a line break. */
    private fun editorActionOf(info: EditorInfo?): Int? {
        val options = info?.imeOptions ?: return null
        if (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return null
        return when (val action = options and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_NONE, EditorInfo.IME_ACTION_UNSPECIFIED -> null
            else -> action
        }
    }

    private fun enterActionOf(info: EditorInfo?) = when (editorActionOf(info)) {
        EditorInfo.IME_ACTION_GO -> KeyPlaneView.EnterAction.GO
        EditorInfo.IME_ACTION_SEARCH -> KeyPlaneView.EnterAction.SEARCH
        EditorInfo.IME_ACTION_SEND -> KeyPlaneView.EnterAction.SEND
        EditorInfo.IME_ACTION_NEXT -> KeyPlaneView.EnterAction.NEXT
        EditorInfo.IME_ACTION_DONE -> KeyPlaneView.EnterAction.DONE
        else -> KeyPlaneView.EnterAction.NEW_LINE
    }

    override fun onToggleLanguage() {
        val b = bridge ?: return
        vietnameseEnabled = !vietnameseEnabled
        InputConnectionAdapter.applyDirectCommands(typingConnection, directState, b.setVietnamese(vietnameseEnabled))
        directState.reset()
        keyPlane.setVietnamese(vietnameseEnabled)
        clearSuggestions()
    }

    override fun onMoveCursor(delta: Int) {
        if (smart?.captureConnection != null) {
            commitPendingWord()
            smart?.onMoveCursor(delta)
            return
        }
        val keyCode = if (delta > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(delta)) {
            sendDownUpKeyEvents(keyCode)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val b = bridge ?: return super.onKeyDown(keyCode, event)
        if (event == null) return super.onKeyDown(keyCode, event)

        // Hardware/DeX shortcuts: Tab accepts #1, Alt+1..5 picks directly, Esc restores raw keys.
        if (currentCandidates.isNotEmpty()) {
            if (keyCode == KeyEvent.KEYCODE_TAB && !event.isShiftPressed && !event.isAltPressed && !event.isCtrlPressed) {
                acceptCandidate(currentCandidates[0])
                return true
            }
            if (event.isAltPressed && keyCode in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_5) {
                val idx = keyCode - KeyEvent.KEYCODE_1
                if (idx < currentCandidates.size) {
                    acceptCandidate(currentCandidates[idx])
                    return true
                }
            }
        }
        if (keyCode == KeyEvent.KEYCODE_ESCAPE && b.isComposing) {
            InputConnectionAdapter.applyDirectCommands(typingConnection, directState, b.restoreRawKeys())
            directState.reset()
            clearSuggestions()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun acceptCandidate(cand: VitekCoreBridge.Candidate) {
        val b = bridge ?: return
        val ic = typingConnection ?: return
        val insertion = if (cand.appendsSpace) "${cand.text} " else cand.text
        if (cand.expectedSuffix.isNotEmpty() && cand.replacementUtf16Len >= 0) {
            if (InputConnectionAdapter.replaceVerifiedSuffix(ic, directState, cand.expectedSuffix, insertion)) {
                b.discard()
            }
        } else {
            val prevLen = directState.displayed.length
            b.discard()
            directState.reset()
            ic.beginBatchEdit()
            try {
                if (prevLen > 0) {
                    ic.deleteSurroundingText(prevLen, 0)
                }
                ic.commitText(insertion, 1)
            } finally {
                ic.endBatchEdit()
            }
        }
        clearSuggestions()
    }

    private fun openApp() =
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** Sends the tone's Telex key, so the engine edits the word exactly as if it had been typed. */
    private fun pickTone(option: ToneOptions.Option) {
        if (!option.selected) onCharacter(option.key)
    }

    private fun updateToneBar() {
        val bar = toneBar ?: return
        val b = bridge ?: return
        val inPanel = smart?.captureConnection != null
        val options = if (toneBarOn && !inPanel && b.isVietnamese && b.isComposing) {
            tones?.of(b.composition()).orEmpty()
        } else {
            emptyList()
        }
        bar.render(options)
        // One row is always above the keys: the tones, the Smart toolbar, or common marks. This keeps the
        // height steady and leaves room for the key preview.
        val reserved = smart == null || incognitoOrSensitive
        bar.visibility = if (options.isNotEmpty() || reserved) View.VISIBLE else View.GONE
        smart?.setToolbarVisible(options.isEmpty())
    }

    private fun updateSuggestions() {
        updateToneBar()
        val b = bridge ?: return
        if (!showSuggestions || incognitoOrSensitive || !b.isVietnamese) {
            clearCandidates()
            if (::stripView.isInitialized) {
                stripView.visibility = View.GONE
            }
            return
        }
        val before = InputConnectionAdapter.textBeforeCaret(typingConnection, 512)
        val prefix = b.composition()
        val context = if (prefix.isEmpty() || before.endsWith(prefix)) before else before + prefix
        currentCandidates = b.suggest(context, prefix, 5, true)
        if (::stripView.isInitialized) {
            stripView.visibility = if (currentCandidates.isEmpty()) View.GONE else View.VISIBLE
            stripView.render(currentCandidates)
        }
    }

    private fun clearSuggestions() {
        updateToneBar()
        clearCandidates()
    }

    private fun clearCandidates() {
        currentCandidates = emptyList()
        if (::stripView.isInitialized) {
            stripView.render(emptyList())
        }
    }
}
