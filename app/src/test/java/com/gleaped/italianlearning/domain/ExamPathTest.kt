package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.domain.oral.OralCriterion
import com.gleaped.italianlearning.domain.oral.OralLog
import com.gleaped.italianlearning.domain.oral.OralPaper
import com.gleaped.italianlearning.domain.oral.SavedOral
import com.gleaped.italianlearning.domain.progress.CourseProgress
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The way to the exam: its papers in turn, and the oral part by part. */
class ExamPathTest {
    private val assets = File("src/main/assets")
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun thePapersOfTheExamTakeTurns() {
        val course = ContentParser.parseCourse(File(assets, "course/course.json").readText())
        val units = course.units.filter { it.available }.associate { it.id to ContentParser.parseUnit(File(assets, "course/units/${it.id}.json").readText()) }
        val done = ArrayList<Pair<String, String>>()
        while (true) {
            val (unit, lesson) = CourseProgress(course, units, done.map { it.second }.toSet()).nextExamLesson() ?: break
            done += unit.id to lesson.id
        }
        // Reading, speaking, listening, language, writing.
        assertEquals(listOf("celi-01", "celi-13", "celi-02", "celi-03", "celi-04"), done.take(5).map { it.first })
        assertTrue("speaking comes early", done.indexOfFirst { it.second == "celi-05-l1" } < 25)
        val all = course.units.filter { u -> course.levels.any { it.isExam && it.id == u.level } && u.id !in listOf("celi-14", "celi-16", "celi-17") }
            .flatMap { units[it.id]!!.lessons }.filter { !it.timed && it.minutes <= 20 }.map { it.id }.toSet()
        assertEquals(all, done.map { it.second }.toSet())
        assertEquals(done.size, all.size)
        assertTrue(CourseProgress(course, units, emptySet()).nextTimedPaper()!!.second.timed)
    }

    /** A C1 learner with no exam ahead writes the workshop's texts first; everybody else the exam's. */
    @Test
    fun theWritingWorkshopTakesItsTurn() {
        val course = ContentParser.parseCourse(File(assets, "course/course.json").readText())
        val units = course.units.filter { it.available }.associate { it.id to ContentParser.parseUnit(File(assets, "course/units/${it.id}.json").readText()) }
        fun lessons(vararg ids: String) = ids.flatMap { units[it]!!.lessons }.map { it.id }.toSet()
        val core = course.units.filter { it.available && it.level in listOf("A1", "A2", "B1", "B2", "C1") }.flatMap { units[it.id]!!.lessons }.map { it.id }.toSet()
        assertEquals("celi-16", CourseProgress(course, units, emptySet()).nextWriting(forExam = false)!!.first.id)
        assertEquals("scr-c1-01", CourseProgress(course, units, core).nextWriting(forExam = false)!!.first.id)
        assertEquals("celi-16", CourseProgress(course, units, core).nextWriting()!!.first.id)
        assertEquals("celi-16", CourseProgress(course, units, core + lessons("scr-c1-01")).nextWriting(forExam = false)!!.first.id)
        assertEquals("scr-c1-01", CourseProgress(course, units, core + lessons("celi-16", "celi-17")).nextWriting()!!.first.id)
    }

    @Test
    fun everyPartOfTheOralComesRoundBeforeOneIsRepeated() {
        val papers = File(assets, "oral").listFiles()!!.filter { it.extension == "json" }.sortedBy { it.name }
            .map { json.decodeFromString(OralPaper.serializer(), it.readText()) }
        val log = ArrayList<SavedOral>()
        repeat(1 + papers.size * 3) { n ->
            val part = OralLog.nextPart(papers, log)!!
            if (n == 0) assertEquals("presentation", part.tasks.single().kind)
            log += SavedOral("$n", part.title, emptyMap(), n + 1L)
        }
        assertEquals(log.size, log.map { it.prompt }.toSet().size)
        // Then from the beginning again.
        assertEquals(log.first().prompt, OralLog.nextPart(papers, log)!!.title)
        // One part is no rehearsal of the whole.
        assertNull(OralLog.daysSinceRehearsal(log, 100L))
        assertTrue(OralLog.averages(log).isEmpty())
        assertNull(OralLog.nextPart(emptyList(), log))
    }

    @Test
    fun theWeakestAreaIsNamedOnlyWhenOneIs() {
        assertEquals(OralCriterion.GRAMMAR, OralLog.weakest(mapOf("lessico" to 4, "grammatica" to 2)))
        assertNull(OralLog.weakest(mapOf("lessico" to 4, "grammatica" to 4)))
        assertNull(OralLog.weakest(mapOf("lessico" to 4)))
        assertTrue(OralCriterion.LEXIS.band(3).startsWith("3: "))
        assertEquals(OralCriterion.LEXIS.question, OralCriterion.LEXIS.band(0))
    }
}
