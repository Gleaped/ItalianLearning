package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.domain.practice.Dictogloss
import com.gleaped.italianlearning.domain.practice.GlossText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictoglossTest {
    private fun unit(id: String, level: String, passage: String) = CourseUnit(
        id = id, level = level, title = id, objective = "", grammarFocus = "", remedialUnitIds = emptyList(),
        lessons = listOf(Lesson("$id-l1", "Lettura", 5, listOf(Reading(passage = passage, questions = emptyList())))),
        vocabulary = emptyList(),
    )

    private val passage = "La mattina Marta prende un caffè al bar sotto casa. Poi va in ufficio in bicicletta, anche quando piove. " +
        "Il lavoro comincia alle nove e finisce alle cinque. La sera cucina qualcosa di semplice e guarda un film. Dorme presto."

    @Test
    fun levelsComeFromTheUnitOrItsId() {
        assertEquals("B1", Dictogloss.levelOf(unit("b1-02", "B1", "")))
        assertEquals("A2", Dictogloss.levelOf(unit("lib-r-a2-03", "LET", "")))
        assertEquals("B2", Dictogloss.levelOf(unit("celi-02", "CELI3", "")))
        assertNull(Dictogloss.levelOf(unit("asc-01", "ASC", "")))
    }

    @Test
    fun chunksStayWithinTheWordLimits() {
        val chunks = Dictogloss.chunks(passage)
        assertTrue(chunks.isNotEmpty())
        chunks.forEach { c ->
            val n = c.joinToString(" ").split(" ").size
            assertTrue("$n words", n in Dictogloss.MIN_WORDS..Dictogloss.MAX_WORDS)
        }
        assertEquals("La mattina Marta prende un caffè al bar sotto casa.", chunks[0][0])
    }

    @Test
    fun textsAreFilteredByLevelAndPickedByDay() {
        val units = listOf(unit("lib-r-b1-01", "LET", passage), unit("a2-01", "A2", passage))
        val b1 = Dictogloss.texts(units, "B1")
        assertTrue(b1.isNotEmpty())
        assertTrue(b1.all { it.id.startsWith("lib-r-b1-01") })
        assertEquals(Dictogloss.pick(b1, 10, 0), Dictogloss.pick(b1, 10, b1.size))
    }

    @Test
    fun recallIsScoredOnMeaningWords() {
        val text = GlossText("x", "B1", "T", listOf("Marta prende un caffè al bar sotto casa."))
        val r = Dictogloss.score("marta prende caffe al bar", text)
        // Key words: Marta, prende, caffè, bar, sotto, casa.
        assertEquals(6, r.keyTotal)
        assertEquals(4, r.keyCaught)
        assertEquals(66, r.percent)
        assertEquals(8, r.words.size)
    }
}
