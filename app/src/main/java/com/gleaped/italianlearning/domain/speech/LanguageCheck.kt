package com.gleaped.italianlearning.domain.speech

import com.gleaped.italianlearning.domain.dictionary.WordNormalizer

/**
 * Whether a transcript looks like Italian. Parakeet detects the language by itself and, with a
 * learner's accent, can slip into English, Spanish or other languages; such a transcript is then
 * checked again by Whisper, which is told the speech is Italian.
 */
object LanguageCheck {
    private val SPLIT = Regex("[\\s,.;:!?¿¡\"«»“”()\\[\\]…-]+")

    /** The ways each word of [text] could appear in the dictionary: whole, then after an apostrophe ("l'acqua" → acqua). */
    fun words(text: String): List<List<String>> =
        text.split(SPLIT).filter { w -> w.any { it.isLetter() } }.map { w ->
            val whole = WordNormalizer.normalize(w)
            val cut = w.indexOfLast { it == '\'' || it == '’' }
            val after = if (cut >= 0) w.substring(cut + 1) else ""
            listOfNotNull(whole, after.takeIf { it.isNotEmpty() }?.let { WordNormalizer.normalize(it) }).distinct()
        }

    /** Every candidate form in [text], to look up in the dictionary at once. */
    fun forms(text: String): Set<String> = words(text).flatten().toSet()

    /** Letters outside the Latin alphabet (Cyrillic, Greek…) never belong in an Italian answer. */
    fun hasForeignScript(text: String): Boolean =
        text.any { it.isLetter() && Character.UnicodeScript.of(it.code) != Character.UnicodeScript.LATIN }

    /**
     * True when [text] probably is not Italian, given the forms the dictionary knows ([known]).
     * Names and rare words are not in the word list, so half the words is enough.
     */
    fun looksForeign(text: String, known: Set<String>): Boolean {
        if (hasForeignScript(text)) return true
        val words = words(text)
        if (words.isEmpty()) return false
        val italian = words.count { candidates -> candidates.any { it in known } }
        return italian * 2 < words.size
    }
}
