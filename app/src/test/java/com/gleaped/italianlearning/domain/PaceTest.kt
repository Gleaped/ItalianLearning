package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.progress.Pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PaceTest {
    private val today = LocalDate.of(2027, 1, 10).toEpochDay()
    private val left = listOf("A2" to 28, "B1" to 56)

    @Test fun aLessonADay() {
        val r = Pace.report(left, (0L until 28L).map { today - it }, today)!!
        assertEquals(7.0, r.perWeek, 0.01)
        assertEquals("febbraio 2027", Pace.month(r.of("A2")!!.day))
        assertEquals("one level after the other", today + 84, r.of("B1")!!.day)
        assertTrue(r.of("B1")!!.sooner < r.of("B1")!!.day)
    }

    @Test fun whoeverHasJustBegunIsMeasuredFromTheirFirstDay() {
        val r = Pace.report(left, (0L until 14L).map { today - it }, today)!!
        assertEquals(7.0, r.perWeek, 0.01)
    }

    @Test fun aBreakCounts() {
        // Every day until two weeks ago, then nothing.
        assertEquals(3.5, Pace.report(left, (14L until 60L).map { today - it }, today)!!.perWeek, 0.01)
        assertNull("four weeks away say nothing", Pace.report(left, (30L until 60L).map { today - it }, today))
    }

    @Test fun nothingIsSaidTooSoonOrTooFarOff() {
        assertNull(Pace.report(left, emptyList(), today))
        assertNull(Pace.report(left, List(9) { today }, today))
        val slow = Pace.report(listOf("A1" to 20, "C1" to 400), listOf(0L, 7L, 14L, 21L).map { today - it }, today)!!
        assertEquals(listOf("A1"), slow.arrivals.map { it.level })
        assertTrue("a finished level has no date", Pace.report(listOf("A2" to 0, "B1" to 5), (0L until 28L).map { today - it }, today)!!.arrivals.none { it.level == "A2" })
    }
}
