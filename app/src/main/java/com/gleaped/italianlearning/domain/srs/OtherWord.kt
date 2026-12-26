package com.gleaped.italianlearning.domain.srs

import com.gleaped.italianlearning.domain.dictionary.LemmaRow

/**
 * What to say about a wrong answer in Ripasso that is a real word all the same. "✗ You wrote: la carta" says
 * only that it was wrong; that "carta" is paper is what keeps the two apart the next time. Pure Kotlin.
 */
object OtherWord {
    private val NOTES = Regex("\\([^)]*\\)")

    /** The word to look up in an answer: "la carta" is "carta". Null for a whole phrase. */
    fun asked(answer: String): String? =
        WordInSentence.headword(answer.trim().trimEnd('.', '!', '?').lowercase())?.takeIf { it.length > 1 && ' ' !in it }

    /** The line to show, or null when [entry] (what the dictionary has for the answer) has nothing to add. */
    fun note(entry: LemmaRow, front: String, back: String): String? {
        val meaning = entry.firstGloss.takeIf { it.isNotBlank() && !entry.glossesAreItalian } ?: return null
        val right = WordInSentence.headword(front) ?: return null
        // A form of the right word is no other word.
        if (WordInSentence.names(right).any { it.equals(entry.lemma, ignoreCase = true) }) return null
        val wanted = senses(back)
        return if (entry.glosses.any { gloss -> senses(gloss).any { it in wanted } }) {
            "“${entry.lemma}” can mean that too. This card is after “$right”."
        } else {
            "“${entry.lemma}” is ${NOTES.replace(meaning, "").trim()}. The word here is “$right”."
        }
    }

    private fun senses(text: String): Set<String> =
        NOTES.replace(text.lowercase(), "").split(',', ';', '/').map { it.trim().removePrefix("to ").removePrefix("the ").removePrefix("a ").trim() }.filter { it.isNotEmpty() }.toSet()
}
