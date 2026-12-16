package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Level
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.content.VocabItem
import com.gleaped.italianlearning.domain.coverage.CoverageBand
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextCoverageTest {
    @Test
    fun tokensIgnoreCaseAccentsAndSplitElisions() {
        assertEquals(listOf("dell", "acqua", "e", "citta"), TextCoverage.tokens("Dell'acqua è Città"))

    }

    @Test
    fun coverageCountsKnownShare() {
        val known = setOf("io", "mangio", "la", "pizza")
        val c = TextCoverage.coverage("Io mangio la pizza margherita.", known)
        assertEquals(4, c.known)
        assertEquals(5, c.total)
        assertEquals(80, c.percent)
        assertEquals(CoverageBand.HARD, c.band)
    }

    @Test
    fun bandsFollowThe95And98Rules() {
        assertEquals(CoverageBand.COMFORTABLE, com.gleaped.italianlearning.domain.coverage.Coverage(98, 100).band)
        assertEquals(CoverageBand.RIGHT, com.gleaped.italianlearning.domain.coverage.Coverage(96, 100).band)
        assertEquals(CoverageBand.STRETCH, com.gleaped.italianlearning.domain.coverage.Coverage(92, 100).band)
        assertEquals(CoverageBand.HARD, com.gleaped.italianlearning.domain.coverage.Coverage(80, 100).band)
        assertEquals(CoverageBand.COMFORTABLE, com.gleaped.italianlearning.domain.coverage.Coverage(0, 0).band)
    }

    private fun unit(id: String, level: String, lessonId: String, passage: String, vocab: List<VocabItem> = emptyList()) =
        CourseUnit(
            id = id, level = level, title = id, objective = "", grammarFocus = "", remedialUnitIds = emptyList(),
            lessons = listOf(Lesson(lessonId, lessonId, 5, listOf(Reading(passage = passage)))),
            vocabulary = vocab,
        )

    @Test
    fun knownWordsCoverFoundationAndFinishedLessonsOnly() {
        val course = Course(levels = listOf(Level("A1", "A1", foundation = true), Level("B1", "B1")))
        val units = mapOf(
            "a1-01" to unit("a1-01", "A1", "a1-01-l1", "ciao amico"),
            "b1-01" to unit("b1-01", "B1", "b1-01-l1", "viaggiare lontano", listOf(VocabItem("la valigia", "bag"))),
            "b1-02" to unit("b1-02", "B1", "b1-02-l1", "mai visto"),
        )
        val known = TextCoverage.knownWords(course, units, setOf("b1-01-l1"))
        assertTrue("ciao" in known)
        assertTrue("viaggiare" in known)
        assertTrue("valigia" in known)
        assertFalse("visto" in known)
    }

    @Test
    fun passageOfJoinsReadingText() {
        val lesson = Lesson("l", "l", 5, listOf(Reading(passage = "uno due"), Reading(passage = "tre")))
        assertEquals("uno due\ntre", TextCoverage.passageOf(lesson))
    }

    @Test
    fun commonWordsCountAsKnownWithinTheRankLimit() {
        val known = com.gleaped.italianlearning.domain.coverage.KnownWords(
            forms = setOf("casa"),
            ranks = mapOf("gatto" to 900, "elefante" to 5000),
            rankLimit = 1500,
        )
        val c = TextCoverage.coverage("casa gatto elefante", known)
        assertEquals(2, c.known)
        assertEquals(3, c.total)
    }

    @Test
    fun rankLimitFollowsTheHighestLevelStarted() {
        val none = emptyMap<String, CourseUnit>()
        assertEquals(1500, TextCoverage.rankLimit(none, emptySet()))
        val b1 = mapOf("b1" to unit("b1", "B1", "b1-l1", "x"))
        assertEquals(1500, TextCoverage.rankLimit(b1, setOf("b1-l1")))
        val b2 = mapOf("b2" to unit("b2", "B2", "b2-l1", "x"))
        assertEquals(3000, TextCoverage.rankLimit(b2, setOf("b2-l1")))
        assertEquals(1500, TextCoverage.rankLimit(b2, emptySet()))
    }
}
