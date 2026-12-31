package io.github.thebinh9905.vitek.smart

import android.content.ClipDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.widget.Toast
import io.github.thebinh9905.vitek.R
import io.github.thebinh9905.vitek.ime.KeyboardPalette
import io.github.thebinh9905.vitek.ui.MainActivity
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Performs one request on a worker thread. Replaced in tests. */
fun interface GeminiTransport {
    fun stream(request: GeminiRequest, call: GeminiCall, onText: (String) -> Unit)
}

/**
 * Drives the Gemini panel. Nothing is read for sending or sent until the user taps an action or
 * "Gửi", and an answer never reaches the host app until the user taps "Dùng bản này" or "Chèn".
 * Requests go to the Gemini API or to the Gemini app, as chosen in [GeminiSettings.route].
 */
class GeminiKeyboard(
    private val host: SmartKeyboardHost,
    private val settings: GeminiSettings = GeminiSettings(host.service),
    private val transportFor: (key: String, model: String) -> GeminiTransport =
        { key, model -> GeminiClient(key, model).let { c -> GeminiTransport(c::stream) } }
) : SmartKeyboard, GeminiPanelView.Listener {

    private enum class Source(val label: String, val icon: Int) {
        SELECTION("Đoạn chọn", R.drawable.ic_text_select_start),
        FIELD("Cả ô nhập", R.drawable.ic_subject),
        CLIPBOARD("Clipboard", R.drawable.ic_content_paste),
        RECEIVED("Nội dung nhận", R.drawable.ic_inbox)
    }

    /** Text given to Gemini. Only SELECTION and FIELD can later be replaced in place. */
    private class Material(val source: Source, val text: String)

    /** [draft] and [refinement] are set when the user asks to adjust an earlier answer. */
    private class Job(
        val instruction: String,
        val material: Material?,
        val image: GeminiImage?,
        val action: GeminiAction? = null,
        val draft: String? = null,
        val refinement: String? = null
    ) {
        val inPlace get() = material?.source == Source.SELECTION || material?.source == Source.FIELD
    }

    private val context: Context get() = host.service
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newCachedThreadPool { r -> Thread(r, "vitek-gemini").apply { isDaemon = true } }

    private var view: GeminiPanelView? = null
    private var allowed = false
    private var visible = false
    private var fieldKey: String? = null
    private var state = PanelState()

    private var source: Source? = null
    private var received: String? = null
    private var image: GeminiImage? = null
    private var job: Job? = null
    private var call: GeminiCall? = null

    /** A request the user took to the Gemini app, and when. Its answer comes back through the clipboard. */
    private var handOff: Pair<Job, Long>? = null

    /** The last in-place replacement, as (original, replacement). */
    private var undo: Pair<String, String>? = null

    override val captureConnection: InputConnection?
        get() = view?.prompt?.takeIf { it.capturing }?.connection

    override fun setToolbarVisible(visible: Boolean) {
        view?.toolbarVisible = visible
    }

    override fun createView(palette: KeyboardPalette): View {
        stopRequest()
        state = PanelState()
        return GeminiPanelView(context, palette, this).also {
            view = it
            it.show(allowed)
        }
    }

    override fun onStartInput(info: EditorInfo?, allowed: Boolean, restarting: Boolean) {
        this.allowed = allowed
        visible = true
        main.removeCallbacks(giveUp)
        val key = info?.let { "${it.packageName}/${it.fieldId}/${it.inputType}" }
        if (!allowed || (!restarting && key != fieldKey)) {
            undo = null
            close()
        }
        fieldKey = key
        view?.show(allowed)
        if (!allowed) return
        if (!state.open) update { copy(canPasteBack = hasGeminiAnswer()) }
        // The user may be coming back from settings after adding a key.
        if (state.setupMessage != null) onOpen()
        SmartInbox.take()?.let { item ->
            open()
            item.text?.let {
                received = it
                source = Source.RECEIVED
            }
            item.image?.let { image = it }
            refresh()
        }
    }

    override fun onHidden() {
        visible = false
        // Leave time to glance at another app, but do not keep the radio on for an answer nobody reads.
        if (call != null) main.postDelayed(giveUp, HIDDEN_LIMIT_MS)
    }

    private val giveUp = Runnable {
        if (visible || call == null) return@Runnable
        stopRequest()
        endWithoutAnswer("Đã dừng vì bàn phím bị ẩn.")
    }

    override fun onSubmit() = onSend()

    override fun onMoveCursor(delta: Int) {
        view?.prompt?.moveCaret(delta)
    }

    override fun destroy() {
        main.removeCallbacksAndMessages(null)
        stopRequest()
        worker.shutdown()
        view = null
    }

    // Panel events

    override fun onOpen() {
        open()
        if (state.setupMessage == null && !selectedText().isNullOrEmpty()) source = Source.SELECTION
        refresh()
    }

    override fun onOpenTools() {
        onOpen()
        update { copy(typing = false) }
    }

    override fun onClose() = close()

    override fun onOpenSettings() {
        context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onAddImage() {
        if (setupMessage() != null) {
            open()
            return
        }
        context.startActivity(Intent(context, ImagePickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onPromptTap() = update { copy(typing = true) }

    override fun onUndo() {
        val (original, replacement) = undo ?: return
        undo = null
        val ic = host.appConnection
        host.commitPendingWord()
        val intact = ic != null && selectedText().isNullOrEmpty() &&
            ic.getTextBeforeCursor(replacement.length, 0)?.toString() == replacement
        if (ic != null && intact) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(replacement.length, 0)
            ic.commitText(original, 1)
            ic.endBatchEdit()
        } else {
            Toast.makeText(context, "Văn bản đã đổi nên không hoàn tác được.", Toast.LENGTH_SHORT).show()
        }
        update { copy(canUndo = false) }
    }

    override fun onSource(id: String) {
        if (state.busy) return
        when (id) {
            IMAGE -> if (image != null) image = null else {
                onAddImage()
                return
            }
            else -> Source.valueOf(id).let { source = if (source == it) null else it }
        }
        refresh()
    }

    override fun onAction(action: GeminiAction) {
        if (!state.open) open()
        if (state.setupMessage != null) return
        host.commitPendingWord()
        // Another style after a result works on the same original, or on the answer to a question.
        job?.let { last ->
            val material = when {
                last.material != null || last.image != null -> last.material
                state.answer.isNotEmpty() && !state.busy -> Material(Source.RECEIVED, state.answer)
                else -> return
            }
            start(Job(action.instruction, material, last.image, action))
            return
        }
        // With nothing picked, use the selection, then the attached image, then the whole field.
        val chosen = source ?: when {
            !selectedText().isNullOrEmpty() -> Source.SELECTION
            image != null -> null
            else -> Source.FIELD
        }
        val material = chosen?.let { readMaterial(it) ?: return }
        source = chosen
        start(Job(action.instruction, material, image, action))
    }

    override fun onSend() {
        val prompt = view?.prompt ?: return
        if (state.busy || state.setupMessage != null) return
        host.commitPendingWord()
        val typed = prompt.text.toString().trim()
        if (typed.isEmpty()) {
            update { copy(status = "Hãy gõ câu hỏi hoặc chọn một việc ở trên.") }
            return
        }
        val previous = job
        if (previous != null && state.hasAnswer) {
            if (start(Job(previous.instruction, previous.material, previous.image, previous.action, state.answer, typed))) prompt.clear()
            return
        }
        val material = source?.let { readMaterial(it) ?: return }
        if (start(Job(typed, material, image))) prompt.clear()
    }

    override fun onStop() {
        stopRequest()
        endWithoutAnswer("Đã dừng.")
    }

    override fun onNewQuestion() {
        job = null
        refresh()
        update { copy(answer = "", changes = emptyList(), action = null, typing = true, canReplace = false, canRetry = false) }
    }

    override fun onOpenInGemini() {
        job?.let { takeToGemini(Job(it.instruction, it.material, it.image, it.action, state.answer)) }
    }

    /** Shows what the user copied in the Gemini app as the answer to the request they took there. */
    override fun onPasteBack() {
        val (from, _) = handOff ?: return
        val text = clipboardText()?.trim()
        if (text.isNullOrEmpty()) {
            Toast.makeText(context, "Clipboard không có văn bản dùng được.", Toast.LENGTH_SHORT).show()
            return
        }
        open()
        job = from
        refresh()
        update { copy(typing = false, action = from.action, canRetry = true) }
        showAnswer(from, text)
    }

    override fun onRetry() {
        job?.let { start(it) }
    }

    override fun onCopy() {
        clipboard().setPrimaryClip(ClipData.newPlainText("viTek", state.answer))
        update { copy(status = "Đã sao chép.") }
    }

    override fun onInsert() {
        val ic = host.appConnection ?: return
        val text = state.answer
        host.commitPendingWord()
        // Collapse a selection first: "Chèn" adds text and must not overwrite what is selected.
        if (!selectedText().isNullOrEmpty()) {
            val end = extracted(ic)?.let { it.startOffset + maxOf(it.selectionStart, it.selectionEnd) }
            if (end == null || !ic.setSelection(end, end)) {
                update { copy(status = "Không chèn được cạnh đoạn đang chọn. Hãy dùng Sao chép.") }
                return
            }
        }
        ic.commitText(text, 1)
        handOff = null
        close()
    }

    override fun onReplace() {
        val ic = host.appConnection ?: return
        val material = job?.material ?: return
        host.commitPendingWord()
        val replaced = when (material.source) {
            Source.SELECTION -> selectedText() == material.text && ic.commitText(state.answer, 1)
            Source.FIELD -> replaceField(ic, material.text, state.answer)
            else -> false
        }
        if (replaced) {
            undo = material.text to state.answer
            handOff = null
            close()
        } else {
            update { copy(status = "Văn bản gốc đã thay đổi nên viTek không thay thế. Hãy dùng Chèn hoặc Sao chép.") }
        }
    }

    // Requests

    private fun showAnswer(from: Job, text: String) = update {
        val changes = from.material?.takeIf { from.action == GeminiAction.FIX }?.let { WordDiff.changed(it.text, text) }
        copy(
            busy = false, answer = text, changes = changes.orEmpty(), status = null,
            canReplace = from.inPlace, canRetry = true
        )
    }

    private fun takeToGemini(next: Job): Boolean {
        val text = GeminiPrompt.readable(next.instruction, next.material?.text, next.draft, next.refinement)
        val problem = GeminiApp.open(context, text, next.image)
        if (problem != null) {
            update { copy(status = problem) }
            return false
        }
        handOff = next to System.currentTimeMillis()
        Toast.makeText(context, "Sao chép câu trả lời trong Gemini rồi quay lại đây.", Toast.LENGTH_LONG).show()
        close()
        return true
    }

    /** Looks only at when something was copied. The content is read after the user taps "Dán từ Gemini". */
    private fun hasGeminiAnswer(): Boolean {
        val (_, leftAt) = handOff ?: return false
        if (System.currentTimeMillis() - leftAt > HAND_OFF_TTL_MS) {
            handOff = null
            return false
        }
        val copied = clipboard().primaryClipDescription ?: return false
        return copied.timestamp > leftAt && copied.hasMimeType("text/*")
    }

    /** Returns false when the request could not go anywhere, so the typed question is kept. */
    private fun start(next: Job): Boolean {
        if (settings.route == GeminiRoute.APP) {
            return takeToGemini(next)
        }
        if (!settings.hasKey) {
            update { copy(setupMessage = setupMessage()) }
            return false
        }
        stopRequest()
        job = next
        val current = GeminiCall()
        call = current
        val request = GeminiPrompt.build(next.instruction, next.material?.text, next.image, next.draft, next.refinement)
        refresh()
        update { copy(busy = true, typing = false, action = next.action, answer = "", changes = emptyList(), status = "Gemini đang trả lời…", canReplace = false, canRetry = false) }
        val answer = StringBuffer()
        val drawPending = AtomicBoolean()
        worker.execute {
            val failure = try {
                val key = settings.apiKey ?: throw GeminiException("Không đọc được khóa đã lưu. Hãy nhập lại trong cài đặt viTek.")
                transportFor(key, settings.model).stream(request, current) { piece ->
                    answer.append(piece)
                    // Pieces can arrive many times a second; draw them together.
                    if (drawPending.compareAndSet(false, true)) {
                        main.postDelayed({
                            drawPending.set(false)
                            if (visible && call === current) update { copy(answer = answer.toString()) }
                        }, DRAW_EVERY_MS)
                    }
                }
                null
            } catch (e: GeminiException) {
                e.message
            }
            onMain(current) {
                call = null
                if (failure == null) {
                    showAnswer(next, answer.toString().trim())
                } else {
                    endWithoutAnswer(failure)
                }
            }
        }
        return true
    }

    /** Half an answer must not look finished, so it is dropped and any earlier draft comes back. */
    private fun endWithoutAnswer(reason: String) {
        val draft = job?.draft
        update {
            copy(
                busy = false, answer = draft.orEmpty(), changes = emptyList(), status = reason,
                canReplace = draft != null && job?.inPlace == true, canRetry = job != null
            )
        }
    }

    /** Ignores results of a request the user has since stopped or replaced. */
    private fun onMain(owner: GeminiCall, block: () -> Unit) {
        main.post { if (call === owner && !owner.cancelled) block() }
    }

    private fun stopRequest() {
        val running = call ?: return
        call = null
        worker.execute { running.cancel() }
    }

    // Reading and writing the host field

    private fun readMaterial(from: Source): Material? {
        val ic = host.appConnection
        val text = when (from) {
            Source.SELECTION -> selectedText()
            Source.FIELD -> ic?.let(::extracted)?.takeIf { it.startOffset == 0 }?.text?.toString()
            Source.CLIPBOARD -> clipboardText()
            Source.RECEIVED -> received
        }
        val problem = when {
            text.isNullOrBlank() -> when (from) {
                Source.SELECTION -> "Chưa có đoạn nào được chọn."
                Source.FIELD -> "Ô nhập đang trống hoặc ứng dụng không cho đọc. Hãy chọn một đoạn hoặc dùng Clipboard."
                Source.CLIPBOARD -> "Clipboard không có văn bản dùng được."
                Source.RECEIVED -> "Chưa có nội dung nhận."
            }
            text.length > GeminiPrompt.MAX_MATERIAL_CHARS -> "Nội dung quá dài. Hãy chọn một đoạn ngắn hơn."
            else -> null
        }
        if (problem != null) {
            update { copy(status = problem) }
            return null
        }
        return Material(from, text!!)
    }

    private fun selectedText(): String? = host.appConnection?.getSelectedText(0)?.toString()

    private fun extracted(ic: InputConnection) = ic.getExtractedText(
        ExtractedTextRequest().apply {
            hintMaxChars = GeminiPrompt.MAX_MATERIAL_CHARS + 1
            hintMaxLines = Int.MAX_VALUE
        },
        0
    )

    /** Replaces the whole field only when it still holds exactly the text that was sent. */
    private fun replaceField(ic: InputConnection, original: String, replacement: String): Boolean {
        val now = extracted(ic) ?: return false
        if (now.startOffset != 0 || now.text?.toString() != original) return false
        if (!ic.setSelection(0, original.length)) return false
        if (selectedText() != original) {
            ic.setSelection(now.selectionStart, now.selectionEnd)
            return false
        }
        return ic.commitText(replacement, 1)
    }

    private fun clipboard() = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    private fun clipboardText(): String? {
        val clip = clipboard().primaryClip ?: return null
        // Password managers mark secrets; those are never sent.
        val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
        if (clip.description?.extras?.getBoolean(key) == true || clip.itemCount == 0) return null
        return clip.getItemAt(0).text?.toString()
    }

    // State

    private fun open() {
        host.commitPendingWord()
        stopRequest()
        job = null
        undo = null
        update { PanelState(open = true, setupMessage = setupMessage(), usesApp = settings.route == GeminiRoute.APP) }
    }

    private fun close() {
        if (captureConnection != null) host.commitPendingWord()
        stopRequest()
        view?.prompt?.clear()
        source = null
        received = null
        image = null
        job = null
        update { PanelState(canUndo = undo != null, canPasteBack = hasGeminiAnswer()) }
    }

    private fun setupMessage(): String? = when {
        !settings.enabled -> "Gemini đang tắt. Bật trong cài đặt viTek để dùng."
        settings.route == GeminiRoute.KEY && !settings.hasKey -> "Cần khóa Gemini API của bạn. Thêm khóa, hoặc chuyển sang dùng ứng dụng Gemini, trong cài đặt viTek."
        else -> null
    }

    private fun refresh() {
        val chips = Source.entries
            .filter { it != Source.RECEIVED || received != null }
            .map { PanelState.Chip(it.name, it.label, it.icon, it == source) } +
            PanelState.Chip(IMAGE, if (image != null) "Ảnh đã chọn" else "Thêm ảnh", R.drawable.ic_add_photo_alternate, image != null)
        update { copy(sources = chips, status = null) }
    }

    private fun update(change: PanelState.() -> PanelState) {
        state = state.change()
        view?.render(state, host.keysHeight)
        host.setKeysVisible(!state.open || state.typing || state.setupMessage != null)
        host.onCaptureChanged()
    }

    private fun View.show(visible: Boolean) {
        visibility = if (visible) View.VISIBLE else View.GONE
    }

    private companion object {
        const val IMAGE = "IMAGE"
        const val DRAW_EVERY_MS = 100L
        const val HIDDEN_LIMIT_MS = 30_000L
        const val HAND_OFF_TTL_MS = 30 * 60_000L
    }
}
