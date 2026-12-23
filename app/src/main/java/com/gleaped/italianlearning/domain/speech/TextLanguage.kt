package com.gleaped.italianlearning.domain.speech

/**
 * Tells Italian from English by the look of the words, so that a screen reader says each in its own
 * language. A quick guess without the dictionary: nothing but the reading voice depends on it. Pure Kotlin.
 */
object TextLanguage {
    private val WORD = Regex("[\\p{L}']+")

    /** Common English words that are not Italian ones too. */
    private val ENGLISH = (
        "the an is are was were be been am of to and or not for with from at by on as it its this that these those there here " +
            "i you he she we they my your his her our their him them us who what when where why how which if so but than then " +
            "do does did have has had will would can could should must may might about into out up down over after before " +
            "some any every one like please two three all more most very just only also too yes new old good bad"
        ).split(' ').toSet()

    /** Spellings that English has and Italian, a few loan words aside, does not. */
    private val ENGLISH_SPELLING = Regex("[kwyjx]|th|sh|ee|oo|ou|ght|ck|[bdt]le$|ph|'s$|n't$")

    /** Short Italian words that do not end in a vowel, or that English has as well. */
    private val ITALIAN = (
        "il un lo la gli le i uno una di da in con su per tra fra del dal al nel sul col non ed ad è e o ma se che chi cui " +
            "mi ti ci vi si ne sono sei ho hai ha hanno bar film sport hotel autobus tram euro so no sport gratis"
        ).split(' ').toSet()

    fun isItalian(text: String): Boolean {
        val words = WORD.findAll(text.lowercase().replace('’', '\'')).map { it.value.trim('\'') }.filter { it.isNotEmpty() }.toList()
        if (words.isEmpty()) return false
        val english = words.count { isEnglish(it) }
        val italian = words.count { it in ITALIAN || (!isEnglish(it) && it.last() in "aeiouàèéìòù") }
        return italian > english * 2 && italian * 3 >= words.size * 2
    }

    private fun isEnglish(word: String) = word !in ITALIAN && (word in ENGLISH || ENGLISH_SPELLING.containsMatchIn(word))
}
