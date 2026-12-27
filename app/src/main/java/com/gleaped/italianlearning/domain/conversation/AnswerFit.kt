package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer

/**
 * What somebody answers to the learner's words, among a few answers written for a question: each has the beginnings of
 * the words it goes with. "=word" counts whole; a list with "=no" goes with a refusal, one with "=sì" with a yes.
 */
internal object AnswerFit {
    private val NO_PROBLEM = Regex("(?<!\\p{L})(non (c'è|è un|ci sono) problem\\p{L}*|nessun problema|non vedo l'ora|perché no)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val YES = AnswerNormalizer.tokens("sì certo certamente volentieri").toSet()
    /** "ha" is no beginning of "hanno", so words this short count whole anyway. */
    private const val SHORT = 2
    private val YES_CLUES = setOf("=sì", "certo")

    /** "sì certo > Bene!" for each field. */
    fun parse(fields: List<String>): List<Pair<List<String>, String>> = fields.map { it.substringBefore(" > ").split(' ') to it.substringAfter(" > ") }

    /** The answer that goes with [said], or null when none does. */
    fun find(answers: List<Pair<List<String>, String>>, said: String): String? {
        // "Non c'è problema" is a yes, whatever it sounds like.
        val plain = NO_PROBLEM.replace(said, " ")
        val tokens = AnswerNormalizer.tokens(plain)
        val refuses = tokens.firstOrNull() == "no" || "non" in tokens
        // "Non è un problema" to "È un problema?": there is an answer to just that.
        if (plain != said) answers.firstOrNull { (clues, _) -> "problem" in clues }?.let { return it.second }
        val yes = answers.firstOrNull { (clues, _) -> clues.any { it in YES_CLUES } }
        val refusal = answers.firstOrNull { (clues, _) -> "=no" in clues }
        // A yes wins over the words that follow it, a refusal too: "sì, non vedo l'ora" and "no, non vengo".
        if (tokens.firstOrNull() in YES && yes != null) return yes.second
        if (refuses && refusal != null) return refusal.second
        return answers.firstOrNull { (clues, _) -> matches(clues, tokens) }?.second ?: yes?.second?.takeIf { plain != said }
    }

    private fun matches(clues: List<String>, tokens: List<String>) = clues.any { clue ->
        val plain = AnswerNormalizer.tokens(clue.removePrefix("=")).joinToString("")
        tokens.any { if (clue.startsWith("=") || plain.length <= SHORT) it == plain else it.startsWith(plain) }
    }
}
