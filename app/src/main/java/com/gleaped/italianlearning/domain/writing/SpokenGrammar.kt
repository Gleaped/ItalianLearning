package com.gleaped.italianlearning.domain.writing

import com.gleaped.italianlearning.domain.tutor.Reading

/**
 * Grammar slips in what a learner said aloud, for the end of a conversation or a written-down answer:
 * at most a few and none twice. Pure Kotlin.
 */
object SpokenGrammar {
    /** More at once would drown the first. */
    const val MAX = 3

    /** [already] holds the words that were corrected before, which are left alone. */
    fun notes(answers: List<String>, already: List<String>, readings: (String) -> List<Reading>): List<WritingNote> {
        val corrected = already.map { it.lowercase() }
        return answers.asSequence()
            .filter { it.isNotBlank() }
            .flatMap { GrammarScan(it, readings, spoken = true).run() }
            .filter { note ->
                val quote = note.quote?.lowercase()?.replace('’', '\'') ?: return@filter false
                corrected.none { it in quote || quote in it }
            }
            .distinctBy { it.message }
            .take(MAX)
            .toList()
    }
}
