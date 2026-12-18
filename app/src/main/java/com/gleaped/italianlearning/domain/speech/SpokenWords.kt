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
        val remaining = AnswerNormalizer.tokens(heard).map { spoken(it) }.groupingBy { it }.eachCount().toMutableMap()
        return target.trim().split(WHITESPACE).filter { it.isNotEmpty() }.map { word ->
            // "l'acqua" is two spoken tokens; the written word is heard only if both were.
            val parts = AnswerNormalizer.tokens(word).map { spoken(it) }
            val keys = parts.map { part -> if ((remaining[part] ?: 0) > 0) part else oneFor(part, remaining) ?: part }
            val need = keys.groupingBy { it }.eachCount()
            val ok = need.all { (key, n) -> (remaining[key] ?: 0) >= n }
            if (ok) keys.forEach { remaining[it] = remaining.getValue(it) - 1 }
            SpokenWord(word, ok)
        }
    }

    /** A digit token as its Italian word; "1" is kept apart, since it may stand for un, una or uno. */
    private fun spoken(token: String): String = when (token) {
        "1" -> DIGIT_ONE
        else -> ItalianNumbers.spell(token) ?: token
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
