package com.gleaped.italianlearning.domain.speech

/**
 * One thing to listen for when a learner compares their own recording with the model: the sound in this
 * very sentence that English speakers miss most often. Pure Kotlin.
 */
object ListenFor {
    private val WORD = Regex("[\\p{L}']+")
    private val DOUBLE = Regex("([bcdfglmnprstvz])\\1|cq")

    private const val STOPS = "bcdgptz"

    fun of(text: String): String {
        val words = WORD.findAll(text).map { it.value }.toList()
        // Capital letters inside a sentence are mostly names; a learner's ear is better trained on words.
        val plain = words.filterIndexed { i, w -> i == 0 || w.first().isLowerCase() }.map { it.substringAfterLast('\'') }.filter { it.length > 3 }
        plain.firstNotNullOfOrNull { w -> DOUBLE.find(w.lowercase())?.let { it.value to w } }?.let { (sound, w) ->
            if (sound == "rr") return "Listen for the rr in “${w.lowercase()}”: the tongue flutters, two or three quick taps."
            return "Listen for the long $sound in “${w.lowercase()}”: is yours held as long?"
        }
        plain.firstOrNull { it.length > 2 && it.last() in "àèéìòù" }?.let { return "Listen to the end of “${it.lowercase()}”: the last vowel is the strong one." }
        plain.firstOrNull { "gli" in it.lowercase() }?.let { return "Listen for the gl in “${it.lowercase()}”: one soft sound, with no hard g." }
        plain.firstOrNull { "gn" in it.lowercase() }?.let { return "Listen for the gn in “${it.lowercase()}”: one soft sound, with no hard g." }
        if (text.trimEnd().endsWith("?")) return "Listen to the melody of the question: does your voice move the same way?"
        return "Listen to the last vowel of each word: is yours as clear?"
    }

    /** What to look at in the two rows of bars: only a stopped sound (tt, pp, cc) leaves a gap; a held one (ll, nn, ss) goes on. */
    fun look(text: String): String {
        val doubles = DOUBLE.findAll(text.lowercase()).map { it.value }.toList()
        val double = doubles.firstOrNull { it.first() in STOPS } ?: doubles.firstOrNull() ?: return "Tall bars are strong syllables. Do yours fall in the same places?"
        return if (double.first() in STOPS) {
            "Tall bars are strong syllables. The $double is the short gap: is yours as long?"
        } else {
            "Tall bars are strong syllables. The $double leaves no gap, the sound carries on: listen for its length."
        }
    }
}
