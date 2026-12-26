package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.srs.Fsrs
import com.gleaped.italianlearning.domain.srs.MemoryCurve
import com.gleaped.italianlearning.domain.srs.MemoryLog
import com.gleaped.italianlearning.domain.srs.Rating
import com.gleaped.italianlearning.domain.srs.Recall
import com.gleaped.italianlearning.domain.srs.SrsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryCurveTest {
    /** Cards that come back when 90 of 100 should be known; [known] of every hundred are. */
    private fun recalls(known: Int, count: Int, perDay: Int = 10, stability: Double = 10.0) =
        (0 until count).map { Recall(100L + it / perDay, stability.toInt(), stability, (it * 37) % 100 < known) }

    @Test
    fun onlyACardThatHadTimeToBeForgottenCounts() {
        val card = SrsState(easiness = -5.0, repetitions = 3, intervalDays = 10, dueEpochDay = 110)
        assertEquals(Recall(112, 12, 10.0, true), MemoryCurve.recall(card, Rating.HARD, 112, 0.9))
        assertEquals(false, MemoryCurve.recall(card, Rating.AGAIN, 110, 0.9)!!.known)
        assertNull(MemoryCurve.recall(card, Rating.GOOD, 100, 0.9))
        assertNull(MemoryCurve.recall(SrsState(), Rating.GOOD, 100, 0.9))
        assertNull(MemoryCurve.recall(card.copy(repetitions = 0, lapses = 1), Rating.GOOD, 111, 0.9))
    }

    @Test
    fun lastingFollowsTheAnswersAndFewSayLittle() {
        assertEquals(1.0, MemoryCurve.lasting(recalls(90, 500)), 0.12)
        assertTrue(MemoryCurve.lasting(recalls(75, 500)) < 0.5)
        assertTrue(MemoryCurve.lasting(recalls(97, 500)) > 1.5)
        assertEquals(1.0, MemoryCurve.lasting(emptyList()), 0.0)
        assertEquals(1.0, MemoryCurve.lasting(recalls(100, 5)), 0.15)
    }

    @Test
    fun thePaceMovesOnlyWithEnoughAnswersOverEnoughDays() {
        fun after(all: List<Recall>, tune: Boolean = true) = all.fold(MemoryLog()) { log, r -> MemoryCurve.add(log, r, tune) }
        assertEquals(1.0, after(recalls(70, 110, perDay = 5)).pace, 0.0)
        assertEquals(1.0, after(recalls(70, 300, perDay = 50)).pace, 0.0)
        assertTrue(after(recalls(70, 200)).pace < 0.9)
        assertTrue(after(recalls(99, 200)).pace > 1.1)
        assertEquals(1.0, after(recalls(70, 200), tune = false).pace, 0.0)
        assertTrue(after(recalls(0, 2000)).pace >= MemoryCurve.SLOWEST)
        assertEquals(MemoryCurve.KEPT, after(recalls(90, 2000)).recalls.size)
    }

    @Test
    fun aFasterPaceWaitsLongerAndTheUsualOneChangesNothing() {
        val card = SrsState(easiness = -5.0, repetitions = 3, intervalDays = 10, dueEpochDay = 110)
        fun days(pace: Double) = Fsrs.review(card, Rating.GOOD, 110, 0.9, pace).intervalDays
        assertTrue(days(0.6) < days(1.0) && days(1.0) < days(1.5))
        assertTrue(days(MemoryCurve.SLOWEST) > 10)
    }

    @Test
    fun theLogComesBackFromItsFile() {
        val log = MemoryLog(1.23, 90, recalls(80, 5))
        assertEquals(log, MemoryCurve.deserialize(MemoryCurve.serialize(log)))
        assertEquals(log.recalls, MemoryCurve.undo(log.copy(recalls = log.recalls + Recall(1, 1, 1.0, true))).recalls)
        assertEquals(MemoryLog(), MemoryCurve.deserialize("rubbish\n1|x|2|1"))
    }

    @Test
    fun whatIsLeftWithoutPractice() {
        val cards = List(100) { SrsState(easiness = -5.0, repetitions = 3, intervalDays = 10, dueEpochDay = 110) }
        assertTrue(MemoryCurve.knownIn(cards, 110, 0) in 88..90)
        assertTrue(MemoryCurve.knownIn(cards, 110, 30) < MemoryCurve.knownIn(cards, 110, 0))
        assertNull(MemoryCurve.percent(recalls(90, 10)))
        assertEquals(90, MemoryCurve.percent(recalls(90, 100)))
    }
}
