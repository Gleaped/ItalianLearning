package com.gleaped.italianlearning.domain.srs

/**
 * Cards that keep slipping. Repeating the same bare card does not fix a word that has lapsed
 * again and again; a different way in does (say it, put it in your own sentence, link it to
 * something). A card with this many lapses gets a nudge to try one.
 */
object Leeches {
    const val LAPSES = 4

    fun isLeech(lapses: Int): Boolean = lapses >= LAPSES

    private val TIPS = listOf(
        "Say it aloud three times, then make up a short sentence about your own life with it.",
        "Link it to a picture or a word you already know, even a silly one, and remember that.",
        "Write it once from memory, then check. Writing it fixes the spelling too.",
        "Find the word inside a sentence you know well, and learn the whole sentence instead.",
    )

    /** A tip that stays the same for one card but differs between cards. */
    fun tip(cardId: String): String = TIPS[(cardId.hashCode() and Int.MAX_VALUE) % TIPS.size]
}
