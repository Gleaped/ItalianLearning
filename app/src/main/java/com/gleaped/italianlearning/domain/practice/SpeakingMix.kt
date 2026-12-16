package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.ExerciseTypes
import kotlin.random.Random

/**
 * "Parla": a short daily round of speaking, drawn from lessons already finished. Practice only
 * pays off in the skill practised (and the CELI oral is 30 percent of the marks), so one round
 * of saying things aloud is part of every day's plan.
 */
object SpeakingMix {
    const val SIZE = 5

    /** Finished lessons needed before the round is offered. */
    const val MIN_LESSONS = 2

    val TYPES: Set<String> = setOf(
        ExerciseTypes.SPEAK_REPEAT,
        ExerciseTypes.SPEAK_RESPOND,
        ExerciseTypes.SHADOW,
        ExerciseTypes.MINIMAL_PAIR_SAY,
    )

    fun candidates(units: Collection<CourseUnit>, completedLessonIds: Set<String>): List<MixCandidate> =
        units.flatMap { unit ->
            unit.lessons.filter { it.id in completedLessonIds }.flatMap { lesson ->
                lesson.exercises.mapIndexedNotNull { index, exercise ->
                    if (ExerciseTypes.of(exercise) in TYPES) MixCandidate(unit.id, lesson.id, index, exercise) else null
                }
            }
        }

    /** Up to [size] exercises, ones not asked recently first, no type filling more than about half the round. */
    fun pick(
        candidates: List<MixCandidate>,
        recent: Set<Pair<String, Int>>,
        random: Random,
        size: Int = SIZE,
    ): List<MixCandidate> {
        if (candidates.isEmpty() || size <= 0) return emptyList()
        val (seen, fresh) = candidates.shuffled(random).partition { it.key in recent }
        val queue = ArrayDeque(fresh + seen)
        val perType = HashMap<String, Int>()
        val maxPerType = (size + 1) / 2
        val picked = ArrayList<MixCandidate>()
        while (picked.size < size && queue.isNotEmpty()) {
            val at = queue.indexOfFirst { (perType[it.type] ?: 0) < maxPerType }.coerceAtLeast(0)
            val candidate = queue.removeAt(at)
            perType[candidate.type] = (perType[candidate.type] ?: 0) + 1
            picked += candidate
        }
        return picked
    }
}
