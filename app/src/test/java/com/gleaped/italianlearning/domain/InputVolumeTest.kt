package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import com.gleaped.italianlearning.domain.progress.InputVolume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InputVolumeTest {
    private fun attempt(type: String, day: Long, index: Int = 0) =
        AttemptRecord("l1", index, null, type, Verdict.CORRECT, day)

    @Test
    fun countsReadingAndListeningWordsAndTheLastWeek() {
        val attempts = listOf(
            attempt("reading", 100),
            attempt("reading", 90),
            attempt("listen_choose", 100, 1),
            attempt("gap_fill", 100, 2),
        )
        val v = InputVolume.compute(attempts, 100) { _, i -> if (i == 1) 40 else 200 }
        assertEquals(400, v.readTotal)
        assertEquals(200, v.readWeek)
        assertEquals(40, v.heardTotal)
        assertEquals(40, v.heardWeek)
    }

    @Test
    fun emptyWhenNothingCounted() {
        val v = InputVolume.compute(emptyList(), 100) { _, _ -> 10 }
        assertTrue(v.isEmpty)
    }
}
