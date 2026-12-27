package com.gleaped.italianlearning.domain.srs

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A common word as a learner should meet it: a short meaning and one everyday sentence, written by
 * hand. [front] is set when the card shows something other than the dictionary's headword, such as
 * "tipo (m.)" or "di fronte".
 */
@Serializable
data class CoreWord(
    val lemma: String,
    val pos: String,
    val meaning: String,
    val example: String,
    val front: String = "",
) {
    /**
     * True when the meaning is that of the headword itself, so the dictionary can lead with it too.
     * "fine (f.)" on the card of the adjective "fine" is another word.
     */
    val isHeadword: Boolean
        get() = (front.isBlank() || (front.substringBefore(" (") == lemma && (pos == "noun" || '(' !in front))) &&
            // The dictionary's verb "popolare" is not the adjective of the card.
            (pos != "verb" || meaning.startsWith("to "))
}

/** The hand-written entries (assets/practice/core_words.json) of the most common words. Pure Kotlin. */
class CoreWords(val words: List<CoreWord>) {
    private val byKey = words.associateBy { key(it.lemma, it.pos) }

    val size: Int get() = byKey.size

    fun find(lemma: String, pos: String): CoreWord? = byKey[key(lemma, pos)]

    /** The words whose hand-written meaning contains the word [english]. */
    fun meaning(english: String): List<CoreWord> {
        val whole = Regex("(?<![a-z])" + Regex.escape(english) + "(?![a-z])", RegexOption.IGNORE_CASE)
        return byKey.values.filter { it.isHeadword && english in it.meaning.lowercase() && whole.containsMatchIn(it.meaning) }
    }

    private fun key(lemma: String, pos: String) = "$lemma|$pos"

    companion object {
        const val ASSET = "practice/core_words.json"

        /**
         * Up to this frequency rank every word worth a card has an entry. One without an entry was
         * left out on purpose: a swear word, a name, or a slip of the word list.
         */
        const val COMPLETE_TO_RANK = CoreDeck.END_RANK

        val NONE = CoreWords(emptyList())

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): CoreWords = CoreWords(json.decodeFromString<List<CoreWord>>(text))
    }
}
