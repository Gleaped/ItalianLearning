package com.gleaped.italianlearning.domain.progress

import java.time.LocalDate

/** What was done on one day. */
data class DayCount(val epochDay: Long, val lessons: Int, val cards: Int)

/** A short look back at last week, shown once. */
data class WeekSummary(
    /** Monday of the week now running; used to show the recap once per week. */
    val weekStartEpochDay: Long,
    val daysPracticed: Int,
    val lessons: Int,
    val cards: Int,
    /** A skill worth a little extra attention this week; null when nothing stands out. */
    val focus: Skill?,
    /** A skill that went well, with its percentage; only said when there is no [focus]. */
    val strong: Pair<Skill, Int>? = null,
) {
    val text: String
        get() {
            val days = if (daysPracticed == 1) "1 day" else "$daysPracticed days"
            val parts = buildList {
                if (lessons > 0) add(if (lessons == 1) "1 lesson" else "$lessons lessons")
                if (cards > 0) add(if (cards == 1) "1 answer" else "$cards answers")
            }
            val done = if (parts.isEmpty()) "" else " (" + parts.joinToString(" and ") + ")"
            val tail = when {
                focus != null -> " If you'd like a focus this week: ${focus.english.lowercase()}."
                strong != null -> " ${strong.first.english} went well: ${strong.second}% right."
                else -> " Keep the same gentle pace."
            }
            return "Last week you practised on $days$done.$tail"
        }
}

object WeeklyRecap {
    /** Under this many answers a percentage is mostly chance. */
    private const val ENOUGH_ANSWERS = 15

    /** Material gets harder as one goes on, so only a clearly low figure is worth a word. */
    private const val LOW_PERCENT = 70

    /** The Monday of the week that contains [epochDay]. */
    fun mondayOf(epochDay: Long): Long {
        val dow = LocalDate.ofEpochDay(epochDay).dayOfWeek.value // Monday = 1
        return epochDay - (dow - 1)
    }

    /** Last week's summary, or null when nothing was practised then (no recap is better than a bare zero). */
    fun summarize(days: List<DayCount>, scores: List<SkillScore>, todayEpochDay: Long): WeekSummary? {
        val thisMonday = mondayOf(todayEpochDay)
        val lastMonday = thisMonday - 7
        val week = days.filter { it.epochDay in lastMonday until thisMonday && (it.lessons > 0 || it.cards > 0) }
        if (week.isEmpty()) return null
        val known = scores.filter { it.recent.answers >= ENOUGH_ANSWERS }.mapNotNull { s -> s.recent.percent?.let { s.skill to it } }
        val focus = known.filter { it.second < LOW_PERCENT }.minByOrNull { it.second }?.first
        val strong = known.maxByOrNull { it.second }?.takeIf { it.second >= SkillStats.WEAK_BELOW_PERCENT }
        return WeekSummary(thisMonday, week.size, week.sumOf { it.lessons }, week.sumOf { it.cards }, focus, strong)
    }
}
