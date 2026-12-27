package com.gleaped.italianlearning.domain.progress

/** What the learner said in their own words on one day, in all the talks together. */
data class TalkDay(val epochDay: Long, val turns: Int, val words: Int, val longest: Int)

/**
 * How much the learner says in their own words, and how long their answers get. Sentences read or repeated do not
 * count, only turns in a talk. Kept as talk.txt, one line a day: day, turns, words, longest answer.
 */
object TalkLog {
    private const val WEEK = 7L

    /** Averages compare a month with the one before, and only when both have enough in them to mean something. */
    private const val MONTH = 30L
    private const val ENOUGH_TURNS = 30

    data class Summary(
        val words: Int,
        val week: Int,
        val longest: Int,
        /** Words in an answer, on average, over the last month. */
        val perTurn: Double?,
        /** The same for the month before that. */
        val perTurnBefore: Double?,
    ) {
        val isEmpty: Boolean get() = words == 0
    }

    fun count(text: String): Int = text.split(Regex("[\\s'’]+")).count { w -> w.any { it.isLetterOrDigit() } }

    fun add(days: List<TalkDay>, text: String, today: Long): List<TalkDay> {
        val n = count(text)
        if (n == 0) return days
        val now = days.firstOrNull { it.epochDay == today } ?: TalkDay(today, 0, 0, 0)
        return days.filter { it.epochDay != today } + now.copy(turns = now.turns + 1, words = now.words + n, longest = maxOf(now.longest, n))
    }

    fun summary(days: List<TalkDay>, today: Long): Summary {
        fun average(from: Long, until: Long): Double? {
            val some = days.filter { it.epochDay in from..until }
            val turns = some.sumOf { it.turns }
            return if (turns < ENOUGH_TURNS) null else some.sumOf { it.words }.toDouble() / turns
        }
        return Summary(
            words = days.sumOf { it.words },
            week = days.filter { it.epochDay > today - WEEK && it.epochDay <= today }.sumOf { it.words },
            longest = days.maxOfOrNull { it.longest } ?: 0,
            perTurn = average(today - MONTH + 1, today),
            perTurnBefore = average(today - 2 * MONTH + 1, today - MONTH),
        )
    }

    fun serialize(days: List<TalkDay>): String = days.sortedBy { it.epochDay }.joinToString("\n") { "${it.epochDay} ${it.turns} ${it.words} ${it.longest}" }

    fun parse(raw: String?): List<TalkDay> = raw.orEmpty().lineSequence().mapNotNull { line ->
        val n = line.trim().split(' ').map { it.toLongOrNull() ?: return@mapNotNull null }
        if (n.size != 4 || n.any { it < 0 }) null else TalkDay(n[0], n[1].toInt(), n[2].toInt(), n[3].toInt())
    }.distinctBy { it.epochDay }.toList()
}
