package com.gleaped.italianlearning.domain.dictionary

import java.text.Normalizer

/**
 * The dictionary's normalisation, identical to `form.form_norm` in dictionary.db
 * (docs/reference-and-dictionary-format.md): lowercase, accents and apostrophes stripped.
 *
 * 1. lowercase (locale-independent)
 * 2. NFD, then every combining mark removed ("andò" → "ando")
 * 3. apostrophes removed (' ’ ‘ ʼ ` ´): "dell'acqua" → "dellacqua", "po'" → "po"
 * 4. whitespace trimmed and collapsed
 */
object WordNormalizer {
    private val marks = Regex("\\p{Mn}+")
    private val apostrophes = Regex("['’‘ʼ`´]")
    private val spaces = Regex("\\s+")

    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(marks, "")
            .replace(apostrophes, "")
            .replace(spaces, " ")
            .trim()

    /** Lowercased and trimmed but with accents kept, for prefix search on lemma.lemma. */
    fun lowerKeepAccents(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC).lowercase().replace(spaces, " ").trim()

    private fun isWordChar(c: Char): Boolean = c.isLetter() || c.category == CharCategory.NON_SPACING_MARK

    private fun isApostrophe(c: Char): Boolean = c == '\'' || c == '’' || c == 'ʼ' || c == '‘'

    /**
     * The word around character [offset] of [text], for long-press lookup. Letters only;
     * an elided article/preposition keeps its apostrophe ("dell'acqua": pressing "dell"
     * gives "dell'", pressing "acqua" gives "acqua"). Null when [offset] is not on a word.
     */
    fun wordAt(text: String, offset: Int): String? {
        if (text.isEmpty()) return null
        var i = offset.coerceIn(0, text.length - 1)
        if (!isWordChar(text[i])) {
            // A press just after the last letter (layouts report the next offset) still counts.
            if (i > 0 && isWordChar(text[i - 1])) i -= 1 else return null
        }
        var start = i
        while (start > 0 && isWordChar(text[start - 1])) start--
        var end = i + 1
        while (end < text.length && isWordChar(text[end])) end++
        val word = text.substring(start, end)
        val elided = end < text.length && isApostrophe(text[end]) &&
            end + 1 < text.length && isWordChar(text[end + 1])
        return if (elided) "$word'" else word
    }

    private const val MAX_SENTENCE = 220
    private val sentenceEnds = setOf('.', '!', '?', '…', '\n', ';')

    /**
     * The sentence around character [offset] of [text], to keep with a word saved from it: a
     * word met in a real sentence is easier to remember. Null when the text is a single word or
     * the sentence is too long to be a useful card example.
     */
    fun sentenceAt(text: String, offset: Int): String? {
        if (text.isBlank()) return null
        val i = offset.coerceIn(0, text.length - 1)
        var start = i
        while (start > 0 && text[start - 1] !in sentenceEnds) start--
        var end = i
        while (end < text.length && text[end] !in sentenceEnds) end++
        // Keep the closing punctuation (and a run of it, "?!"), but not a line break.
        while (end < text.length && text[end] in sentenceEnds && text[end] != '\n') end++
        val sentence = text.substring(start, end).trim().trimStart('-', '–', '—', ' ').trim()
        if (sentence.length > MAX_SENTENCE) return null
        if (sentence.split(Regex("\\s+")).count { w -> w.any { it.isLetter() } } < 3) return null
        return sentence
    }
}
