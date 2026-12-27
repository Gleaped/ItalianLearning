package com.gleaped.italianlearning.domain.practice

/** A word met today. [missed]: the last answer to it was wrong. */
data class DayWord(val front: String, val back: String, val example: String?, val missed: Boolean)

/**
 * "Le parole di oggi": a minute in the evening with the words met for the first time today and those that slipped.
 * Calling a new word to mind once more, some hours later and before the night, does more for it than a second
 * look right away. The cards keep their dates: this comes on top. Pure Kotlin.
 */
object EveningWords {
    const val MIN = 3
    const val MAX = 8

    /** From this hour on. */
    const val FROM_HOUR = 17

    /** The words of the round: those missed first, then the new ones. */
    fun pick(words: List<DayWord>): List<DayWord> =
        words.distinctBy { it.front.lowercase() }.sortedByDescending { it.missed }.take(MAX).takeIf { it.size >= MIN }.orEmpty()

    fun time(hour: Int): Boolean = hour >= FROM_HOUR

    /** What a reminder asks: the English of three words, to answer in the head. */
    fun question(words: List<DayWord>): String = "Do you still know these in Italian? " + words.take(MIN).joinToString(" · ") { hint(it.back) }

    /** The English of a card without its notes: "to choose (sth)" is "to choose". */
    fun hint(back: String): String = back.substringBefore('(').substringBefore(';').trim().ifEmpty { back.trim() }
}
