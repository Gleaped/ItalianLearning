package com.gleaped.italianlearning.domain.progress

/** One frequency band: the lemmas ranked [from] to [to], and how many of them were met. */
data class VocabBand(val from: Int, val to: Int, val met: Int) {
    val size: Int get() = to - from + 1
    val percent: Int get() = Math.round(met * 100.0 / size).toInt()
}

/** The learner's vocabulary by frequency band, and the size it adds up to. */
data class VocabProfile(val bands: List<VocabBand>, val secure: Int) {
    /** Lemmas met among the commonest [VocabSize.BANDS] thousand: the usual frequency-band estimate. */
    val estimate: Int get() = bands.sumOf { it.met }
    val isEmpty: Boolean get() = estimate == 0
}

/**
 * A vocabulary-size estimate in the way size tests make one: how much of each thousand of the
 * commonest words the learner has met. Ranks come from the dictionary's frequency list, one per
 * lemma, so different forms of a word count once. "Secure" counts deck words reviewed long enough
 * (interval of three weeks or more) to be safely known.
 */
object VocabSize {
    const val BAND = 1_000
    const val BANDS = 8
    const val SECURE_DAYS = 21

    /** Rough lemma counts for each CEFR level, from vocabulary-size studies (Milton 2010 and others). */
    val LEVEL_MARKS: List<Pair<String, Int>> = listOf("A2" to 1_500, "B1" to 2_750, "B2" to 3_250, "C1" to 3_750)

    fun profile(metRanks: Collection<Int>, secureRanks: Collection<Int> = emptyList()): VocabProfile {
        val met = metRanks.filter { it in 1..BAND * BANDS }.toSet()
        val bands = (0 until BANDS).map { b ->
            val from = b * BAND + 1
            val to = (b + 1) * BAND
            VocabBand(from, to, met.count { it in from..to })
        }
        return VocabProfile(bands, secureRanks.filter { it > 0 }.toSet().size)
    }

    /** The highest level whose mark the estimate reaches, or null below A2. */
    fun levelFor(estimate: Int): String? = LEVEL_MARKS.lastOrNull { estimate >= it.second }?.first

    /** The next level's mark above [estimate], or null past the last. */
    fun nextMark(estimate: Int): Pair<String, Int>? = LEVEL_MARKS.firstOrNull { estimate < it.second }
}
