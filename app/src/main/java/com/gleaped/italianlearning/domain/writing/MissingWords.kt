package com.gleaped.italianlearning.domain.writing

import com.gleaped.italianlearning.domain.dictionary.EnglishSearch
import com.gleaped.italianlearning.domain.dictionary.LemmaRow

/** An English word in an Italian text, and the Italian that was wanting: [italian] best first. */
data class MissingWord(val english: String, val italian: List<LemmaRow>)

/**
 * The words the learner reached for and did not have. Whoever writes on in Italian and puts the one missing
 * word in English has found the word most worth learning next. Square brackets make it sure: "[to lend]".
 * Pure Kotlin.
 */
object MissingWords {
    const val MAX = 4

    /** Italian words offered for each. */
    private const val CHOICES = 3

    /** After the first, only words common enough to be worth offering. */
    private const val COMMON = 8000
    private const val MIN_LENGTH = 3

    private val BRACKETS = Regex("\\[([^\\[\\]\\n]{2,30})]")
    private val WORD = Regex("(?<![\\p{L}'’])\\p{L}+(?![\\p{L}'’])")

    fun find(text: String, unknown: (String) -> Boolean, fromEnglish: (String) -> List<LemmaRow>): List<MissingWord> {
        val marked = BRACKETS.findAll(text).map { it.groupValues[1].trim() }
        val rest = BRACKETS.replace(text, " ")
        // A capital is most likely a name.
        val loose = WORD.findAll(rest).map { it.value }.filter { it.length >= MIN_LENGTH && it[0].isLowerCase() && unknown(it) }
        return (marked + loose).distinctBy { EnglishSearch.term(it) }.take(MAX * 2).mapNotNull { english ->
            fun italian(word: String) = fromEnglish(word).filter { EnglishSearch.means(word, it) }.distinctBy { it.lemma }
                .filterIndexed { i, row -> i == 0 || (row.freqRank ?: Int.MAX_VALUE) <= COMMON }.take(CHOICES)
            // "Keys" and "meetings" are found under the singular.
            val rows = italian(english).ifEmpty { if (english.endsWith("s")) italian(english.dropLast(1)) else emptyList() }
            if (rows.isEmpty()) null else MissingWord(EnglishSearch.term(english), rows)
        }.take(MAX).toList()
    }
}
