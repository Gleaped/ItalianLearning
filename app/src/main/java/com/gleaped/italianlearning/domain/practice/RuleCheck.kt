package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import kotlin.random.Random

/**
 * "Mettiti alla prova": a short round of questions on one grammar rule, offered at the end of its
 * reference page. Reading a rule feels like learning; recalling it is what makes it stick
 * (test-enhanced learning). The questions come from the units that practise the rule, so the
 * round can be taken at any time, also before those lessons are done.
 */
object RuleCheck {
    private const val PREFIX = "rule-"
    const val SIZE = 6

    fun lessonId(topicId: String): String = PREFIX + topicId

    /** The grammar topic of a practice lesson id, or null when it is not a rule check. */
    fun topicOf(lessonId: String): String? = lessonId.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.takeIf { it.isNotBlank() }

    /** Every self-contained question in the units [unitIds]. */
    fun candidates(units: Collection<CourseUnit>, unitIds: List<String>): List<MixCandidate> {
        val related = units.filter { it.id in unitIds }
        return DailyMix.candidates(related, related.flatMap { u -> u.lessons.map { it.id } }.toSet())
    }

    /** Up to [SIZE] questions, the units taking turns, recently answered ones last. */
    fun pick(candidates: List<MixCandidate>, recent: Set<Pair<String, Int>>, random: Random): List<MixCandidate> =
        DailyMix.pick(candidates, emptySet(), recent, random, SIZE)
}
