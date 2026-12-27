package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.profile.StartLevel

/** One thing the learner can do in Italian, from a unit's objective. */
data class CanDoItem(val unitId: String, val level: String, val text: String, val done: Boolean)

/**
 * "Cosa so fare": the course's unit objectives turned into can-do statements, ticked as units are
 * finished. Feeling competent is one of the needs behind lasting, self-driven motivation, and
 * can-do statements are how the CEFR itself describes progress. Pure Kotlin.
 */
object CanDo {
    /** Library tracks count texts, not abilities, so they are left out. */
    private val SKIP_LEVELS = setOf("ASC", "LET", "SCR")

    private val PREFIX = Regex(
        "^(By the end( of (this|the) (unit|review))?,? |Alla fine (dell'unità|del percorso|del modulo),? )",
        RegexOption.IGNORE_CASE,
    )

    /** "By the end you can greet people." -> "You can greet people." */
    fun statement(objective: String): String? {
        val first = objective.trim().split(Regex("(?<=[.!?])\\s+")).firstOrNull()?.trim().orEmpty()
        if (first.isEmpty()) return null
        val rest = PREFIX.replace(first, "").trim()
        if (rest.isEmpty()) return null
        val text = rest.replaceFirstChar { it.uppercase() }
        return if (text.last() in ".!?") text else "$text."
    }

    /** The next thing to learn from [startLevel] up; what a learner skipped comes only after that. */
    fun next(items: List<CanDoItem>, startLevel: StartLevel): CanDoItem? {
        val open = items.filter { !it.done }
        return open.firstOrNull { item -> StartLevel.LEVEL_ORDER.indexOf(item.level).let { it < 0 || it >= startLevel.index } } ?: open.firstOrNull()
    }

    /** Every unit with an objective, in course order; done when all its lessons are finished. Lessons added later ([Lesson.added]) take nothing back. */
    fun items(course: Course, units: Map<String, CourseUnit>, completedLessonIds: Set<String>): List<CanDoItem> {
        val levelOrder = course.levels.map { it.id }
        return course.units
            .filter { it.available && it.level !in SKIP_LEVELS }
            .sortedWith(compareBy({ levelOrder.indexOf(it.level).let { i -> if (i < 0) levelOrder.size else i } }, { it.order }))
            .mapNotNull { ref ->
                val unit = units[ref.id] ?: return@mapNotNull null
                val text = statement(unit.objective) ?: return@mapNotNull null
                // A unit written later as a whole has only added lessons: one of them done is the least that counts.
                val done = unit.lessons.any { it.id in completedLessonIds } && unit.lessons.all { it.id in completedLessonIds || it.added }
                CanDoItem(unit.id, ref.level, text, done)
            }
    }
}
