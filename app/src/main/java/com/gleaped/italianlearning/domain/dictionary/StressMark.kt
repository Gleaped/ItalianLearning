package com.gleaped.italianlearning.domain.dictionary

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer

/**
 * Which vowel of a word is stressed, for the words where the learner cannot guess it: "numero",
 * "medico", "telefono". Pure Kotlin.
 */
object StressMark {
    /**
     * The position in [word] of its stressed vowel, from its [ipa]; null when the stress falls on
     * the second-last syllable (the usual place), is written already, or spelling and sound do not line up.
     */
    fun of(word: String, ipa: String?): Int? {
        val sound = ipa?.substringBefore(',')?.substringBefore(" or ") ?: return null
        if (' ' in word || sound.count { it == STRESS } != 1) return null
        val letters = AnswerNormalizer.stripAccents(word.lowercase())
        if (letters != word.lowercase() || letters.length != word.length) return null
        val before = sound.substringBefore(STRESS).count { it in SOUNDS }
        val heard = sound.filter { it in SOUNDS }.map { if (it == 'ɛ') 'e' else if (it == 'ɔ') 'o' else it }
        if (heard.size - before < THIRD_LAST) return null
        val written = letters.indices.filter { letters[it] in "aeiou" }
        val left = align(letters, written, heard) ?: return null
        val right = align(letters, written.reversed(), heard.reversed())?.reversed() ?: return null
        return left[before].takeIf { it == right[before] }
    }

    /** The place of each heard vowel among the written ones; only an i or u may be silent or glide. */
    private fun align(letters: String, written: List<Int>, heard: List<Char>): List<Int>? {
        val places = ArrayList<Int>()
        for (at in written) {
            if (places.size < heard.size && letters[at] == heard[places.size]) places += at
            else if (letters[at] !in "iu") return null
        }
        return places.takeIf { it.size == heard.size }
    }

    private const val STRESS = 'ˈ'
    private const val SOUNDS = "aeiouɛɔ"
    private const val THIRD_LAST = 3
}
