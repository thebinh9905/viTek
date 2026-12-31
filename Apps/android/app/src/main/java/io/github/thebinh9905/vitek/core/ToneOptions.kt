package io.github.thebinh9905.vitek.core

/** The word being typed with each Vietnamese tone, worked out by the typing engine itself. */
class ToneOptions : AutoCloseable {
    /** [key] is the Telex key that turns the current word into [word]. */
    data class Option(val word: String, val key: Char, val selected: Boolean)

    // A separate session, so trying tones never touches what the user is composing.
    private val scratch = VitekCoreBridge()
    private var lastWord = ""
    private var lastOptions = emptyList<Option>()

    fun of(word: String): List<Option> {
        if (word != lastWord) {
            lastOptions = work(word)
            lastWord = word
        }
        return lastOptions
    }

    private fun work(word: String): List<Option> {
        if (word.isEmpty() || word.length > 7 || word.none { it.isLetter() && it !in CONSONANTS }) return emptyList()
        val plain = apply(word, REMOVE) ?: word
        val options = TONES.mapNotNull { key -> apply(plain, key)?.let { Option(it, key, it == word) } }
        if (options.size < 2) return emptyList()
        return listOf(Option(plain, REMOVE, plain == word)) + options
    }

    /** A tone that does not fit is appended as a letter or changes the length; those are dropped. */
    private fun apply(word: String, key: Char): String? {
        scratch.discard()
        if (!scratch.resume(word)) return null
        scratch.handleKey(key.code, VitekCoreBridge.EVENT_CHARACTER)
        return scratch.composition().takeIf { it.length == word.length && it != word }
    }

    override fun close() = scratch.close()

    private companion object {
        const val REMOVE = 'z'
        const val TONES = "sfrxj"
        const val CONSONANTS = "bcdđghklmnpqrstvxBCDĐGHKLMNPQRSTVX"
    }
}
