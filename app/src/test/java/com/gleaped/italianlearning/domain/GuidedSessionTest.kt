package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ActiveSession
import com.gleaped.italianlearning.domain.practice.DailyDrill
import com.gleaped.italianlearning.domain.practice.DayInput
import com.gleaped.italianlearning.domain.practice.DayPlan
import com.gleaped.italianlearning.domain.practice.GuidedSession
import com.gleaped.italianlearning.domain.practice.PlanItem
import com.gleaped.italianlearning.domain.practice.Practice
import com.gleaped.italianlearning.domain.practice.SessionLength
import com.gleaped.italianlearning.domain.practice.SessionLog
import com.gleaped.italianlearning.domain.practice.SessionSave
import com.gleaped.italianlearning.domain.practice.StepKind
import com.gleaped.italianlearning.domain.srs.ReviewLoad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidedSessionTest {
    private val lesson = PlanItem("l2", "Al bar", 8, unitId = "a1-01")
    private val scene = PlanItem("a1-bar", "Al bar", 4)
    private val reading = PlanItem("r1", "In stazione", 5, unitId = "lib-r")
    private val listening = PlanItem("s1", "Alla radio", 5, unitId = "lib-a")
    private val exam = PlanItem("celi-1", "Parte A", 10, unitId = "celi-01")

    private fun day(round: Int, level: String = "B1") = DayInput(
        round = round, level = level, reviewReady = 12, lesson = lesson, reading = reading, listening = listening,
        drill = DailyDrill.TRAPS, speakAvailable = true, scene = scene, examWork = exam,
    )

    @Test
    fun theShortSessionAlternatesTheLessonWithCardsAndSpeaking() {
        assertEquals(listOf(StepKind.LESSON), DayPlan.plan(SessionLength.SHORT, day(0)).map { it.kind })
        assertEquals(listOf(StepKind.REVIEW, StepKind.SPEAK), DayPlan.plan(SessionLength.SHORT, day(1)).map { it.kind })
        // Nothing to keep up yet: the lesson again.
        val firstDays = DayInput(round = 1, level = "A1", lesson = lesson)
        assertEquals(listOf(StepKind.LESSON), DayPlan.plan(SessionLength.SHORT, firstDays).map { it.kind })
    }

    @Test
    fun theMiddleStepTakesTurnsAndNothingHasMoreThanFourSteps() {
        val kinds = (0..5).map { DayPlan.plan(SessionLength.NORMAL, day(it)).map { s -> s.kind } }
        assertTrue(kinds.all { it.size == DayPlan.MAX_STEPS && it[0] == StepKind.REVIEW && it[1] == StepKind.LESSON })
        assertEquals(StepKind.DRILL, kinds[0][2])
        assertEquals(StepKind.TEXT, kinds[1][2])
        assertEquals(StepKind.TEXT, kinds[2][2])
        // Speaking alternates between the round and a conversation.
        assertEquals(listOf(StepKind.SPEAK, StepKind.TALK), kinds.map { it[3] }.take(2))
        val talk = DayPlan.plan(SessionLength.FULL, day(0)).last()
        assertEquals(StepKind.TALK, talk.kind)
        assertEquals("a1-bar", talk.scene)
    }

    @Test
    fun theFirstDayAboveA1IsAWholeSession() {
        val first = day(0).copy(reviewReady = 0, speakAvailable = false)
        assertEquals(listOf(StepKind.LESSON, StepKind.DRILL, StepKind.TALK), DayPlan.plan(SessionLength.NORMAL, first).map { it.kind })
        val zero = DayInput(round = 0, level = "A1", lesson = lesson, drill = DailyDrill.EARS)
        assertEquals(listOf(StepKind.LESSON, StepKind.DRILL), DayPlan.plan(SessionLength.NORMAL, zero).map { it.kind })
    }

    @Test
    fun olderQuestionsComeTwiceInEightSessions() {
        val kinds = (0..7).map { DayPlan.plan(SessionLength.NORMAL, day(it).copy(mixAvailable = true))[2] }
        assertEquals(listOf(4, 7), kinds.indices.filter { kinds[it].kind == StepKind.MIX })
        assertEquals(Practice.MIX_LESSON_ID, kinds[4].lessonId)
    }

    @Test
    fun theNormalSessionStaysNearItsFifteenMinutes() {
        val long = day(0).copy(reviewReady = 500, lesson = lesson.copy(minutes = 12), reading = reading.copy(minutes = 9))
        val steps = DayPlan.plan(SessionLength.NORMAL, long)
        assertTrue(steps.toString(), steps.none { it.kind == StepKind.TEXT })
        // Review time follows the daily cap, never the size of the backlog.
        assertEquals((ReviewLoad.DAILY_CAP + 5) / 6, steps.first().minutes)
    }

    /** Beside a full review, a lesson and speaking there was never room for a text, so months could pass without one. */
    @Test
    fun aLongTextGetsItsOwnSessionOneTimeInFour() {
        fun busy(round: Int) = day(round).copy(
            reviewReady = 100, mixAvailable = true, reading = reading.copy(minutes = 8), listening = listening.copy(minutes = 10),
        )
        val plans = (0 until 16).map { DayPlan.plan(SessionLength.NORMAL, busy(it)) }
        val texts = plans.mapIndexedNotNull { i, p -> p.firstOrNull { it.kind == StepKind.TEXT }?.let { i to it.lessonId } }
        assertEquals(listOf(2 to "r1", 6 to "s1", 10 to "r1", 14 to "s1"), texts)
        assertTrue(plans.all { p -> p.last().kind in setOf(StepKind.SPEAK, StepKind.TALK) })
        assertTrue(plans.toString(), plans.all { GuidedSession.minutes(it) <= 22 })
        // With the lesson finished for good, or a longer session, the text and the lesson no longer compete.
        assertEquals(1, DayPlan.plan(SessionLength.FULL, busy(2)).count { it.kind == StepKind.LESSON })
    }

    @Test
    fun conversationsGoOnInExamSeason() {
        val plans = (0 until 8).map { DayPlan.plan(SessionLength.NORMAL, day(it).copy(reviewReady = 100, examDaysLeft = 40, scene = scene.copy(minutes = 8))) }
        assertEquals(4, plans.count { p -> p.any { it.kind == StepKind.EXAM } })
        assertEquals(2, plans.count { p -> p.any { it.kind == StepKind.TALK } })
        assertTrue(plans.all { GuidedSession.minutes(it) <= 23 })
    }

    @Test
    fun missedItemsTakeTheDrillsPlace() {
        val steps = DayPlan.plan(SessionLength.NORMAL, day(0).copy(weakDue = 5))
        assertEquals(Practice.WEAK_LESSON_ID, steps[2].lessonId)
    }

    @Test
    fun examWorkNeedsADateAndNeverComesBeforeB1() {
        fun exams(d: (Int) -> DayInput) = (0 until 12).count { r -> DayPlan.plan(SessionLength.NORMAL, d(r)).any { it.kind == StepKind.EXAM } }
        assertEquals(0, exams { day(it) })
        assertEquals(4, exams { day(it).copy(examDaysLeft = 150) })
        // Far from the exam, its B2 papers wait until B1 is done.
        assertEquals(0, exams { day(it).copy(examDaysLeft = 300) })
        assertEquals(4, exams { day(it, level = "B2").copy(examDaysLeft = 300) })
        assertEquals(6, exams { day(it).copy(examDaysLeft = 60) })
        assertEquals(0, exams { day(it, level = "A2").copy(examDaysLeft = 60) })
        assertEquals(0, exams { day(it).copy(examDaysLeft = -3) })
    }

    @Test
    fun withNothingElseToOfferItIsJustTheLesson() {
        val first = DayInput(round = 0, level = "A1", lesson = lesson)
        for (length in SessionLength.entries) assertEquals(listOf(StepKind.LESSON), DayPlan.plan(length, first).map { it.kind })
        assertTrue(DayPlan.plan(SessionLength.FULL, DayInput(round = 0, level = "C1")).isEmpty())
    }

    @Test
    fun aLongTimeAwaySuggestsTheShortSession() {
        assertEquals(SessionLength.SHORT, SessionLength.suggested(SessionLength.FULL, 7))
        assertEquals(SessionLength.FULL, SessionLength.suggested(SessionLength.FULL, 6))
        assertEquals(SessionLength.NORMAL, SessionLength.of(null))
    }

    @Test
    fun theNextSceneIsTheLeastPlayedAtTheLevel() {
        fun s(id: String, level: String) = com.gleaped.italianlearning.domain.conversation.Scenario(
            id = id, title = id, level = level, start = "a", states = emptyList(),
        )
        val scenes = listOf(s("bar", "A1"), s("shop", "A2"), s("job", "B1"), s("debate", "C1"))
        assertEquals("job", DayPlan.sceneFor(scenes, emptyMap(), "B1")?.id)
        assertEquals("shop", DayPlan.sceneFor(scenes, mapOf("job" to 1), "B1")?.id)
        // Two levels down is no longer practice, however rarely it was played.
        assertEquals("shop", DayPlan.sceneFor(scenes, mapOf("job" to 5, "shop" to 4), "B1")?.id)
        assertEquals("bar", DayPlan.sceneFor(scenes, emptyMap(), "A1")?.id)
        assertNull(DayPlan.sceneFor(emptyList(), emptyMap(), "A1"))
    }

    @Test
    fun beginnersOnlyGetDrillsTheyCanDo() {
        for (d in 20_000L..20_010L) {
            assertTrue(DailyDrill.choose(d, null, mapOf(DailyDrill.TRAPS to 9), DailyDrill.suited("A1")) in setOf(DailyDrill.NUMBERS, DailyDrill.EARS))
            assertTrue(DailyDrill.choose(d, null, emptyMap(), DailyDrill.suited("A2")) in DailyDrill.suited("A2"))
        }
    }

    @Test
    fun sessionAdvancesAndRemembersWhatWasDone() {
        var s = ActiveSession(DayPlan.plan(SessionLength.NORMAL, day(0).copy(reading = null, listening = null, drill = null, speakAvailable = false, scene = null)))
        assertTrue(s.onReview)
        assertFalse(s.isCurrentLesson("a1-01", "l2"))
        assertFalse(s.isCurrentLesson("", ""))
        s = s.advance(skipped = true)
        assertTrue(s.isCurrentLesson("a1-01", "l2"))
        s = s.advance()
        assertTrue(s.finished)
        assertEquals(setOf(1), s.completed)
        assertFalse(s.whole)
        assertNull(s.current)
        assertEquals(s, s.advance())
        val talk = ActiveSession(DayPlan.plan(SessionLength.FULL, day(0)), index = 3)
        assertTrue(talk.isCurrentDrill(DayPlan.TALK_ROUTE))
        assertFalse(talk.isCurrentDrill(""))
    }

    @Test
    fun theSessionLogKeepsWholeSentencesOnce() {
        val log = SessionLog().withSaid("sì grazie").withSaid("vorrei un caffè, per favore").withSaid("Vorrei un caffè, per favore")
            .withSaid("Ho lavorato in un negozio per due anni").withSaid("Mi piace molto")
        assertEquals(listOf("Vorrei un caffè, per favore", "Ho lavorato in un negozio per due anni", "Mi piace molto"), log.said)
        assertEquals(listOf("Vorrei un caffè, per favore", "Ho lavorato in un negozio per due anni"), log.best())
        assertTrue(SessionLog().withLearned(" ").learned.isEmpty())
    }

    @Test
    fun drillsRotateThroughTheWeek() {
        val days = DailyDrill.entries.indices.map { DailyDrill.forDay(20_000L + it) }.toSet()
        assertEquals(DailyDrill.entries.toSet(), days)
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

    @Test
    fun aSessionSurvivesTheAppBeingClosedOnTheSameDayOnly() {
        val steps = DayPlan.plan(SessionLength.NORMAL, day(1))
        val now = ActiveSession(steps).advance().copy(log = SessionLog().withSaid("Ieri sera ho mangiato una pizza"), touched = true)
        val text = SessionSave.encode(now, 20_000)
        assertEquals(now, SessionSave.decode(text, 20_000))
        assertEquals(null, SessionSave.decode(text, 20_001))
        assertEquals(null, SessionSave.decode("{broken", 20_000))
        assertEquals(null, SessionSave.decode(null, 20_000))
        val over = steps.fold(ActiveSession(steps)) { s, _ -> s.advance() }
        assertEquals(null, SessionSave.decode(SessionSave.encode(over, 20_000), 20_000))
    }
}
