package com.gleaped.italianlearning.domain.writing

import com.gleaped.italianlearning.domain.tutor.Reading

/**
 * Grammar slips in what a learner said aloud, for the end of a conversation or a written-down answer:
 * at most a few and none twice. Pure Kotlin.
 */
object SpokenGrammar {
    /** More at once would drown the first. */
    const val MAX = 3

    /** Slips that change whole words. A recogniser mishears endings and articles, so those never cost anything. */
    private fun clear(note: WritingNote): Boolean = note.topicId == CONGIUNTIVO || note.topicId == "periodo-ipotetico" ||
        note.topicId == PASSATO && "in compound tenses" in note.message

    /** One slip in a spoken answer, and whether it is reason enough for "almost" instead of "right". */
    data class Slip(val note: WritingNote, val counts: Boolean)

    /**
     * The one slip worth naming in an answer the recogniser heard as [guesses], best first. It
     * [counts][Slip.counts] only when it is what the lesson teaches ([topics]), stands in every one of
     * the first guesses, and the learner did not put it right in the same answer.
     */
    fun slip(guesses: List<String>, topics: Set<String>, readings: (String) -> List<Reading>): Slip? {
        val top = guesses.filter { it.isNotBlank() }.take(GUESSES)
        val scans = top.map { guess -> GrammarScan(guess, readings, spoken = true).run().filter { it.quote != null } }
        val found = scans.firstOrNull().orEmpty().filterNot { repaired(top.first(), it, readings) }
        val steady = found.filter { note -> scans.all { other -> other.any { it.message == note.message } } }
        val taught = steady.firstOrNull { note -> clear(note) && topics.any { it == note.topicId || note.topicId == CONGIUNTIVO && it.startsWith("congiuntivo") } }
        return (taught ?: steady.firstOrNull())?.let { Slip(it, counts = taught != null) }
    }

    /** "Penso che è… penso che sia": the same beginning comes again, this time without the slip. */
    private fun repaired(text: String, note: WritingNote, readings: (String) -> List<Reading>): Boolean {
        val quote = note.quote.orEmpty()
        val rest = text.substringAfter(quote, "")
        val words = quote.lowercase().split(' ')
        val sign = if (note.topicId == PASSATO) words.last() else words.first()
        if (sign !in rest.lowercase().split(' ')) return false
        return GrammarScan(rest.trim(), readings, spoken = true).run().none { it.message == note.message }
    }

    private const val GUESSES = 3
    private const val CONGIUNTIVO = "congiuntivo-uso"
    private const val PASSATO = "passato-prossimo"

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
