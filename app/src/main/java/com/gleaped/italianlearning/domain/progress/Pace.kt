package com.gleaped.italianlearning.domain.progress

import java.time.LocalDate

/** When the lessons of [level] end at the present pace, as an epoch day, and with one lesson a week more. */
data class Arrival(val level: String, val lessonsLeft: Int, val day: Long, val sooner: Long)

/** [perWeek]: course lessons finished in a week, on average, lately. */
data class PaceReport(val perWeek: Double, val arrivals: List<Arrival>) {
    fun of(level: String): Arrival? = arrivals.firstOrNull { it.level == level }
}

/**
 * "A questo ritmo": the month in which each level's lessons end if the learner goes on as in the last four weeks.
 * It says when the lessons end, not how good the Italian will be. Pure Kotlin.
 */
object Pace {
    private const val WINDOW = 28

    /** Fewer days or lessons than this say nothing about a pace. */
    private const val MIN_DAYS = 10
    private const val MIN_LESSONS = 4

    /** Further off than this a date only discourages, and is mostly wrong. */
    private const val MAX_DAYS = 4 * 365

    /**
     * [left] holds the lessons still to do in each level, in study order; [done] the days on which course lessons were
     * finished, one entry for each. Null while there is too little to go by.
     */
    fun report(left: List<Pair<String, Int>>, done: List<Long>, today: Long): PaceReport? {
        val first = done.minOrNull() ?: return null
        // Whoever began two weeks ago is measured over two weeks.
        val days = (today - first + 1).coerceAtMost(WINDOW.toLong())
        val lessons = done.count { it in (today - days + 1)..today }
        if (days < MIN_DAYS || lessons < MIN_LESSONS) return null
        val perDay = lessons.toDouble() / days
        var sum = 0
        val arrivals = left.filter { it.second > 0 }.mapNotNull { (level, n) ->
            sum += n
            val at = Math.ceil(sum / perDay).toLong()
            if (at > MAX_DAYS) null else Arrival(level, sum, today + at, today + Math.ceil(sum / (perDay + 1.0 / 7)).toLong())
        }
        return PaceReport(perDay * 7, arrivals)
    }

    private val MONTHS = listOf("gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre")

    /** "maggio 2027". */
    fun month(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).let { "${MONTHS[it.monthValue - 1]} ${it.year}" }
}
