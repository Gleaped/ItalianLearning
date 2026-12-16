package com.gleaped.italianlearning.domain.coverage

import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit

/** A library lesson picked for today, with the share of its words the learner already knows. */
data class TextSuggestion(val unitId: String, val lessonId: String, val title: String, val percent: Int)

/**
 * Picks the next library text for a learner: one whose words are about 97 percent known, the
 * middle of the 95 to 98 percent range where reading and listening work without help yet still
 * teach something. Falls back to the easiest text when none is that close.
 */
object TextSuggestions {
    private const val TARGET = 0.97
    private const val MIN_WORDS = 40

    fun suggest(
        course: Course,
        units: Map<String, CourseUnit>,
        libraryLevel: String,
        completedLessonIds: Set<String>,
        known: Set<String>,
    ): TextSuggestion? = suggest(course, units, libraryLevel, completedLessonIds, KnownWords(known))

    fun suggest(
        course: Course,
        units: Map<String, CourseUnit>,
        libraryLevel: String,
        completedLessonIds: Set<String>,
        known: KnownWords,
    ): TextSuggestion? {
        var best: TextSuggestion? = null
        var bestScore = Double.MAX_VALUE
        course.units.filter { it.level == libraryLevel && it.available }.sortedBy { it.order }.forEach { ref ->
            val unit = units[ref.id] ?: return@forEach
            unit.lessons.filter { it.id !in completedLessonIds }.forEach { lesson ->
                val coverage = TextCoverage.coverage(TextCoverage.passageOf(lesson), known)
                if (coverage.total < MIN_WORDS) return@forEach
                // Too hard counts double against, so a slightly easy text beats a slightly hard one.
                val gap = coverage.share - TARGET
                val score = if (gap < 0) -gap * 2 else gap
                if (score < bestScore) {
                    bestScore = score
                    best = TextSuggestion(unit.id, lesson.id, lesson.title, coverage.percent)
                }
            }
        }
        return best
    }
}
