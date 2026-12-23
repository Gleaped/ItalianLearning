package com.gleaped.italianlearning.domain.coverage

import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.profile.StartLevel

/** A library lesson picked for today, with the share of its words the learner already knows. */
data class TextSuggestion(val unitId: String, val lessonId: String, val title: String, val percent: Int) {
    /** Few enough new words to follow it, so it can be part of the day's plan and not only a suggestion. */
    val readable: Boolean get() = percent >= READABLE

    private companion object {
        const val READABLE = 90
    }
}

/**
 * Picks the next library text for a learner: one whose words are about 97 percent known, the
 * middle of the 95 to 98 percent range where reading and listening work without help yet still
 * teach something. Falls back to the easiest text when none is that close. With the learner's level
 * known, a text written for that level wins over a much simpler one with the same share of known words.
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
        learnerLevel: String? = null,
    ): TextSuggestion? {
        var best: TextSuggestion? = null
        var bestScore = Double.MAX_VALUE
        var storyWaits = false
        course.units.filter { it.level == libraryLevel && it.available }.sortedBy { it.order }.forEach { ref ->
            val unit = units[ref.id] ?: return@forEach
            val isStory = ref.module == STORY
            // Whoever has begun the story wants to know how it goes on.
            val begun = isStory && completedLessonIds.any { it.startsWith(ref.id.substringBeforeLast('-')) }
            val distance = if (begun) -BEGUN else levelPenalty(if (isStory) ref.id else ref.module, learnerLevel)
            val open = unit.lessons.filter { it.id !in completedLessonIds }
            // A story is read in order: only its next episode, and no later part before the earlier ones.
            val candidates = if (!isStory) open else open.take(1).filter { !storyWaits }
            if (isStory && open.isNotEmpty()) storyWaits = true
            candidates.forEach { lesson ->
                val coverage = TextCoverage.coverage(TextCoverage.passageOf(lesson), known)
                if (coverage.total < MIN_WORDS) return@forEach
                // Too hard counts double against, so a slightly easy text beats a slightly hard one.
                val gap = coverage.share - TARGET
                val score = distance + if (gap < 0) -gap * 2 else gap
                if (score < bestScore) {
                    bestScore = score
                    best = TextSuggestion(unit.id, lesson.id, lesson.title, coverage.percent)
                }
            }
        }
        return best
    }

    /**
     * The next episode of the story, always in order, for a learner at [learnerLevel] or above the episode's own level.
     * At the same level it waits until most of its words are known. Whoever starts at B1 or B2 ([start]) and has read
     * nothing of the story yet joins it at that part: every episode begins with what happened so far.
     */
    fun nextEpisode(
        course: Course,
        units: Map<String, CourseUnit>,
        completedLessonIds: Set<String>,
        known: KnownWords,
        learnerLevel: String,
        start: StartLevel = StartLevel.A1,
    ): TextSuggestion? {
        val learner = StartLevel.LEVEL_ORDER.indexOf(learnerLevel)
        val parts = course.units.filter { it.module == STORY && it.available }.sortedBy { it.order }
        fun levelOf(id: String) = StartLevel.LEVEL_ORDER.indexOf(id.substringAfterLast('-').uppercase())
        val joinsLate = start >= StartLevel.B1 &&
            parts.none { p -> levelOf(p.id) < start.index && units[p.id]?.lessons.orEmpty().any { it.id in completedLessonIds } }
        parts.forEach { ref ->
            if (joinsLate && levelOf(ref.id) < start.index) return@forEach
            val unit = units[ref.id] ?: return@forEach
            val lesson = unit.lessons.firstOrNull { it.id !in completedLessonIds } ?: return@forEach
            val level = levelOf(ref.id)
            val percent = TextCoverage.coverage(TextCoverage.passageOf(lesson), known).percent
            return TextSuggestion(unit.id, lesson.id, lesson.title, percent).takeIf { level < learner || (level == learner && percent >= EPISODE_KNOWN) }
        }
        return null
    }

    /** The episode after the last one read, once the story has been begun; null before that, after the end of it, and while its part is above [learnerLevel]. */
    fun episodeWaiting(course: Course, units: Map<String, CourseUnit>, completedLessonIds: Set<String>, learnerLevel: String): Pair<CourseUnit, Lesson>? {
        val episodes = course.units.filter { it.module == STORY && it.available }.sortedBy { it.order }
            .mapNotNull { units[it.id] }.flatMap { u -> u.lessons.map { u to it } }
        val last = episodes.indexOfLast { it.second.id in completedLessonIds }
        val next = if (last < 0) null else episodes.drop(last + 1).firstOrNull()
        val learner = StartLevel.LEVEL_ORDER.indexOf(learnerLevel)
        return next?.takeIf { (unit, _) -> StartLevel.LEVEL_ORDER.indexOf(unit.id.substringAfterLast('-').uppercase()) <= learner }
    }

    private const val EPISODE_KNOWN = 80

    /** What a text's own level ("let-b1", "lib-r-storia-b1") costs it: nothing at the learner's level, little one below, more further off. */
    private fun levelPenalty(id: String?, learnerLevel: String?): Double {
        val text = StartLevel.LEVEL_ORDER.indexOf(id?.substringAfterLast('-')?.uppercase())
        val learner = StartLevel.LEVEL_ORDER.indexOf(learnerLevel)
        if (text < 0 || learner < 0) return 0.0
        val below = learner - text
        return when {
            below < 0 -> -below * ABOVE
            below <= 1 -> below * ONE_BELOW
            else -> (below - 1) * FAR_BELOW
        }
    }

    /** The module of the serial story (tools/authoring/storia.py). */
    private const val STORY = "storia"
    private const val BEGUN = 0.03
    private const val ABOVE = 0.03
    private const val ONE_BELOW = 0.01
    private const val FAR_BELOW = 0.05
}
