package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.profile.Placement
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.progress.CourseProgress
import com.gleaped.italianlearning.domain.progress.UnitStatus
import com.gleaped.italianlearning.domain.srs.CoreDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StartLevelTest {
    private val course: Course = ContentParser.parseCourse(File("src/main/assets/course/course.json").readText())
    private val units: Map<String, CourseUnit> = course.units.filter { it.available }.associate { ref ->
        ref.id to ContentParser.parseUnit(File("src/main/assets/course/units/${ref.id}.json").readText())
    }

    private fun progress(level: StartLevel, done: Set<String> = emptySet()) = CourseProgress(course, units, done, startLevel = level)

    @Test fun theFirstLessonIsAtTheChosenLevel() {
        StartLevel.entries.forEach { level ->
            assertEquals(level.id, progress(level).nextLesson()?.first?.level)
        }
    }

    @Test fun nothingChosenMeansB1() {
        assertEquals(StartLevel.B1, StartLevel.of(null))
        assertEquals("b1-01", CourseProgress(course, units, emptySet()).nextLesson()?.first?.id)
    }

    @Test fun aBeginnerGoesOnFromA1ThroughA2ToB1() {
        val a1 = units.values.filter { it.level == "A1" }.flatMap { u -> u.lessons.map { it.id } }.toSet()
        val a2 = units.values.filter { it.level == "A2" }.flatMap { u -> u.lessons.map { it.id } }.toSet()
        assertEquals("A2", progress(StartLevel.A1, a1).nextLesson()?.first?.level)
        assertEquals("B1", progress(StartLevel.A1, a1 + a2).nextLesson()?.first?.level)
    }

    @Test fun startingAtB2OpensB1AndTheFirstB2Unit() {
        val p = progress(StartLevel.B2)
        assertTrue(course.units.filter { it.level == "B1" && it.available }.all { p.status(it) == UnitStatus.UNLOCKED })
        val b2 = course.units.filter { it.level == "B2" && it.available }.sortedBy { it.order }
        assertEquals(UnitStatus.UNLOCKED, p.status(b2[0]))
        assertEquals(UnitStatus.LOCKED, p.status(b2[1]))
    }

    @Test fun aBeginnerIsNotTakenToKnowTheA1Words() {
        val beginner = TextCoverage.knownWords(course, units, emptySet(), StartLevel.A1)
        val b1 = TextCoverage.knownWords(course, units, emptySet())
        assertTrue(beginner.isEmpty())
        assertTrue(b1.size > 500)
        assertTrue(TextCoverage.rankLimit(units, emptySet(), StartLevel.A1) < TextCoverage.rankLimit(units, emptySet(), StartLevel.A2))
        assertEquals(1500, TextCoverage.rankLimit(units, emptySet()))
    }

    @Test fun coreWordsStartHigherForHigherLevels() {
        val ranks = StartLevel.entries.map { CoreDeck.startRank(it) }
        assertEquals(ranks.sorted(), ranks)
        assertEquals(CoreDeck.START_RANK, CoreDeck.startRank(StartLevel.B1))
    }

    @Test fun placementStopsAtTheFirstLevelThatIsTooHard() {
        assertNull(Placement.result(emptyList()))
        assertEquals(StartLevel.A1, Placement.result(listOf(false, false)))
        assertEquals(StartLevel.A2, Placement.result(listOf(true, true, false, false, false)))
        assertEquals(StartLevel.B1, Placement.result(List(6) { true } + listOf(true, false, false)))
        assertEquals(StartLevel.B2, Placement.result(List(12) { true }))
        assertNull(Placement.next(listOf(false, false)))
        assertEquals(StartLevel.A2, Placement.next(listOf(true, true, true))?.level)
    }

    @Test fun placementQuestionsAreWellFormed() {
        assertEquals(12, Placement.questions.size)
        assertEquals(Placement.questions.sortedBy { it.level.index }, Placement.questions)
        Placement.questions.forEach { q ->
            assertTrue(q.sentence, "___" in q.sentence)
            assertEquals(3, q.options.distinct().size)
            assertTrue(q.answer in q.options.indices)
        }
        // The right answer is not always in the same place.
        assertFalse(Placement.questions.groupBy { it.answer }.values.any { it.size > 6 })
    }
}
