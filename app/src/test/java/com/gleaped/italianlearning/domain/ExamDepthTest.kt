package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.writing.WritingMarks
import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.backup.BackupCodec
import com.gleaped.italianlearning.domain.oral.OralLog
import com.gleaped.italianlearning.domain.oral.SavedOral
import com.gleaped.italianlearning.domain.practice.FreshChallenge
import com.gleaped.italianlearning.domain.progress.ExamPart
import com.gleaped.italianlearning.domain.progress.ExamReadiness
import com.gleaped.italianlearning.domain.progress.MockMarks
import com.gleaped.italianlearning.domain.progress.MockResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExamDepthTest {
    private val assets = File("src/main/assets")
    private fun unit(id: String): CourseUnit = ContentParser.parseUnit(File(assets, "course/units/$id.json").readText())

    private fun maxima(unitId: String, lesson: Int): Map<ExamPart, Int> =
        MockMarks.mark(unit(unitId).lessons[lesson], 1L, emptyMap()).associate { it.part to it.max }

    @Test
    fun papersCarryTheRealMarks() {
        // Raw maxima from docs/celi3-exam.md: A 49, B 40, C 42, D 40.
        assertEquals(mapOf(ExamPart.READING to 49, ExamPart.WRITING to 40), maxima("celi-06", 0))
        assertEquals(mapOf(ExamPart.LANGUAGE to 42), maxima("celi-06", 1))
        assertEquals(mapOf(ExamPart.LISTENING to 40), maxima("celi-06", 2))
        assertEquals(mapOf(ExamPart.READING to 49, ExamPart.WRITING to 40), maxima("celi-09", 0))
        assertTrue(maxima("celi-06", 3).isEmpty())
        // The third paper has the exam's own numbers, with whole texts to complete.
        assertEquals(mapOf(ExamPart.READING to 49, ExamPart.WRITING to 40), maxima("celi-15", 0))
        assertEquals(mapOf(ExamPart.LANGUAGE to 42), maxima("celi-15", 1))
        assertEquals(mapOf(ExamPart.LISTENING to 40), maxima("celi-15", 2))
    }

    @Test
    fun warmUpsDoNotCountAndSkippedTasksEarnNothing() {
        val paper = unit("celi-06").lessons[0]
        val onlyWarmUp = MockMarks.mark(paper, 1L, mapOf(0 to 1.0))
        assertTrue(onlyWarmUp.all { it.points == 0 })
        val all = MockMarks.mark(paper, 1L, paper.exercises.indices.associateWith { 1.0 })
        assertEquals(listOf(40, 40), all.map { it.points })
    }

    @Test
    fun nineOutOfTenIsWorthMoreThanFive() {
        val paper = unit("celi-06").lessons[0]
        fun reading(share: Double) = MockMarks.mark(paper, 1L, mapOf(4 to share)).first { it.part == ExamPart.READING }.raw
        assertEquals(9.0, reading(0.9), 1e-9)
        assertEquals(5.0, reading(0.5), 1e-9)
    }

    @Test
    fun marksSurviveStorage() {
        val r = listOf(MockResult(20_000, "celi-06-l1", ExamPart.READING, 33.5, 49))
        assertEquals(r, MockMarks.parse(MockMarks.serialize(r)))
        assertTrue(MockMarks.parse("x,y\n1,l,NOPE,1,2").isEmpty())
        assertTrue("mocks.txt" in BackupCodec.SIDE_FILES)
    }

    @Test
    fun theEstimateTakesTheLatestMarkAndTheOwnOralScore() {
        val results = listOf(
            MockResult(1, "a", ExamPart.READING, 10.0, 49),
            MockResult(9, "b", ExamPart.READING, 49.0, 49),
            MockResult(9, "b", ExamPart.WRITING, 30.0, 40),
            MockResult(9, "c", ExamPart.LANGUAGE, 21.0, 42),
            MockResult(9, "d", ExamPart.LISTENING, 20.0, 40),
        )
        val r = ExamReadiness.fromPapers(results, 45, emptyList(), emptySet(), 10)
        assertEquals(40 + 30 + 10 + 20, r.written)
        assertEquals(145, r.overall)
        assertNull(ExamReadiness.fromPapers(results.take(2), null, emptyList(), emptySet(), 10).overall)
    }

    @Test
    fun onlyAFullRehearsalCountsAsTheOral() {
        val scores = mapOf("lessico" to 4, "grammatica" to 4, "sociolinguistica" to 4, "fonetica" to 4)
        val single = SavedOral("1", "Descrivi una foto", scores, 5)
        assertNull(OralLog.rehearsalPoints(listOf(single)))
        assertEquals(48, OralLog.rehearsalPoints(listOf(single, SavedOral("2", OralLog.REHEARSAL + "Prova 1", scores, 3))))
    }

    @Test
    fun theOralSuggestsThePaperNotYetRehearsedThenTheOldest() {
        val titles = listOf("Prova 1", "Prova 2", "Prova 3")
        fun done(n: Int, at: Long) = SavedOral("$n-$at", OralLog.REHEARSAL + "Prova $n", mapOf("lessico" to 3), at)
        assertEquals("Prova 1", OralLog.nextPaper(titles, emptyList()))
        assertEquals("Prova 2", OralLog.nextPaper(titles, listOf(done(3, 9), done(1, 5))))
        // The second go at Prova 1 is what counts, so Prova 3 is the oldest.
        assertEquals("Prova 3", OralLog.nextPaper(titles, listOf(done(1, 20), done(2, 12), done(3, 9), done(1, 5))))
        assertNull(OralLog.nextPaper(emptyList(), emptyList()))
    }

    @Test
    fun grammarCardsFindOtherSentencesOnTheirRule() {
        val units = File(assets, "course/units").listFiles { f -> f.name.matches(Regex("(a1|a2|b1|b2|c1|cg)-\\d+\\.json")) }!!
            .map { ContentParser.parseUnit(it.readText()) }
        val sizes = units.flatMap { u ->
            u.grammarTips.filter { it.challenge != null }.map { tip ->
                val pool = FreshChallenge.pool(u, tip)
                val asked = (0..pool.size).map { FreshChallenge.pick(tip, pool, it) }
                assertEquals("The first question is the card's own", tip.challenge, asked.first())
                asked.toSet().size
            }
        }
        assertTrue("Most grammar cards should have a second sentence", sizes.count { it > 1 } > sizes.size / 2)
    }

    @Test
    fun aTextNobodyScoredLeavesItsPartOpen() {
        val paper = unit("celi-06").lessons[0]
        val shares = paper.exercises.indices.associateWith { if (MockMarks.worth(paper.exercises[it])?.first == ExamPart.WRITING) MockMarks.NOT_SCORED else 1.0 }
        assertEquals(setOf(ExamPart.READING), MockMarks.mark(paper, 1L, shares).map { it.part }.toSet())
    }

    @Test
    fun writingIsMarkedOnTheFourScalesOrNotAtAll() {
        val all = mapOf("lessico" to 5, "grammatica" to 5, "adeguatezza" to 5, "coerenza" to 5)
        assertEquals(20.0, WritingMarks.points(all, "Prova B.2.", 90, 80)!!, 1e-9)
        assertNull(WritingMarks.points(all - "coerenza", "Prova B.2.", 90, 80))
        // A letter in the wrong register loses more than one with weak grammar.
        assertEquals(15.2, WritingMarks.points(all + ("adeguatezza" to 1), "Prova B.2.", 90, 80)!!, 1e-9)
        assertEquals(16.8, WritingMarks.points(all + ("grammatica" to 1), "Prova B.2.", 90, 80)!!, 1e-9)
        assertEquals(16.0, WritingMarks.points(all + ("grammatica" to 1), "B.1 – Scegli", 130, 120)!!, 1e-9)
        // Too short to cover the task.
        assertEquals(17.0, WritingMarks.points(all, "Prova B.1.", 60, 120)!!, 1e-9)
    }
}
