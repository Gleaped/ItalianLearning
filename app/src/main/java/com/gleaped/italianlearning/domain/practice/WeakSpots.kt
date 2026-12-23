package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.domain.grading.Verdict

/** One stored answer to a lesson exercise. */
data class AttemptRecord(
    val lessonId: String,
    val exerciseIndex: Int,
    val exerciseId: String?,
    val type: String,
    val verdict: Verdict,
    val epochDay: Long,
)

/** An exercise the learner got wrong and has not yet got right often enough. */
data class WeakSpot(
    val lessonId: String,
    val exerciseIndex: Int,
    val exerciseId: String?,
    val type: String,
    val dueEpochDay: Long,
)

/**
 * "Punti deboli": exercises answered wrongly come back after 1, 3 and 7 days.
 *
 * Nothing extra is stored. The state of each exercise is worked out from its answer history:
 * a wrong answer opens (or re-opens) a weak spot; each later correct answer moves it one step
 * along [INTERVALS]; after [INTERVALS].size correct answers in a row it is closed. An "almost"
 * keeps the step and asks again after the same gap.
 */
object WeakSpots {
    /** Days to wait before asking again, by number of correct answers since the last wrong one. */
    val INTERVALS: List<Int> = listOf(1, 3, 7)

    /** Exercises asked in one practice round at most. */
    const val SESSION_SIZE = 10

    /** Quick, self-contained exercise types that can be re-asked out of their lesson. */
    val TYPES: Set<String> = setOf(
        ExerciseTypes.MULTIPLE_CHOICE,
        ExerciseTypes.GAP_FILL,
        ExerciseTypes.CONJUGATION,
        ExerciseTypes.SENTENCE_BUILD,
        ExerciseTypes.TRANSLATE,
        ExerciseTypes.ERROR_CORRECTION,
        ExerciseTypes.LISTEN_TRANSCRIBE,
        ExerciseTypes.LISTEN_CHOOSE,
        ExerciseTypes.CHOOSE_MOOD,
        ExerciseTypes.FIND_TRIGGER,
        ExerciseTypes.TRANSFORM,
        ExerciseTypes.SORT_BUCKETS,
        ExerciseTypes.MINIMAL_PAIR,
        ExerciseTypes.LISTEN_ORDER,
        ExerciseTypes.GAP_LISTEN,
    )

    /** Of a mixed round of [size], how many places go to what was missed: up to half, once there is enough of it. */
    fun shareOfMix(due: Int, size: Int): Int = if (due < MIX_MIN) 0 else minOf(due, size / 2)

    private const val MIX_MIN = 3

    fun isRetryable(exercise: Exercise): Boolean = ExerciseTypes.of(exercise) in TYPES

    private class Open(var streak: Int, var lastDay: Long, val exerciseId: String?, val type: String, var index: Int)

    /**
     * What tells one exercise from another: its id, which stays the same when a content update adds
     * exercises before it. Old answers have no id and go by their place in the lesson.
     */
    private fun keyOf(a: AttemptRecord): Pair<String, String> = a.lessonId to (a.exerciseId ?: "#${a.exerciseIndex}")

    /** Every open weak spot. [attempts] must be in the order they were answered. */
    fun open(attempts: List<AttemptRecord>): List<WeakSpot> {
        val state = LinkedHashMap<Pair<String, String>, Open>()
        for (a in attempts) {
            if (a.type !in TYPES) continue
            val key = keyOf(a)
            // The same exercise, answered before answers carried an id.
            if (a.exerciseId != null) state.remove(a.lessonId to "#${a.exerciseIndex}")?.let { state.putIfAbsent(key, it) }
            val current = state[key]
            when (a.verdict) {
                Verdict.WRONG -> state[key] = Open(0, a.epochDay, a.exerciseId, a.type, a.exerciseIndex)
                Verdict.ALMOST -> if (current != null) {
                    current.lastDay = a.epochDay
                    current.index = a.exerciseIndex
                }
                Verdict.CORRECT -> if (current != null) {
                    current.streak++
                    current.lastDay = a.epochDay
                    current.index = a.exerciseIndex
                    if (current.streak >= INTERVALS.size) state.remove(key)
                }
            }
        }
        return state.map { (key, o) ->
            WeakSpot(key.first, o.index, o.exerciseId, o.type, o.lastDay + INTERVALS[o.streak])
        }
    }

    /** Weak spots due on or before [todayEpochDay], the latest misses first: they are still fresh, and an old pile never hides them. */
    fun due(attempts: List<AttemptRecord>, todayEpochDay: Long): List<WeakSpot> =
        open(attempts).filter { it.dueEpochDay <= todayEpochDay }.sortedByDescending { it.dueEpochDay }

    /**
     * Pairs each weak spot with its exercise in the current course. An exercise that a content update
     * moved within its lesson is found again by its id, and the spot then carries its new place;
     * spots whose exercise is gone or changed are dropped.
     */
    fun resolve(spots: List<WeakSpot>, units: Map<String, CourseUnit>): List<Pair<WeakSpot, Exercise>> {
        val lessons = units.values.flatMap { it.lessons }.associateBy { it.id }
        return spots.mapNotNull { spot ->
            val exercises = lessons[spot.lessonId]?.exercises ?: return@mapNotNull null
            val there = exercises.getOrNull(spot.exerciseIndex)
            val index = when {
                spot.exerciseId == null || (there != null && there.id == null) || there?.id == spot.exerciseId -> spot.exerciseIndex
                else -> exercises.indexOfFirst { it.id == spot.exerciseId }
            }
            val exercise = exercises.getOrNull(index) ?: return@mapNotNull null
            if (ExerciseTypes.of(exercise) != spot.type) return@mapNotNull null
            spot.copy(exerciseIndex = index) to exercise
        }
    }
}

/** Ids of the practice session that re-asks weak spots; it runs in the lesson player. */
object Practice {
    const val UNIT_ID = "~practice"
    const val WEAK_LESSON_ID = "weak"
    const val TITLE = "Punti deboli"

    /** The daily mixed round, see [DailyMix]. */
    const val MIX_LESSON_ID = "mix"
    const val MIX_TITLE = "Mix del giorno"

    /** The daily speaking round, see [SpeakingMix]. */
    const val SPEAK_LESSON_ID = "speak"
    const val SPEAK_TITLE = "Parla"

    /** Questions first answered weeks ago, asked again to see what stuck, see [com.gleaped.italianlearning.domain.progress.Retention]. */
    const val PROBE_LESSON_ID = "probe"
    const val PROBE_TITLE = "Ripasso a distanza"

    /** A round on the learner's own commonest kind of mistake, see [com.gleaped.italianlearning.domain.feedback.ErrorLog]. */
    const val ERRORS_LESSON_ID = "errors"
    const val ERRORS_TITLE = "I tuoi errori"
}
