package com.gleaped.italianlearning.domain.progress

/** One C-test text taken: the day, its level and how many gaps were right. */
data class CTestScore(val epochDay: Long, val level: String, val right: Int, val total: Int) {
    val percent: Int get() = if (total == 0) 0 else right * 100 / total
}

/** The latest score at one level, with the one before it for comparison. */
data class CTestLevel(val level: String, val latest: CTestScore, val previous: CTestScore?) {
    val change: Int? get() = previous?.let { latest.percent - it.percent }
}

/**
 * A C-test (texts with the second half of every other word removed) is a quick, well-studied
 * gauge of general proficiency. Taken every few weeks, it shows growth between mock papers that
 * lesson scores can't, because it tests what has stayed, not what was just practised.
 * Scores are kept in ctest.txt, one line per text taken: "epochDay,level,right,total".
 */
object CTestHistory {
    const val UNIT_ID = "celi-14"

    /** Days between takes: often enough to see a trend, rare enough that the texts are not remembered. */
    const val RETAKE_DAYS = 28

    /** Two sets of texts, to take in turn: a text remembered from last time says little. */
    private val LEVELS = mapOf(
        "$UNIT_ID-l1" to "B1", "$UNIT_ID-l2" to "B2", "$UNIT_ID-l3" to "C1",
        "$UNIT_ID-l4" to "B1", "$UNIT_ID-l5" to "B2", "$UNIT_ID-l6" to "C1",
    )
    private val ORDER = listOf("B1", "B2", "C1")

    /** The level of the C-test text with exercise id [exerciseId], or null when it is not one. */
    fun levelOf(exerciseId: String?): String? =
        exerciseId?.let { id -> LEVELS.entries.firstOrNull { id.startsWith(it.key + "-") }?.value }

    fun parse(text: String?): List<CTestScore> = text.orEmpty().lines().mapNotNull { line ->
        val p = line.trim().split(',')
        if (p.size != 4) return@mapNotNull null
        val day = p[0].toLongOrNull() ?: return@mapNotNull null
        val right = p[2].toIntOrNull() ?: return@mapNotNull null
        val total = p[3].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        if (p[1] !in ORDER || right !in 0..total) return@mapNotNull null
        CTestScore(day, p[1], right, total)
    }

    fun serialize(scores: List<CTestScore>): String =
        scores.joinToString("\n") { "${it.epochDay},${it.level},${it.right},${it.total}" }

    /** Adds [score]; a second take of the same level on the same day replaces the first. */
    fun add(scores: List<CTestScore>, score: CTestScore): List<CTestScore> =
        scores.filterNot { it.epochDay == score.epochDay && it.level == score.level } + score

    /** Latest and previous score for each level taken, in level order. */
    fun levels(scores: List<CTestScore>): List<CTestLevel> = ORDER.mapNotNull { level ->
        val taken = scores.filter { it.level == level }.sortedBy { it.epochDay }
        taken.lastOrNull()?.let { CTestLevel(level, it, taken.getOrNull(taken.size - 2)) }
    }

    /** Days until the next take is worth doing: 0 when due, null before the first take. */
    fun daysUntilRetake(scores: List<CTestScore>, today: Long): Long? {
        val last = scores.maxOfOrNull { it.epochDay } ?: return null
        return (last + RETAKE_DAYS - today).coerceAtLeast(0)
    }
}
