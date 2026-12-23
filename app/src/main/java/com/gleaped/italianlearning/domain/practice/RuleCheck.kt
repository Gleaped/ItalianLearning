package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.GrammarNote
import kotlin.random.Random

/**
 * "Mettiti alla prova": a short round of questions on one grammar rule, offered at the end of its
 * reference page. Reading a rule feels like learning; recalling it is what makes it stick
 * (test-enhanced learning). The questions come from the lessons that teach the rule, so the
 * round can be taken at any time, also before those lessons are done.
 */
object RuleCheck {
    private const val PREFIX = "rule-"
    const val SIZE = 6

    fun lessonId(topicId: String): String = PREFIX + topicId

    /** The grammar topic of a practice lesson id, or null when it is not a rule check. */
    fun topicOf(lessonId: String): String? = lessonId.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.takeIf { it.isNotBlank() }

    /** Fewer questions than this are no test of a rule, so the round is not offered. */
    const val MIN_SIZE = 4

    /**
     * Every self-contained question of the lessons that teach the rule, those with a note on the page [topicId].
     * A unit teaches several rules, so its other lessons would ask about something else. The warm-up looks back
     * at an earlier lesson, and is left out for the same reason.
     */
    fun candidates(units: Collection<CourseUnit>, topicId: String): List<MixCandidate> {
        val lessons = units.flatMap { it.lessons }.filter { l -> l.exercises.any { it is GrammarNote && it.topic == topicId } }.map { it.id }.toSet()
        return DailyMix.candidates(units.filter { u -> u.lessons.any { it.id in lessons } }, lessons).filter { it.exercise.stage != "warmup" }
    }

    /** Up to [SIZE] questions, the units taking turns, recently answered ones last. */
    fun pick(candidates: List<MixCandidate>, recent: Set<Pair<String, Int>>, random: Random): List<MixCandidate> =
        DailyMix.pick(candidates, emptySet(), recent, random, SIZE)
}
