package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.content.Roleplay
import com.gleaped.italianlearning.content.Shadow
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.content.SpeakRepeat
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

    /**
     * Turns of the role-plays in finished lessons, each on its own: what the partner asks, and the learner's answer.
     * All the turns of one role-play share its place in the lesson, so a round takes one of them at most.
     */
    fun roleplayTurns(units: Collection<CourseUnit>, completedLessonIds: Set<String>): List<MixCandidate> =
        units.flatMap { unit ->
            unit.lessons.filter { it.id in completedLessonIds }.flatMap { lesson ->
                lesson.exercises.flatMapIndexed { index, e ->
                    if (e !is Roleplay) return@flatMapIndexed emptyList()
                    e.turns.zipWithNext().mapNotNull { (asked, answer) ->
                        val fits = asked.isNpc && !answer.isNpc && asked.said.trimEnd().endsWith('?') && asked.said.split(' ').size >= MIN_WORDS &&
                            answer.text.split(' ').size >= MIN_WORDS && '{' !in asked.text + answer.text
                        if (!fits) return@mapNotNull null
                        val turn = SpeakRespond(
                            id = e.id, prompt = asked.said, promptHelp = e.scenario.ifBlank { null }, keywords = answer.keywords,
                            modelAnswer = answer.text, manVoice = e.manVoice(asked), modelInOwnVoice = true,
                        )
                        MixCandidate(unit.id, lesson.id, index, turn)
                    }
                }
            }
        }

    private const val MIN_WORDS = 3

    /** An item asked within this many days waits while there are others. */
    const val REST_DAYS = 14

    /**
     * Up to [size] exercises: those not asked in the last [REST_DAYS] days first, no type filling more than about
     * half of these, then the ones asked longest ago. [lastAsked] holds the day each item was last answered.
     */
    fun pick(
        candidates: List<MixCandidate>,
        lastAsked: Map<Pair<String, Int>, Long>,
        today: Long,
        random: Random,
        size: Int = SIZE,
    ): List<MixCandidate> {
        if (candidates.isEmpty() || size <= 0) return emptyList()
        // "Ciao!" is said once in its lesson; a whole sentence is worth saying again.
        val worth = candidates.filter { words(it.exercise) > 1 }.ifEmpty { candidates }
        val (rested, tired) = worth.shuffled(random).distinctBy { it.key }.partition { c -> lastAsked[c.key].let { it == null || it <= today - REST_DAYS } }
        val perType = HashMap<String, Int>()
        val maxPerType = (size + 1) / 2
        val picked = ArrayList<MixCandidate>()
        for (c in rested) {
            if (picked.size == size) break
            if ((perType[c.type] ?: 0) >= maxPerType) continue
            perType[c.type] = (perType[c.type] ?: 0) + 1
            picked += c
        }
        val rest = (rested - picked.toSet()) + tired.sortedBy { lastAsked[it.key] ?: 0L }
        return picked + rest.take(size - picked.size)
    }

    private fun words(exercise: Exercise): Int = when (exercise) {
        is SpeakRepeat -> exercise.text.trim().split(' ').size
        is Shadow -> exercise.text.trim().split(' ').size
        else -> Int.MAX_VALUE
    }
}
