package com.gleaped.italianlearning.domain.srs

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * FSRS-4.5 scheduling (Free Spaced Repetition Scheduler) with the published default weights,
 * working on the same [SrsState] and [Rating] as [Sm2] so it needs no database change.
 *
 * Memory state is kept in the existing columns:
 *  - stability  = [SrsState.intervalDays]  (at 90 % target retention the interval equals stability)
 *  - difficulty = stored in [SrsState.easiness] as a NEGATIVE number (-1 .. -10)
 *  - last review day = dueEpochDay - intervalDays
 *  - a card just missed (repetitions 0, an interval above 0) is due tomorrow whatever its stability, so
 *    its last review day is dueEpochDay - 1. What is left of its stability waits in intervalDays.
 * A positive easiness is a card last scheduled by SM-2; its difficulty is converted on the next review,
 * so existing decks carry over without a migration.
 */
object Fsrs {
    private val w = doubleArrayOf(
        0.4872, 1.4003, 3.7145, 13.8206, 5.1618, 1.2298, 0.8975, 0.031, 1.6474,
        0.1367, 1.0461, 2.1072, 0.0793, 0.3246, 1.587, 0.2272, 2.8755,
    )
    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0
    const val MAX_INTERVAL_DAYS = 365

    /** The default target: a card is due when the chance of recalling it has fallen to 90 %. */
    const val DEFAULT_RETENTION = 0.9

    /** Target recall chance when a card falls due, set from Settings (0.80 to 0.95). */
    @Volatile
    var desiredRetention: Double = DEFAULT_RETENTION

    /** How fast the learner's own memories grow beside the usual, from [MemoryCurve]; 1.0 until enough is known. */
    @Volatile
    var pace: Double = MemoryCurve.USUAL

    /**
     * Interval factor for a target [retention]: the days until recall falls to that chance, relative
     * to the days at 90 %. Higher retention gives shorter intervals (about 0.5 at 95 %), lower gives longer.
     */
    fun intervalScale(retention: Double): Double {
        val r = retention.coerceIn(0.7, 0.99)
        return (r.pow(-2.0) - 1) / (DEFAULT_RETENTION.pow(-2.0) - 1)
    }

    /** Probability of recalling a card of the given stability after [elapsedDays]. */
    fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1 + FACTOR * elapsedDays / stability).pow(DECAY)

    /** The chance that the card is still known on [day]. */
    fun recallOn(state: SrsState, day: Long, retention: Double = desiredRetention): Double {
        val last = state.dueEpochDay - if (relearning(state)) 1 else state.intervalDays
        return retrievability((day - last).coerceAtLeast(0).toDouble(), max(0.1, state.intervalDays / intervalScale(retention)))
    }

    /** Missed at the last answer and not known since. */
    private fun relearning(state: SrsState): Boolean = state.repetitions == 0 && (state.lapses > 0 || state.intervalDays > 0)

    /** Days until recall probability falls to 90 % (equal to stability by construction). */
    private fun intervalFor(stability: Double): Int = stability.roundToInt().coerceIn(1, MAX_INTERVAL_DAYS)

    private fun initialDifficulty(rating: Rating): Double = (w[4] - (rating.grade - 3) * w[5]).coerceIn(1.0, 10.0)

    /** Difficulty of a card as FSRS sees it, converting an SM-2 ease factor (1.3 .. 2.5+) if needed. */
    fun difficultyOf(state: SrsState): Double =
        if (state.easiness < 0) -state.easiness
        else (1.0 + (2.8 - state.easiness.coerceIn(1.3, 2.8)) / 1.5 * 8.0).coerceIn(1.0, 10.0)

    fun review(state: SrsState, rating: Rating, todayEpochDay: Long, retention: Double = desiredRetention, pace: Double = this.pace): SrsState {
        val scale = intervalScale(retention)
        val isNew = state.repetitions == 0 && state.intervalDays == 0 && state.lapses == 0
        if (isNew) {
            val s0 = w[rating.grade - 1].coerceAtLeast(0.1)
            val d0 = initialDifficulty(rating)
            return if (rating == Rating.AGAIN) {
                // Not known at first sight is no lapse: there was nothing to forget yet.
                state.copy(easiness = -d0, repetitions = 0, intervalDays = 1, dueEpochDay = todayEpochDay + 1)
            } else {
                val days = intervalFor(s0 * pace * scale)
                state.copy(
                    easiness = -d0, repetitions = 1, intervalDays = days, dueEpochDay = todayEpochDay + days,
                )
            }
        }
        // The stored interval is stability times the target-retention scale, so stability is the interval over it.
        val s = max(0.1, state.intervalDays / scale)
        val d = difficultyOf(state)
        val relearning = relearning(state)
        val last = state.dueEpochDay - if (relearning) 1 else state.intervalDays
        val elapsed = max(0L, todayEpochDay - last).toDouble()
        val r = retrievability(elapsed, s)
        // Difficulty drifts toward the mean-reverted target; Good leaves it roughly where it was.
        val d1 = (w[7] * initialDifficulty(Rating.GOOD) + (1 - w[7]) * (d - w[6] * (rating.grade - 3))).coerceIn(1.0, 10.0)
        if (rating == Rating.AGAIN) {
            // Missed again minutes later, in the same evening: one lapse, not two.
            if (relearning && elapsed == 0.0) return state.copy(dueEpochDay = todayEpochDay + 1)
            // A lapse always comes back tomorrow; the review screen re-queues it within the session too.
            // But a word known for months is not a new word: part of its stability survives, and the
            // next pass carries on from there instead of climbing up from one day again.
            val left = w[11] * d.pow(-w[12]) * ((s + 1).pow(w[13]) - 1) * exp(w[14] * (1 - r))
            return state.copy(
                easiness = -d1, repetitions = 0, intervalDays = intervalFor(min(s, left) * scale), dueEpochDay = todayEpochDay + 1,
                lapses = state.lapses + 1,
            )
        }
        // Passed again minutes after it was forgotten: that shows little, so it still comes back tomorrow.
        if (relearning && elapsed == 0.0) return state.copy(dueEpochDay = todayEpochDay + 1)
        val hard = if (rating == Rating.HARD) w[15] else 1.0
        val easy = if (rating == Rating.EASY) w[16] else 1.0
        val s1 = s * (1 + exp(w[8]) * (11 - d) * s.pow(-w[9]) * (exp(w[10] * (1 - r)) - 1) * hard * easy * pace)
        // A pass never shrinks the interval, and Hard < Good < Easy always differ by a day at least.
        var days = intervalFor(max(s1, s + 1) * scale)
        if (rating == Rating.HARD) days = max(1, min(days, max(state.intervalDays + 1, (state.intervalDays * 1.2).roundToInt())))
        if (rating == Rating.EASY) days = min(MAX_INTERVAL_DAYS, max(days, state.intervalDays + 2))
        return state.copy(
            easiness = -d1, repetitions = state.repetitions + 1, intervalDays = days,
            dueEpochDay = todayEpochDay + days,
        )
    }
}

/** FSRS grade 1..4 for a rating (Again, Hard, Good, Easy). */
val Rating.grade: Int
    get() = when (this) {
        Rating.AGAIN -> 1
        Rating.HARD -> 2
        Rating.GOOD -> 3
        Rating.EASY -> 4
    }
