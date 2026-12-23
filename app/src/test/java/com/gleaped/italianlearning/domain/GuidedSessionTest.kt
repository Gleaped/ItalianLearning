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
    private val story = PlanItem("s1e1", "1. Il cappotto", 8, unitId = "lib-r-storia-a1")
    private val exam = PlanItem("celi-1", "Parte A", 10, unitId = "celi-01")

    private fun day(round: Int, level: String = "B1") = DayInput(
        round = round, level = level, reviewReady = 12, lesson = lesson, reading = reading, listening = listening,
        drill = DailyDrill.TRAPS, speakAvailable = true, scene = scene, examWork = exam,
    )

    private fun kinds(length: SessionLength, d: DayInput) = DayPlan.plan(length, d).map { it.kind }

    @Test
    fun theShortSessionHasPeopleAndTheStoryToo() {
        val plans = (0 until DayPlan.TURNS).map { DayPlan.plan(SessionLength.SHORT, day(it).copy(story = story, reviewReady = 100)) }
        val byKind = plans.map { p -> p.map { it.kind } }
        assertEquals(listOf(0, 2, 4, 6), byKind.indices.filter { byKind[it] == listOf(StepKind.LESSON) })
        assertEquals(listOf(1, 5), byKind.indices.filter { byKind[it] == listOf(StepKind.REVIEW, StepKind.TALK) })
        assertEquals(listOf(StepKind.REVIEW, StepKind.SPEAK), byKind[3])
        assertEquals("s1e1", plans[7].last().lessonId)
        assertTrue(plans.toString(), plans.all { GuidedSession.minutes(it) <= 11 })
        // The number of cards goes with the step, so Ripasso shows no more than the plan says.
        assertEquals(20, plans[1].first().cards)
        // Nothing to keep up yet: the lesson again.
        assertEquals(listOf(StepKind.LESSON), kinds(SessionLength.SHORT, DayInput(round = 1, level = "A1", lesson = lesson)))
    }

    @Test
    fun everyStepHasItsOwnTurn() {
        val busy = day(0).copy(reviewReady = 100, weakDue = 12, mixAvailable = true, story = story)
        val plans = (0 until DayPlan.TURNS).map { DayPlan.plan(SessionLength.NORMAL, busy.copy(round = it)) }
        fun turnsWith(kind: StepKind) = plans.indices.filter { i -> plans[i].any { it.kind == kind } }
        assertTrue(plans.all { it.size <= DayPlan.MAX_STEPS && it.first().kind == StepKind.REVIEW })
        assertEquals(listOf(0, 1, 5, 7), turnsWith(StepKind.LESSON))
        // Older questions have a day of their own, however busy it is.
        assertEquals(listOf(4), turnsWith(StepKind.MIX))
        assertEquals(listOf(2, 6), turnsWith(StepKind.TEXT))
        assertEquals("s1e1", plans[2][1].lessonId)
        assertEquals("s1", plans[6][1].lessonId)
        assertEquals(listOf(3), turnsWith(StepKind.WEAK))
        assertEquals(listOf(1, 3, 5, 7), turnsWith(StepKind.TALK))
        assertTrue(plans.toString(), plans.all { GuidedSession.minutes(it) <= 20 })
        val full = (0 until DayPlan.TURNS).map { DayPlan.plan(SessionLength.FULL, busy.copy(round = it)) }
        assertTrue(full.all { it.last().kind == StepKind.TALK && GuidedSession.minutes(it) <= 30 })
    }

    @Test
    fun theFirstDayAboveA1IsAWholeSession() {
        val first = day(0).copy(reviewReady = 0, speakAvailable = false)
        assertEquals(listOf(StepKind.LESSON, StepKind.DRILL, StepKind.TALK), kinds(SessionLength.NORMAL, first))
        val zero = DayInput(round = 0, level = "A1", lesson = lesson, drill = DailyDrill.EARS)
        assertEquals(listOf(StepKind.LESSON, StepKind.DRILL), kinds(SessionLength.NORMAL, zero))
    }

    @Test
    fun repairFallsBackToOlderQuestionsAndThenToTheLesson() {
        assertEquals(listOf(StepKind.REVIEW, StepKind.MIX, StepKind.DRILL, StepKind.TALK), kinds(SessionLength.NORMAL, day(3).copy(mixAvailable = true)))
        assertEquals(listOf(StepKind.REVIEW, StepKind.LESSON, StepKind.DRILL, StepKind.TALK), kinds(SessionLength.NORMAL, day(3)))
    }

    @Test
    fun conversationsAndTheStoryGoOnBesideTheExam() {
        val d = day(0).copy(reviewReady = 100, examDaysLeft = 100, story = story)
        val plans = (0 until 24).map { DayPlan.plan(SessionLength.NORMAL, d.copy(round = it)) }
        assertEquals(8, plans.count { p -> p.any { it.kind == StepKind.EXAM } })
        assertEquals(8, plans.count { p -> p.any { it.kind == StepKind.TALK } })
        assertEquals(2, plans.count { p -> p.any { it.lessonId == "s1e1" } })
        // In the last weeks a text at the learner's own level is better practice than an easy episode.
        val season = (0 until 16).map { DayPlan.plan(SessionLength.NORMAL, d.copy(round = it, examDaysLeft = 40)) }
        assertEquals(8, season.count { p -> p.any { it.kind == StepKind.EXAM } })
        assertTrue(season.none { p -> p.any { it.lessonId == "s1e1" } })
    }

    @Test
    fun everyThirdExamTurnIsForWriting() {
        val d = day(0).copy(examDaysLeft = 100, writing = PlanItem("w1", "Scrivi", 20, unitId = "scrivi"))
        val exam = (0 until 18).map { DayPlan.plan(SessionLength.NORMAL, d.copy(round = it)) }.filter { p -> p.any { it.kind == StepKind.EXAM } }
        assertEquals(listOf(2, 5), exam.indices.filter { exam[it].map { s -> s.lessonId } == listOf("w1") })
        // Never in the short session.
        assertTrue((0 until 18).none { r -> DayPlan.plan(SessionLength.SHORT, d.copy(round = r)).any { it.kind == StepKind.EXAM } })
    }

    @Test
    fun aLongBreakEndsWithAKnownFace() {
        val back = day(4).copy(daysAway = 20, reviewReady = 40, knownScene = PlanItem("a2-treno", "In treno", 5))
        val plan = DayPlan.plan(SessionLength.SHORT, back)
        assertEquals(listOf(StepKind.TALK, StepKind.REVIEW), plan.map { it.kind })
        assertEquals("a2-treno", plan.first().scene)
        assertEquals(10, plan.last().cards)
    }

    @Test
    fun tomorrowIsNamedByItsLiveliestStep() {
        val d = day(2).copy(story = story)
        assertEquals("La chiave di ottone: 1. Il cappotto", DayPlan.highlight(DayPlan.plan(SessionLength.NORMAL, d))?.label)
        assertEquals("Conversazione: Al bar", DayPlan.highlight(DayPlan.plan(SessionLength.NORMAL, d.copy(round = 1)))?.label)
        assertNull(DayPlan.highlight(emptyList()))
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
        // Everyone at the level met twice: somebody new, one level up.
        assertEquals("job", DayPlan.sceneFor(scenes, mapOf("bar" to 2, "shop" to 2), "A2")?.id)
        assertEquals("shop", DayPlan.knownScene(scenes, mapOf("job" to 2, "shop" to 1))?.id)
        assertNull(DayPlan.sceneFor(emptyList(), emptyMap(), "A1"))
    }

    @Test
    fun aBeginnerMeetsTheScenesOfTheUnitsDone() {
        fun s(id: String, level: String, after: String = "") = com.gleaped.italianlearning.domain.conversation.Scenario(
            id = id, title = id, level = level, after = after, start = "a", states = emptyList(),
        )
        val scenes = listOf(s("albergo", "A1", "a1-06"), s("bar", "A1", "a1-05"), s("presentarsi", "A1", "a1-01"), s("shop", "A2"))
        fun next(done: Set<String>, played: Map<String, Int> = emptyMap()) = DayPlan.sceneFor(scenes, played, "A1") { it in done }?.id
        assertNull(next(emptySet()))
        assertEquals("presentarsi", next(setOf("a1-01")))
        assertNull("twice is enough while the others wait for their lessons", next(setOf("a1-01"), mapOf("presentarsi" to 2)))
        assertEquals("bar", next(setOf("a1-01", "a1-05", "a1-06"), mapOf("presentarsi" to 1)))
        assertEquals("shop", next(setOf("a1-01", "a1-05", "a1-06"), mapOf("presentarsi" to 2, "bar" to 2, "albergo" to 2)))
        // Whoever starts higher has the words already.
        assertEquals("shop", DayPlan.sceneFor(scenes, emptyMap(), "A2") { false }?.id)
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

    @Test
    fun `every step can be opened`() {
        val full = day(0).copy(story = story, weakDue = 5, mixAvailable = true, examDaysLeft = 60)
        for (length in SessionLength.entries) for (round in 0 until 48) for (away in listOf(0, 20)) {
            DayPlan.plan(length, full.copy(round = round, daysAway = away)).filter { it.kind != StepKind.REVIEW }.forEach { step ->
                // Its own screen, or a lesson for the player: never neither, never both.
                assertTrue(step.toString(), step.route.isNotEmpty() != (step.unitId.isNotEmpty() && step.lessonId.isNotEmpty()))
            }
        }
    }
}
