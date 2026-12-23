package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import com.gleaped.italianlearning.domain.progress.Retention
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RetentionTest {
    private fun a(lesson: String, index: Int, day: Long, verdict: Verdict = Verdict.CORRECT) =
        AttemptRecord(lesson, index, null, "gap_fill", verdict, day)

    @Test
    fun eligibleNeedsAnOldFirstAnswerAndNoRecentOne() {
        val attempts = listOf(
            a("l1", 0, 10),
            a("l1", 1, 10), a("l1", 1, 95),
            a("l1", 2, 90),
        )
        assertEquals(setOf("l1" to 0), Retention.eligibleKeys(attempts, 100))
    }

    @Test
    fun delayedCountsOnlyLateAnswers() {
        val attempts = (0 until 5).flatMap { i ->
            listOf(a("l", i, 1), a("l", i, 40, if (i < 4) Verdict.CORRECT else Verdict.WRONG))
        }
        val acc = Retention.delayed(attempts)
        assertEquals(5, acc.answers)
        assertEquals(80, acc.percent)
    }

    @Test
    fun practisedLastWeekIsNotLongAgo() {
        // First met on day 1, asked again on day 40 and on day 45: only the answer of day 40 came after a real gap.
        val attempts = (0 until 5).flatMap { i -> listOf(a("l", i, 45), a("l", i, 1), a("l", i, 40)) }
        assertEquals(5, Retention.delayed(attempts).answers)
    }

    @Test
    fun noPercentWithFewAnswers() {
        assertNull(Retention.delayed(listOf(a("l", 0, 1), a("l", 0, 40))).percent)
    }
}
