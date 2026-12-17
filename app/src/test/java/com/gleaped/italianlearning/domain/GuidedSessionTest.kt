package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ActiveSession
import com.gleaped.italianlearning.domain.practice.GuidedSession
import com.gleaped.italianlearning.domain.practice.Practice
import com.gleaped.italianlearning.domain.practice.StepKind
import com.gleaped.italianlearning.domain.srs.ReviewLoad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidedSessionTest {
    private val lesson = GuidedSession.NextLesson("a1-01", "l2", "Al bar", 8)

    @Test
    fun fullDayRunsInOrder() {
        val steps = GuidedSession.plan(reviewReady = 30, lesson = lesson, weakDue = 4, speakAvailable = true, speakDoneToday = false)
        assertEquals(listOf(StepKind.REVIEW, StepKind.LESSON, StepKind.WEAK, StepKind.SPEAK), steps.map { it.kind })
        assertEquals(5 + 8 + 2 + 3, GuidedSession.minutes(steps))
        assertEquals("l2", steps[1].lessonId)
        assertEquals(Practice.WEAK_LESSON_ID, steps[2].lessonId)
    }

    @Test
    fun skipsWhatIsNotThere() {
        val steps = GuidedSession.plan(reviewReady = 0, lesson = null, weakDue = 0, speakAvailable = true, speakDoneToday = true)
        assertTrue(steps.isEmpty())
        val one = GuidedSession.plan(reviewReady = 0, lesson = lesson, weakDue = 0, speakAvailable = false, speakDoneToday = false)
        assertEquals(listOf(StepKind.LESSON), one.map { it.kind })
    }

    @Test
    fun bigBacklogStaysShort() {
        val steps = GuidedSession.plan(reviewReady = 500, lesson = null, weakDue = 0, speakAvailable = false, speakDoneToday = false)
        // Review time follows the daily cap, never the size of the backlog.
        assertEquals((ReviewLoad.DAILY_CAP + 5) / 6, steps.single().minutes)
    }

    @Test
    fun sessionAdvancesAndEnds() {
        val steps = GuidedSession.plan(reviewReady = 6, lesson = lesson, weakDue = 0, speakAvailable = false, speakDoneToday = false)
        var s = ActiveSession(steps)
        assertTrue(s.onReview)
        assertFalse(s.isCurrentLesson("a1-01", "l2"))
        s = s.advance()
        assertTrue(s.isCurrentLesson("a1-01", "l2"))
        s = s.advance()
        assertTrue(s.finished)
        assertNull(s.current)
        assertTrue(s.advance().finished)
    }
}
