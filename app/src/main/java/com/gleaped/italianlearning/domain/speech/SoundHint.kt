package com.gleaped.italianlearning.domain.speech

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer

/**
 * What the mouth should do differently when a word was heard as its near twin ("nonno" for "nono").
 * Only sounds that English speakers often miss, and only one tip at a time. Pure Kotlin.
 */
object SoundHint {
    /** One tip about [target] as it was [heard], or null when the difference is not one of sound. */
    fun of(heard: String, target: String): String? {
        val left = SpokenWords.leftOver(heard, target)
        // Accents cost no marks, but "parlo" for "parlò" is another word: worth a tip.
        if (left.isEmpty()) return lastSyllable(heard, target)
        return SpokenWords.mark(heard, target).filterNot { it.heard }
            .flatMap { AnswerNormalizer.tokens(it.text) }
            .firstNotNullOfOrNull { word -> left.firstNotNullOfOrNull { between(word, it) } }
    }

    /** The tip for [word] when it came out as [heard]. */
    fun between(word: String, heard: String): String? {
        if (word.length < MIN_LETTERS || heard == word) return null
        val tip = "The voice lands on the last vowel: $word.".takeIf { word.last() in ACCENTED && AnswerNormalizer.stripAccents(word) == heard }
            ?: doubles(word, heard)
            ?: "Rest the tongue tip behind the lower teeth and press the middle of the tongue to the palate: gli.".takeIf { "gli" in word && heard in setOf(word.replace("gli", "li"), word.replace("gli", "l")) }
            ?: "Press the middle of the tongue to the palate and let the air out through the nose: gn.".takeIf { "gn" in word && heard in setOf(word.replace("gn", "n"), word.replace("gn", "ni")) }
            ?: hardAndSoft(word, heard)
            ?: "Say the last vowel fully, with no English “uh”: $word.".takeIf { word.length == heard.length && word.dropLast(1) == heard.dropLast(1) && word.last() in VOWELS && heard.last() in VOWELS }
            ?: return null
        return "We heard “$heard” for “$word”. $tip"
    }

    /** The tip for the first word of [target] with an accent on its last vowel that was [heard] without. */
    private fun lastSyllable(heard: String, target: String): String? {
        val said = words(heard)
        return words(target).firstOrNull { it.length >= MIN_LETTERS && it.last() in ACCENTED && it !in said && AnswerNormalizer.stripAccents(it) in said }
            ?.let { between(it, AnswerNormalizer.stripAccents(it)) }
    }

    private fun words(text: String) = AnswerNormalizer.withoutPunctuation(text).lowercase().split(' ', '\'', '’').filter { it.isNotEmpty() }

    private fun doubles(word: String, heard: String): String? {
        if (single(word) != single(heard)) return null
        val double = DOUBLE.findAll(word).map { it.groupValues[1] }.firstOrNull { it + it !in heard }
        if (double != null) return when (double) {
            in STOPS -> "Close for the $double$double, wait a beat in silence, then let go."
            "r" -> "Keep the tongue tip fluttering for two or three taps: rr."
            else -> "Stay on the $double a moment longer, and keep the vowel before it short."
        }
        val extra = DOUBLE.findAll(heard).map { it.groupValues[1] }.firstOrNull { it + it !in word } ?: return null
        return "Only one $extra here: make the vowel before it longer and touch the $extra lightly."
    }

    private fun hardAndSoft(word: String, heard: String): String? {
        val same = { letter: String -> word.replace(letter + "h", letter) == heard.replace(letter + "h", letter) }
        return when {
            same("c") -> if ("ch" in word) "“ch” is always k." else "“c” before e or i is the ch of “church”."
            same("g") -> if ("gh" in word) "“gh” is always the g of “get”." else "“g” before e or i is the j of “jam”."
            else -> null
        }
    }

    private fun single(word: String) = DOUBLE.replace(word) { it.groupValues[1] }

    private const val MIN_LETTERS = 3
    private const val VOWELS = "aeiou"
    private const val ACCENTED = "àèéìòù"
    private val STOPS = setOf("t", "p", "c", "b", "d", "g", "z")
    private val DOUBLE = Regex("([^aeiou])\\1")
}

/** Which of two near twins was said ("pala", "palla"; "papa", "papà"). */
object PairSaid {
    enum class Said { TARGET, CLOSER_TO_OTHER, OTHER, UNCLEAR }

    /**
     * The recogniser's best guess that holds either word decides; when only a lower guess holds the
     * target it was close. Where the two differ in the accent alone the spelling is weak evidence,
     * so that is never worse than close.
     */
    fun judge(alternatives: List<String>, target: String, other: String): Said {
        val guesses = alternatives.map(::words)
        val t = words(target).joinToString(" ")
        val o = words(other).joinToString(" ")
        val first = guesses.firstOrNull { t in it || o in it } ?: return Said.UNCLEAR
        return when {
            t in first -> Said.TARGET
            AnswerNormalizer.stripAccents(t) == AnswerNormalizer.stripAccents(o) || guesses.any { t in it } -> Said.CLOSER_TO_OTHER
            else -> Said.OTHER
        }
    }

    /** A recogniser writes "7" for "sette" and "9º" for "nono". */
    private fun words(text: String) = AnswerNormalizer.withoutPunctuation(SpokenWords.readOut(text)).split(' ')
        .filter { it.isNotEmpty() }.map { ItalianNumbers.spell(it) ?: it }
}
