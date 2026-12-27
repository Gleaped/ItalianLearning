package com.gleaped.italianlearning.domain.coverage

import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.profile.StartLevel

/** A library lesson picked for today, with the share of its words the learner already knows; [series] names the story of an episode. */
data class TextSuggestion(val unitId: String, val lessonId: String, val title: String, val percent: Int, val series: String = "") {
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
 * The serial stories are never among them: they have an order of their own ([nextEpisode]).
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
        course.units.filter { it.level == libraryLevel && it.available && it.module != STORY }.sortedBy { it.order }.forEach { ref ->
            val unit = units[ref.id] ?: return@forEach
            val distance = levelPenalty(ref.module, learnerLevel)
            unit.lessons.filter { it.id !in completedLessonIds }.forEach { lesson ->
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
     * The next episode of a story, always in order, for a learner at [learnerLevel] or above the episode's own level.
     * At the same level it waits until most of its words are known. Whoever starts at B1 or B2 ([start]) and has read
     * nothing of the first story yet joins it at that part: every episode begins with what happened so far. The other
     * stories are read from their first part. A part once begun is finished before another story goes on.
     */
    fun nextEpisode(
        course: Course,
        units: Map<String, CourseUnit>,
        completedLessonIds: Set<String>,
        known: KnownWords,
        learnerLevel: String,
        start: StartLevel = StartLevel.A1,
    ): TextSuggestion? {
        val learner = levelIndex(learnerLevel)
        val waiting = stories(course, units).withIndex().mapNotNull { (number, parts) ->
            val joinsLate = number == 0 && start >= StartLevel.B1 &&
                parts.none { p -> levelOf(p) < start.index && p.lessons.any { it.id in completedLessonIds } }
            parts.filterNot { joinsLate && levelOf(it) < start.index }
                .firstNotNullOfOrNull { u -> u.lessons.firstOrNull { it.id !in completedLessonIds }?.let { u to it } }
        }.sortedByDescending { (unit, _) -> unit.lessons.any { it.id in completedLessonIds } }
        return waiting.firstNotNullOfOrNull { (unit, lesson) ->
            val level = levelOf(unit)
            val percent = TextCoverage.coverage(TextCoverage.passageOf(lesson), known).percent
            TextSuggestion(unit.id, lesson.id, lesson.title, percent, seriesOf(unit))
                .takeIf { level < learner || (level == learner && percent >= if (level == 0) FIRST_EPISODE_KNOWN else EPISODE_KNOWN) }
        }
    }

    /**
     * The episode after the last one read, once a story has been begun; after the end of a story, or while its next part is
     * above [learnerLevel], the next story's. Null before the first episode and after the last of all.
     */
    fun episodeWaiting(course: Course, units: Map<String, CourseUnit>, completedLessonIds: Set<String>, learnerLevel: String): Pair<CourseUnit, Lesson>? {
        val learner = levelIndex(learnerLevel)
        val stories = stories(course, units).map { parts -> parts.flatMap { u -> u.lessons.map { u to it } } }
        val lastRead = stories.map { story -> story.indexOfLast { it.second.id in completedLessonIds } }
        if (lastRead.all { it < 0 }) return null
        return stories.zip(lastRead).mapNotNull { (story, last) -> story.getOrNull(last + 1) }
            .filter { (unit, _) -> levelOf(unit) <= learner }
            .maxByOrNull { (unit, _) -> if (unit.lessons.any { it.id in completedLessonIds }) 1 else 0 }
    }

    /** "La chiave di ottone" out of "La chiave di ottone, prima parte". */
    fun seriesOf(unit: CourseUnit): String = unit.title.substringBefore(',')

    /** The stories, each as its parts in order: "lib-r-storia-a1", "lib-r-storia-a2" and so on are one. */
    private fun stories(course: Course, units: Map<String, CourseUnit>): List<List<CourseUnit>> =
        course.units.filter { it.module == STORY && it.available }.sortedBy { it.order }
            .groupBy { it.id.substringBeforeLast('-') }.values.map { parts -> parts.mapNotNull { units[it.id] } }

    private fun levelIndex(level: String) = StartLevel.LEVEL_ORDER.indexOf(level.uppercase())
    private fun levelOf(part: CourseUnit) = levelIndex(part.id.substringAfterLast('-'))

    private const val EPISODE_KNOWN = 80

    /** The A1 part is read aloud and shows its new words first, and the story is what makes a beginner come back. */
    private const val FIRST_EPISODE_KNOWN = 70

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

    /** The module of the serial stories (tools/authoring/storia.py and mossa.py). */
    private const val STORY = "storia"
    private const val ABOVE = 0.03
    private const val ONE_BELOW = 0.01
    private const val FAR_BELOW = 0.05
}
