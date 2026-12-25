package com.gleaped.italianlearning.domain.speech

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer

/** A word of the sentence to say, and whether the recogniser heard it. */
data class SpokenWord(val text: String, val heard: Boolean)

/** Word-by-word feedback on a spoken sentence. Pure Kotlin, no Android dependencies. */
object SpokenWords {
    private val WHITESPACE = Regex("\\s+")

    /**
     * The words of [target] as written, each marked heard or missed. Accents, case and
     * punctuation are ignored, and a word said once counts once ("no, no" needs two).
     */
    fun mark(heard: String, target: String): List<SpokenWord> {
        // Recognisers often write numbers as digits ("ho 3 gatti"); the sentence spells them out.
        val remaining = keys(heard).groupingBy { it }.eachCount().toMutableMap()
        return target.trim().split(WHITESPACE).filter { it.isNotEmpty() }.map { word ->
            // "l'acqua" is two spoken tokens; the written word is heard only if both were.
            val parts = keys(word)
            val keys = parts.map { part -> if ((remaining[part] ?: 0) > 0) part else oneFor(part, remaining) ?: part }
            val need = keys.groupingBy { it }.eachCount()
            val ok = need.all { (key, n) -> (remaining[key] ?: 0) >= n }
            if (ok) keys.forEach { remaining[it] = remaining.getValue(it) - 1 }
            SpokenWord(word, ok)
        }
    }

    /** [text] as comparable tokens: accents, signs, digits and silent letters no longer matter. */
    private fun keys(text: String): List<String> = AnswerNormalizer.tokens(readOut(text)).map { spoken(it) }

    /** "9º piano, 7 €" as it is said: "nono piano, 7 euro". */
    internal fun readOut(text: String): String =
        ORDINAL.replace(text.replace("€", " euro ")) { m ->
            val word = ORDINALS.getOrNull(m.groupValues[1].toInt() - 1) ?: return@replace m.value
            if (m.groupValues[2] == "ª") word.dropLast(1) + "a" else word
        }

    private val ORDINAL = Regex("(?<!\\d)(\\d{1,2})([º°ª])")
    private val ORDINALS = listOf("primo", "secondo", "terzo", "quarto", "quinto", "sesto", "settimo", "ottavo", "nono", "decimo")

    /** Written apart, said the same: a recogniser that writes "o" for "ho" heard it right. */
    private val SILENT_H = mapOf("ho" to "o", "hai" to "ai", "ha" to "a", "hanno" to "anno")

    /** The share of [target] that was heard, from 0 to 1. */
    fun share(heard: String, target: String): Double {
        val marked = mark(heard, target)
        return if (marked.isEmpty()) 1.0 else marked.count { it.heard }.toDouble() / marked.size
    }

    /** What was heard but has no place in [target], for finding what a missed word turned into. */
    fun leftOver(heard: String, target: String): List<String> {
        val expected = keys(target).toMutableList()
        return AnswerNormalizer.tokens(readOut(heard)).filterNot { expected.remove(spoken(it)) }
    }

    /** A digit token as its Italian word; "1" is kept apart, since it may stand for un, una or uno. */
    private fun spoken(token: String): String = when (token) {
        "1" -> DIGIT_ONE
        else -> ItalianNumbers.spell(token) ?: SILENT_H[token] ?: token
    }

    /** A heard "1" counts for the article or number the sentence has there. */
    private fun oneFor(part: String, remaining: Map<String, Int>): String? =
        if (part in ONE_WORDS && (remaining[DIGIT_ONE] ?: 0) > 0) DIGIT_ONE else null

    private const val DIGIT_ONE = "#1"
    private val ONE_WORDS = setOf("un", "una", "uno")

    /** Of the recogniser's [alternatives], the one closest to [target]. */
    fun best(alternatives: List<String>, target: String): String =
        alternatives.maxByOrNull { alt -> mark(alt, target).count { it.heard } }.orEmpty()

    fun allHeard(words: List<SpokenWord>): Boolean = words.all { it.heard }

    /** Whether [heard] already holds every word of [target], so listening can stop. */
    fun coversAll(heard: String, target: String): Boolean {
        val marked = mark(heard, target)
        return marked.isNotEmpty() && allHeard(marked)
    }
}
