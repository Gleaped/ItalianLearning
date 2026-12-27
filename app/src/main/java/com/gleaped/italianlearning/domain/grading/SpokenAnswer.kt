package com.gleaped.italianlearning.domain.grading

import com.gleaped.italianlearning.domain.speech.ItalianNumbers
import com.gleaped.italianlearning.domain.speech.SpokenWords

/**
 * Turns what the speech recogniser heard into an answer for a typed exercise (translate,
 * transform, fix the mistake, fill the gap), so it can be answered aloud and checked by the
 * same rules as typing.
 */
object SpokenAnswer {
    /**
     * Of the recogniser's [alternatives], the text to check against [accepted]: an alternative
     * that is right as it stands; else an accepted answer said inside a longer utterance (a
     * gap's word inside the whole sentence, or "allora" before it), as the learner said it;
     * else the first alternative, so a wrong answer is shown as heard. Null when nothing was heard.
     */
    fun pick(alternatives: List<String>, accepted: List<String>, allowSlip: Boolean = false, freedom: Freedom = Freedom.NONE): String? {
        // Recognisers may write "ho 3 gatti"; the spelled-out reading is tried first, then the digits.
        val said = alternatives.map { it.trim() }.filter { it.isNotEmpty() }
        val heard = said.flatMap { ItalianNumbers.spellOut(it) + it }.distinct()
        if (said.isEmpty()) return null
        heard.firstOrNull { Grader.gradeTyped(it, accepted, allowSlip, freedom).verdict == Verdict.CORRECT }?.let { return it }
        for (alt in heard) {
            val words = AnswerNormalizer.tokens(alt)
            val inside = accepted
                .filter { it.isNotBlank() }
                .sortedByDescending { AnswerNormalizer.tokens(it).size }
                .firstOrNull { containsRun(words, AnswerNormalizer.tokens(it)) }
            if (inside != null) return inside
            // "Glielo detto" is how a recogniser may spell a perfect "gliel'ho detto".
            accepted.firstOrNull { it.isNotBlank() && SpokenWords.coversAll(alt, it) && SpokenWords.leftOver(alt, it).isEmpty() }?.let { return it }
        }
        heard.firstOrNull { Grader.gradeTyped(it, accepted, allowSlip, freedom).verdict == Verdict.ALMOST }?.let { return it }
        // A wrong answer is shown as the recogniser wrote it.
        return said.first()
    }

    private fun containsRun(words: List<String>, run: List<String>): Boolean {
        if (run.isEmpty() || run.size > words.size) return false
        return (0..words.size - run.size).any { start -> run.indices.all { words[start + it] == run[it] } }
    }
}
