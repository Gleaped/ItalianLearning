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

    @Test
    fun theDayDrillComesAfterPracticeAndBeforeSpeaking() {
        val drill = com.gleaped.italianlearning.domain.practice.DailyDrill.forDay(20_000)
        val steps = GuidedSession.plan(reviewReady = 12, lesson = lesson, weakDue = 4, speakAvailable = true, speakDoneToday = false, drill = drill)
        assertEquals(
            listOf(StepKind.REVIEW, StepKind.LESSON, StepKind.WEAK, StepKind.DRILL, StepKind.SPEAK),
            steps.map { it.kind },
        )
        val step = steps.first { it.kind == StepKind.DRILL }
        assertEquals(drill.route, step.route)
        val active = com.gleaped.italianlearning.domain.practice.ActiveSession(steps, index = 3)
        org.junit.Assert.assertTrue(active.isCurrentDrill(drill.route))
        org.junit.Assert.assertFalse(active.isCurrentLesson("", ""))
    }

    @Test
    fun drillsRotateThroughTheWeekAndNeedSomethingElseToJoin() {
        val days = (0L until com.gleaped.italianlearning.domain.practice.DailyDrill.entries.size.toLong()).map { com.gleaped.italianlearning.domain.practice.DailyDrill.forDay(20_000 + it) }.toSet()
        assertEquals(com.gleaped.italianlearning.domain.practice.DailyDrill.entries.toSet(), days)
        val alone = GuidedSession.plan(0, null, 0, speakAvailable = true, speakDoneToday = false, drill = com.gleaped.italianlearning.domain.practice.DailyDrill.TRAPS)
        assertEquals(listOf(StepKind.SPEAK), alone.map { it.kind })
    }

    @Test
    fun theDrillTargetsTheCommonestMistakeEveryOtherDay() {
        val d = com.gleaped.italianlearning.domain.practice.DailyDrill
        val prep = com.gleaped.italianlearning.domain.feedback.ErrorKind.PREPOSITION
        assertEquals(com.gleaped.italianlearning.domain.practice.DailyDrill.PREPOSITIONS, d.choose(20_000, prep))
        assertEquals(d.forDay(20_001), d.choose(20_001, prep))
        assertEquals(d.forDay(20_000), d.choose(20_000, null))
        assertEquals(d.forDay(20_000), d.choose(20_000, com.gleaped.italianlearning.domain.feedback.ErrorKind.MISSING))
    }

    @Test
    fun itemsDueAgainOutrankTheRotationButNotTheMistake() {
        val d = com.gleaped.italianlearning.domain.practice.DailyDrill
        val dd = com.gleaped.italianlearning.domain.practice.DailyDrill.entries
        val formal = com.gleaped.italianlearning.domain.practice.DailyDrill.FORMAL
        val coll = com.gleaped.italianlearning.domain.practice.DailyDrill.COLLOCATIONS
        val prep = com.gleaped.italianlearning.domain.feedback.ErrorKind.PREPOSITION
        // Odd day: the drill with most due wins, if at least REVISIT_MIN.
        assertEquals(coll, d.choose(20_001, prep, mapOf(formal to 4, coll to 6)))
        assertEquals(d.forDay(20_001), d.choose(20_001, null, mapOf(formal to 2)))
        // Even day with a mistake a drill trains: the mistake still comes first.
        assertEquals(com.gleaped.italianlearning.domain.practice.DailyDrill.PREPOSITIONS, d.choose(20_000, prep, mapOf(coll to 9)))
        // Even day without one: the due items.
        assertEquals(formal, d.choose(20_000, null, mapOf(formal to 3)))
        assertEquals(dd.size, dd.map { it.route }.toSet().size)
    }

    @Test
    fun aRevisitChainTakesTheDrillsWithMostDueFirst() {
        val dd = com.gleaped.italianlearning.domain.practice.DailyDrill.entries
        val due = mapOf(dd[0] to 2, dd[1] to 9, dd[2] to 0, dd[3] to 5, dd[4] to 1, dd[5] to 4)
        val steps = GuidedSession.revisit(due)
        assertEquals(listOf(dd[1], dd[3], dd[5], dd[0]).map { it.route }, steps.map { it.route })
        assertEquals(listOf(3, 2, 2, 2), steps.map { it.minutes })
        assertTrue(steps.all { it.kind == StepKind.DRILL })
        assertTrue(GuidedSession.revisit(emptyMap()).isEmpty())
        assertFalse(ActiveSession(steps, daily = false).daily)
    }
}
