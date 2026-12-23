package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import com.gleaped.italianlearning.domain.progress.HeardWords
import com.gleaped.italianlearning.domain.progress.InputVolume
import com.gleaped.italianlearning.domain.progress.Volume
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

    @Test
    fun wordsHeardOnRadioCountForTheWeekAndForGood() {
        var h = HeardWords.decode("")
        h = h.plus(100, 10).plus(50, 10).plus(20, 18)
        assertEquals(h, HeardWords.decode(h.encode()))
        assertEquals(170, h.total)
        assertEquals(20, h.week(18))
        assertEquals(27, Volume(0, 0, 7, 7).plus(h, 18).heardWeek)
    }
}
