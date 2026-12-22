package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.AttemptRecord

/**
 * Delayed retention. Most evidence on language apps comes from tests taken straight after
 * practice, so the useful question is what is still known weeks later. This finds exercises
 * first answered three or more weeks ago, asks them again ("Ripasso a distanza") and reports
 * how many of those later answers were right.
 */
object Retention {
    /** An exercise counts as "long ago" when it was first answered at least this many days back. */
    const val MIN_GAP_DAYS = 21

    /** Not offered again if it was answered within this many days. */
    const val QUIET_DAYS = 14

    /** Exercises needed before the round is offered. */
    const val MIN_ITEMS = 6

    /** Exercises (lesson id, index) first answered long ago and not answered lately. */
    fun eligibleKeys(attempts: List<AttemptRecord>, todayEpochDay: Long): Set<Pair<String, Int>> {
        val first = HashMap<Pair<String, Int>, Long>()
        val last = HashMap<Pair<String, Int>, Long>()
        for (a in attempts) {
            val key = a.lessonId to a.exerciseIndex
            first[key] = minOf(first[key] ?: a.epochDay, a.epochDay)
            last[key] = maxOf(last[key] ?: a.epochDay, a.epochDay)
        }
        return first.filter { (key, day) ->
            todayEpochDay - day >= MIN_GAP_DAYS && todayEpochDay - (last[key] ?: day) >= QUIET_DAYS
        }.keys
    }

    /** Units whose exercises were still answered well weeks later: enough of them, and mostly right. */
    fun heldUnits(attempts: List<AttemptRecord>, unitOf: (lessonId: String) -> String?): Set<String> {
        val first = HashMap<Pair<String, Int>, Long>()
        for (a in attempts) {
            val key = a.lessonId to a.exerciseIndex
            first[key] = minOf(first[key] ?: a.epochDay, a.epochDay)
        }
        return attempts.filter { it.epochDay - first.getValue(it.lessonId to it.exerciseIndex) >= MIN_GAP_DAYS }
            .groupBy { unitOf(it.lessonId) }
            .filter { (unit, later) ->
                unit != null && later.size >= HELD_ANSWERS && later.count { it.verdict == Verdict.CORRECT } * 100 >= later.size * HELD_PERCENT
            }
            .keys.filterNotNull().toSet()
    }

    private const val HELD_ANSWERS = 3
    private const val HELD_PERCENT = 70

    /** Accuracy over answers given at least [MIN_GAP_DAYS] after the exercise was first answered. */
    fun delayed(attempts: List<AttemptRecord>): Accuracy {
        val first = HashMap<Pair<String, Int>, Long>()
        for (a in attempts) {
            val key = a.lessonId to a.exerciseIndex
            first[key] = minOf(first[key] ?: a.epochDay, a.epochDay)
        }
        val later = attempts.filter { a -> a.epochDay - (first[a.lessonId to a.exerciseIndex] ?: a.epochDay) >= MIN_GAP_DAYS }
        val points = later.sumOf {
            when (it.verdict) {
                Verdict.CORRECT -> 1.0
                Verdict.ALMOST -> 0.5
                Verdict.WRONG -> 0.0
            }
        }
        return Accuracy(later.size, points)
    }
}
