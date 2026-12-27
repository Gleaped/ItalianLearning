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

    /** The talks other than a scene, in the order in which they come. */
    private val TALKS = setOf("asking", "call", "argue", "retell", "interpret", "company")

    @Test
    fun theShortSessionHasPeopleAndTheStoryToo() {
        val plans = (0 until DayPlan.TURNS).map { DayPlan.plan(SessionLength.SHORT, day(it).copy(story = story, reviewReady = 100)) }
        val byKind = plans.map { p -> p.map { it.kind } }
        assertEquals(listOf(0, 2, 4, 6), byKind.indices.filter { byKind[it] == listOf(StepKind.LESSON) })
        assertEquals(listOf(1, 5), byKind.indices.filter { byKind[it] == listOf(StepKind.REVIEW, StepKind.TALK) })
        assertEquals(listOf(StepKind.REVIEW, StepKind.SPEAK), byKind[3])
        assertEquals(listOf(StepKind.WEAK, StepKind.SPEAK), kinds(SessionLength.SHORT, day(3).copy(weakDue = 3)))
        assertEquals("s1e1", plans[7].last().lessonId)
        assertTrue(plans.toString(), plans.all { GuidedSession.minutes(it) <= 11 })
        // The number of cards goes with the step, so Ripasso shows no more than the plan says.
        assertEquals(20, plans[1].first().cards)
        // Nothing to keep up yet: the lesson again.
        assertEquals(listOf(StepKind.LESSON), kinds(SessionLength.SHORT, DayInput(round = 1, level = "A1", lesson = lesson)))
    }

    @Test
    fun onSundaysTheFamilyEatsTogether() {
        val meal = PlanItem("tav-b1-1", "Chi porta il nonno?", 6)
        fun plan(d: DayInput) = DayPlan.plan(SessionLength.NORMAL, d.copy(sundayTable = meal))
        for (round in 0 until DayPlan.TURNS) {
            val p = plan(day(round))
            assertEquals(DayPlan.TABLE_ROUTE, p.last().route)
            assertTrue(p.toString(), p.size <= DayPlan.MAX_STEPS && GuidedSession.minutes(p) <= 19 && p.any { it.kind == StepKind.LESSON })
        }
        // Whoever comes on Sundays only would never see a lesson on another day.
        assertTrue(plan(day(0).copy(usualGap = 7)).none { it.route == DayPlan.TABLE_ROUTE })
        // The last weeks before the exam are for the exam.
        assertTrue((0 until DayPlan.TURNS).none { r -> plan(day(r).copy(examDaysLeft = 30)).any { it.route == DayPlan.TABLE_ROUTE } })
    }

    @Test
    fun onceAMonthTheEarIsMeasured() {
        fun turns(d: DayInput) = (0 until DayPlan.TURNS).count { r -> DayPlan.plan(SessionLength.NORMAL, d.copy(round = r, earTestDue = true)).any { it.route == DayPlan.EAR_TEST_ROUTE } }
        val b1 = day(0).copy(level = "B1", drill = DailyDrill.NUMBERS)
        assertTrue(turns(b1) >= 1)
        assertEquals(0, turns(b1.copy(level = "A2")))
        assertEquals(0, turns(b1.copy(examDaysLeft = 30)))
        assertEquals("How much of real speech you catch", DayPlan.plan(SessionLength.NORMAL, b1.copy(round = 3, earTestDue = true)).first { it.route == DayPlan.EAR_TEST_ROUTE }.about)
    }

    @Test
    fun everyStepHasItsOwnTurn() {
        val busy = day(0).copy(reviewReady = 100, weakDue = 12, mixAvailable = true, story = story)
        val plans = (0 until DayPlan.TURNS).map { DayPlan.plan(SessionLength.NORMAL, busy.copy(round = it)) }
        fun turnsWith(kind: StepKind) = plans.indices.filter { i -> plans[i].any { it.kind == kind } }
        assertTrue(plans.all { it.size <= DayPlan.MAX_STEPS })
        // The cards open one session and close the next, so whoever stops early does not always miss the talking.
        plans.forEachIndexed { i, p ->
            assertEquals(p.toString(), StepKind.REVIEW, if (i % 2 == 0) p.first().kind else p.last().kind)
            assertEquals(25, p.first { it.kind == StepKind.REVIEW }.cards)
        }
        assertEquals("fluency", plans[4].last().route)
        assertEquals("reactions", plans[6].last().route)
        assertEquals(listOf(0, 1, 5, 7), turnsWith(StepKind.LESSON))
        // Older questions have a day of their own, however busy it is.
        assertEquals(listOf(4), turnsWith(StepKind.MIX))
        assertEquals(listOf(2, 6), turnsWith(StepKind.TEXT))
        assertEquals("s1e1", plans[2][1].lessonId)
        assertEquals("s1", plans[6][1].lessonId)
        assertEquals(listOf(3), turnsWith(StepKind.WEAK))
        // With fewer cards there is room for what was missed beside a lesson too.
        val calm = (0 until DayPlan.TURNS).filter { r -> StepKind.WEAK in kinds(SessionLength.NORMAL, day(r).copy(weakDue = 6)) }
        assertEquals(listOf(0, 3, 5), calm)
        // Somebody to talk to every other day: three scenes, and once the learner asks the questions.
        assertEquals(listOf(1, 3, 7), turnsWith(StepKind.TALK))
        assertEquals(listOf(5), plans.indices.filter { i -> plans[i].any { it.route == "asking" } })
        assertTrue(plans.toString(), plans.all { GuidedSession.minutes(it) <= 20 })
        // The next time through, a text at the learner's own level, and the story where the recording was.
        val later = (0 until DayPlan.TURNS).map { DayPlan.plan(SessionLength.NORMAL, busy.copy(round = it + DayPlan.TURNS)) }
        assertEquals("r1", later[2][1].lessonId)
        assertEquals("s1e1", later[6][1].lessonId)
        assertEquals("describe", later[6].last().route)
        assertEquals("moves", DayPlan.plan(SessionLength.NORMAL, busy.copy(round = 6 + 2 * DayPlan.TURNS)).last().route)
        // A lesson added behind the learner is something new for the day of older questions.
        val added = DayPlan.plan(SessionLength.NORMAL, busy.copy(round = 4, reviewReady = 6, addedLesson = lesson.copy(id = "new")))
        assertTrue(added.toString(), added.any { it.lessonId == "new" })
        val full = (0 until DayPlan.TURNS).map { DayPlan.plan(SessionLength.FULL, busy.copy(round = it)) }
        assertTrue(full.all { p -> p.any { it.kind == StepKind.TALK || it.route == "asking" } } && full.all { GuidedSession.minutes(it) <= 30 })
    }

    @Test
    fun everyKindOfTalkComesRound() {
        val steps = (0 until 4 * DayPlan.TURNS).map { DayPlan.plan(SessionLength.NORMAL, day(it).copy(scene = scene, story = story, drill = null)) }
        // Within four times through the turns, about a month, each of the six has come once, one after the other.
        assertEquals(TALKS.toList(), steps.flatten().map { it.route }.filter { it in TALKS })
        // Something said at speed is there every week.
        val quick = setOf("reactions", "describe", "moves", "rapid")
        assertTrue(steps.chunked(DayPlan.TURNS).all { week -> week.flatten().count { it.route in quick } == 2 })
        assertEquals(quick, steps.flatten().map { it.route }.filter { it in quick }.toSet())
        // And scenes stay the most frequent talk.
        assertTrue(steps.count { p -> p.any { it.kind == StepKind.TALK } } >= 10)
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
        assertEquals(listOf(StepKind.TALK, StepKind.MIX, StepKind.DRILL, StepKind.REVIEW), kinds(SessionLength.NORMAL, day(3).copy(mixAvailable = true)))
        assertEquals(listOf(StepKind.TALK, StepKind.LESSON, StepKind.DRILL, StepKind.REVIEW), kinds(SessionLength.NORMAL, day(3)))
    }

    @Test
    fun conversationsAndTheStoryGoOnBesideTheExam() {
        val d = day(0).copy(reviewReady = 100, examDaysLeft = 100, story = story)
        val plans = (0 until 24).map { DayPlan.plan(SessionLength.NORMAL, d.copy(round = it)) }
        assertEquals(8, plans.count { p -> p.any { it.kind == StepKind.EXAM } })
        assertEquals(8, plans.count { p -> p.any { it.kind == StepKind.TALK || it.route in TALKS } })
        assertEquals(3, plans.count { p -> p.any { it.route in TALKS } })
        assertEquals(2, plans.count { p -> p.any { it.lessonId == "s1e1" } })
        // In the last weeks a text at the learner's own level is better practice than an easy episode.
        val season = (0 until 16).map { DayPlan.plan(SessionLength.NORMAL, d.copy(round = it, examDaysLeft = 40)) }
        assertEquals(8, season.count { p -> p.any { it.kind == StepKind.EXAM } })
        assertTrue(season.none { p -> p.any { it.lessonId == "s1e1" } })
    }

    @Test
    fun theFourthExamTurnIsForWriting() {
        val d = day(0).copy(examDaysLeft = 100, writing = PlanItem("w1", "Scrivi", 20, unitId = "scrivi"))
        val exam = (0 until 18).map { DayPlan.plan(SessionLength.NORMAL, d.copy(round = it)) }.filter { p -> p.any { it.kind == StepKind.EXAM } }
        assertEquals(listOf(3), exam.indices.filter { exam[it].map { s -> s.lessonId } == listOf("w1") })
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
    fun aFewDaysAwayAreEnoughForAGentleStart() {
        val back = day(4).copy(daysAway = 4, reviewReady = 40, knownScene = PlanItem("a2-treno", "In treno", 5))
        assertEquals(listOf(StepKind.TALK, StepKind.LESSON, StepKind.REVIEW), kinds(SessionLength.NORMAL, back))
        assertEquals(listOf(StepKind.TALK, StepKind.REVIEW), kinds(SessionLength.SHORT, back))
        assertTrue(kinds(SessionLength.NORMAL, back.copy(daysAway = 3)).contains(StepKind.DRILL))
    }

    @Test
    fun whoeverComesEverySaturdayIsNotBackFromABreak() {
        assertEquals(7, DayPlan.usualGap(listOf(100, 93, 86), 107))
        assertEquals(1, DayPlan.usualGap(listOf(100), 107))
        val weekly = day(4).copy(daysAway = 7, usualGap = 7, reviewReady = 40, knownScene = PlanItem("a2-treno", "In treno", 5))
        for (round in 0 until 8) for (length in SessionLength.entries) {
            val d = weekly.copy(round = round)
            assertEquals(kinds(length, d.copy(daysAway = 0)), kinds(length, d))
        }
        assertEquals(StepKind.TALK, kinds(SessionLength.NORMAL, weekly.copy(daysAway = 14)).first())
    }

    @Test
    fun theLastDaysBeforeTheExamAreCalm() {
        fun before(days: Int, length: SessionLength = SessionLength.FULL) =
            DayPlan.plan(length, day(1, level = "B2").copy(examDaysLeft = days, reviewReady = 60, weakDue = 9, oralRehearsalDue = true))
        for (days in 1..3) assertTrue(before(days).toString(), GuidedSession.minutes(before(days)) <= 10 && before(days).none { it.kind == StepKind.LESSON })
        assertEquals(listOf(StepKind.SPEAK), before(0).map { it.kind })
        assertFalse(DayPlan.rehearsalDue(2, null))
        assertTrue(before(-1).size > 2)
    }

    @Test
    fun theShortSessionKnowsAboutTheExamToo() {
        val d = day(3, level = "B2").copy(examDaysLeft = 50)
        assertEquals(listOf(DayPlan.ORAL_PART_ROUTE), DayPlan.plan(SessionLength.SHORT, d).map { it.route })
        assertEquals(listOf("celi-1"), DayPlan.plan(SessionLength.SHORT, d.copy(round = 7, shortExamWork = exam)).map { it.lessonId })
        assertEquals(StepKind.REVIEW, DayPlan.plan(SessionLength.SHORT, d.copy(round = 7)).first().kind)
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
    fun theOralHasTurnsOfItsOwnBeforeTheExam() {
        val writing = PlanItem("w", "Una lettera", 15, "celi-17")
        fun d(r: Int, rehearsal: Boolean = false) = day(r, level = "B2").copy(examDaysLeft = 60, writing = writing, oralRehearsalDue = rehearsal)
        val plans = (0 until 16).map { DayPlan.plan(SessionLength.FULL, d(it)) }
        // One part with the examiner and the round of three recorded tasks take turns.
        assertEquals(1, plans.count { p -> p.any { it.route == DayPlan.ORAL_PART_ROUTE } })
        assertEquals(1, plans.count { p -> p.any { it.route == DayPlan.ORAL_ROUND_ROUTE } })
        assertEquals(2, plans.count { p -> p.any { it.lessonId == "w" } })
        // On a writing day of the long session something is said as well.
        assertTrue(plans.filter { p -> p.any { it.lessonId == "w" } }.all { it.size == 2 })
        assertEquals(listOf(DayPlan.ORAL_EXAM_ROUTE), DayPlan.plan(SessionLength.FULL, d(3, rehearsal = true)).map { it.route })
        assertTrue(DayPlan.rehearsalDue(30, null))
        assertTrue(DayPlan.rehearsalDue(30, 14))
        assertFalse(DayPlan.rehearsalDue(30, 5))
        assertFalse(DayPlan.rehearsalDue(90, null))
        assertFalse(DayPlan.rehearsalDue(null, null))
    }

    @Test
    fun aLongTaskDoesNotMakeALongDay() {
        val busy = day(0, level = "B2").copy(reviewReady = 100, examDaysLeft = 60)
        for (minutes in listOf(10, 14, 15, 16)) for (round in 0 until 16) {
            val plan = DayPlan.plan(SessionLength.NORMAL, busy.copy(round = round, examWork = exam.copy(minutes = minutes)))
            assertTrue("$plan", GuidedSession.minutes(plan) <= 20)
        }
        // Fewer cards first, and the speaking stays as long as there is room for it.
        val paper = DayPlan.plan(SessionLength.NORMAL, busy.copy(round = 1, examWork = exam.copy(minutes = 14)))
        assertEquals(listOf(StepKind.REVIEW, StepKind.EXAM, StepKind.SPEAK), paper.map { it.kind })
        assertEquals(10, paper.first().cards)
        // Once the course is done, a composition is the whole day.
        val after = day(0, level = "C1").copy(lesson = null, reviewReady = 100, writing = PlanItem("w1", "Scrivi", 20, unitId = "scrivi"))
        assertEquals(listOf("w1"), DayPlan.plan(SessionLength.NORMAL, after).map { it.lessonId })
        // A paper as the day's lesson does not share it with a conversation.
        val long = DayPlan.plan(SessionLength.NORMAL, day(1, level = "C1").copy(reviewReady = 100, lesson = lesson.copy(minutes = 16)))
        assertEquals(listOf(StepKind.LESSON, StepKind.REVIEW), long.map { it.kind })
    }

    @Test
    fun onceAMonthTheVoiceTakesThePlaceOfSpeaking() {
        fun routes(d: DayInput, length: SessionLength = SessionLength.NORMAL) = DayPlan.plan(length, d).map { it.route }
        val due = day(2).copy(voiceDue = true)
        assertTrue(DayPlan.VOICE_ROUTE in routes(due))
        assertFalse(DayPlan.VOICE_ROUTE in routes(day(2)))
        assertTrue(DayPlan.VOICE_ROUTE in routes(day(3).copy(voiceDue = true), SessionLength.SHORT))
        // A conversation goes on being a conversation, and the last days before the exam look ahead.
        assertFalse(DayPlan.VOICE_ROUTE in routes(day(1).copy(voiceDue = true)))
        for (left in 0..3) assertFalse(DayPlan.VOICE_ROUTE in routes(due.copy(examDaysLeft = left)))
    }

    @Test
    fun withoutTheMicrophoneNothingNeedsIt() {
        val aloud = setOf(DayPlan.ORAL_EXAM_ROUTE, DayPlan.ORAL_PART_ROUTE, DayPlan.ORAL_ROUND_ROUTE, DayPlan.VOICE_ROUTE, "fluency")
        for (left in listOf(null, 2, 40, 100)) for (next in listOf(lesson, null)) for (length in SessionLength.entries) for (round in 0 until 24) {
            val d = day(round, level = "B2").copy(lesson = next, examDaysLeft = left, canSpeak = false, oralRehearsalDue = true)
            val plan = DayPlan.plan(length, d)
            assertTrue("$plan", plan.isNotEmpty() && plan.none { it.route in aloud } && DayPlan.more(d)?.route !in aloud)
        }
    }

    @Test
    fun everyStepSaysWhatItIs() {
        val busy = day(0).copy(weakDue = 9, mixAvailable = true, story = story, examDaysLeft = 100, voiceDue = true)
        val steps = (0 until 24).flatMap { r -> SessionLength.entries.flatMap { DayPlan.plan(it, busy.copy(round = r)) } }
        assertTrue(steps.all { it.about.isNotBlank() && it.title.isNotBlank() })
        // Every drill has words of its own; the general ones are only for a route nobody has named.
        assertTrue(steps.none { it.about == "A quick drill" })
        val talk = steps.first { it.kind == StepKind.TALK }
        assertEquals("Al bar" to "Conversation", talk.title to talk.about)
        assertEquals("Listening", steps.first { it.lessonId == "s1" }.about)
        assertEquals("La chiave di ottone: 1. Il cappotto", steps.first { it.lessonId == "s1e1" }.title)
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
        fun again(times: Int, days: Int) =
            DayPlan.sceneFor(scenes, mapOf("presentarsi" to times), "A1", mapOf("presentarsi" to days)) { it == "a1-01" }?.id
        assertNull(again(times = 2, days = 6))
        assertEquals("a week later it is good to hear oneself again", "presentarsi", again(times = 2, days = 7))
        assertNull(again(times = 3, days = 10))
        assertEquals("presentarsi", again(times = 3, days = 14))
        // Whoever starts higher has the words already.
        assertEquals("shop", DayPlan.sceneFor(scenes, emptyMap(), "A2") { false }?.id)
    }

    @Test
    fun beginnersOnlyGetDrillsTheyCanDo() {
        for (d in 20_000L..20_010L) {
            assertTrue(DailyDrill.choose(d, null, mapOf(DailyDrill.TRAPS to 9), DailyDrill.suited("A1")) in setOf(DailyDrill.LIVE, DailyDrill.SMALL, DailyDrill.SIGNS, DailyDrill.NUMBERS, DailyDrill.EARS))
            assertTrue(DailyDrill.choose(d, null, emptyMap(), DailyDrill.suited("A2")) in DailyDrill.suited("A2"))
            assertTrue(DailyDrill.VERBS in DailyDrill.suited("A1") { it == "a1-04" })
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
        val both = log.withSaid("Mi piace molto", aloud = true)
        assertEquals("what was spoken goes first", listOf("Mi piace molto"), both.best(1))
        assertTrue(SessionLog().withLearned(" ").learned.isEmpty())
    }

    @Test
    fun everyOtherDrillIsTheOneNeededMost() {
        val prep = com.gleaped.italianlearning.domain.feedback.ErrorKind.PREPOSITION
        val due = mapOf(DailyDrill.FORMAL to 4, DailyDrill.COLLOCATIONS to 6)
        assertEquals("the mistake first", DailyDrill.PREPOSITIONS, DailyDrill.choose(8, prep, due))
        assertEquals("then what is due", DailyDrill.COLLOCATIONS, DailyDrill.choose(8, null, due))
        for (r in 0L..200L) assertTrue("$r", DailyDrill.choose(r, prep, due) != DailyDrill.choose(r + 1, prep, due))
    }

    @Test
    fun everyDrillComesUp() {
        // The turns of the plan that have room for a drill.
        val rounds = (0L until 160L).filter { it % 8 in setOf(0L, 1L, 3L, 4L, 5L, 7L) }
        val prep = com.gleaped.italianlearning.domain.feedback.ErrorKind.PREPOSITION
        for (level in listOf("A1", "A2", "B1")) for (error in listOf(null, prep)) {
            val suited = DailyDrill.suited(level)
            assertEquals("$level $error", suited, rounds.map { DailyDrill.choose(it, error, emptyMap(), suited) }.toSet())
        }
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

    @Test
    fun outsideThereIsAListeningSession() {
        assertNull(DayPlan.outAndAbout(day(0)))
        val steps = DayPlan.outAndAbout(day(0).copy(mixAvailable = true))!!
        assertTrue(ActiveSession(steps).outAndAbout)
        assertFalse(ActiveSession(DayPlan.plan(SessionLength.NORMAL, day(0))).outAndAbout)
    }

    @Test
    fun aLittleMoreIsNotAlwaysTheSame() {
        // Every other time, once through all twenty.
        val offers = (0 until 40).map { DayPlan.more(day(it).copy(story = story, probeAvailable = true))!!.label }
        assertEquals(20, offers.count { it.startsWith(DayPlan.STORY_TITLE) })
        assertEquals(setOf("Diario", "Ricostruisci", "Scioltezza", "Reagisci al volo", "Dillo con altre parole", "La tua mossa", "Fai da interprete", "Non sono d'accordo", "Pronto?", "In compagnia", "Passaparola", "A raffica", "Fai tu le domande", "Al bivio", "Tra te e te", "Ai fornelli", "Ripasso a distanza", "Italiano vero", "Notizie", "Vocali"), offers.filterNot { it.startsWith(DayPlan.STORY_TITLE) }.toSet())
    }

    @Test
    fun nearTheExamTheDrillsStillTakeTurns() {
        val prep = com.gleaped.italianlearning.domain.feedback.ErrorKind.PREPOSITION
        val drills = (0 until 80).map { day(it).copy(examDaysLeft = 40) }.filterNot(DayPlan::isExamTurn)
            .map { DailyDrill.choose(DayPlan.turn(it).toLong(), prep) }
        assertTrue(drills.zipWithNext().none { (a, b) -> a == b })
        assertTrue("$drills", drills.toSet().size > 5)
    }

    @Test
    fun theExamComesBeforeC1OnlyWithADateAhead() {
        assertEquals("exam", DayPlan.mainLesson("C1", "c1", "exam", examAhead = true))
        assertEquals("c1", DayPlan.mainLesson("C1", "c1", "exam", examAhead = false))
        assertEquals("b2", DayPlan.mainLesson("B2", "b2", "exam", examAhead = true))
        assertEquals("exam", DayPlan.mainLesson("C1", null, "exam", examAhead = false))
        assertNull(DayPlan.mainLesson<String>("C1", null, null, examAhead = false))
    }

    @Test
    fun afterTheCourseTheLearnersOwnWordsTakeTurns() {
        val writing = PlanItem("w", "Lettera", 12, "celi-16")
        val steps = (0 until 32).map { round ->
            DayPlan.plan(SessionLength.NORMAL, DayInput(round = round, level = "C1", reviewReady = 10, speakAvailable = true, mixAvailable = true, writing = writing, reading = PlanItem("r", "Testo", 6), listening = PlanItem("l", "Ascolto", 6), scene = PlanItem("s", "Scena", 4)))
        }
        val routes = steps.flatten().map { it.route }
        listOf("diary", "fluency", "dictogloss").forEach { route -> assertTrue(route, routes.count { it == route } >= 3) }
        assertTrue(steps.flatten().count { it.lessonId == "w" } >= 3)
        assertTrue(steps.all { it.size in 2..DayPlan.MAX_STEPS })
    }

    @Test
    fun aLetterAndAStoryOfOnesOwnHaveTheirTurns() {
        fun routes(d: (Int) -> DayInput) = (0 until DayPlan.TURNS).map { r -> DayPlan.plan(SessionLength.NORMAL, d(r)).map { it.route } }
        val without = routes { day(it) }
        assertTrue(without.none { "letter" in it || "own-story" in it })
        val with = routes { day(it).copy(letterWaiting = true, ownStoryDue = true) }
        assertEquals(listOf(1, 7), with.indices.filter { "letter" in with[it] })
        assertEquals(listOf(0), with.indices.filter { "own-story" in with[it] })
        assertTrue("told aloud, so not without the microphone", routes { day(it).copy(ownStoryDue = true, canSpeak = false) }.none { "own-story" in it })
    }
}
