package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.domain.grading.AnswerNormalizer

/**
 * The listening strategy cycle (teaching it roughly doubles listening gains in classroom studies):
 * read the questions and predict, listen, answer, then listen again with the transcript, seeing
 * where each answer was. Applies to a run of questions on one recording. Pure Kotlin.
 */
object ListeningStrategy {
    /** The indexes of the questions on the recording at [index], when there are at least two of them. */
    fun group(exercises: List<Exercise>, index: Int): IntRange? {
        val here = exercises.getOrNull(index) as? ListenChoose ?: return null
        fun same(i: Int) = (exercises.getOrNull(i) as? ListenChoose)?.audioText == here.audioText
        var first = index
        while (same(first - 1)) first--
        var last = index
        while (same(last + 1)) last++
        return if (last > first) first..last else null
    }

    fun sentences(text: String): List<String> =
        text.trim().split(Regex("(?<=[.!?…])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }

    private val SKIP = setOf(
        "il", "lo", "la", "le", "gli", "un", "una", "uno", "di", "a", "da", "in", "con", "su", "per", "e", "o",
        "che", "non", "è", "si", "mi", "ti", "ci", "vi", "del", "della", "al", "alla", "nel", "nella",
    )

    private fun words(text: String): Set<String> =
        AnswerNormalizer.tokens(text).filter { it.length >= 3 && it !in SKIP }.toSet()

    /** The sentence of [text] that shares most words with [answer]: where the answer was heard. */
    fun answerSentence(text: String, answer: String): Int? {
        val wanted = words(answer)
        if (wanted.isEmpty()) return null
        return sentences(text)
            .mapIndexed { i, s -> i to words(s).count { w -> wanted.any { it == w || (it.length >= 5 && w.startsWith(it.take(5))) } } }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
    }
}
