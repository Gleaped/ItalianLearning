package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ConnectorDrill
import com.gleaped.italianlearning.domain.practice.ConnectorQuestion
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.grading.Verdict
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectorsTest {
    private val gaps = ConnectorDrill.parse(File("src/main/assets/practice/connectors.json").readText())

    @Test
    fun bankIsWellFormed() {
        assertTrue(gaps.size >= 55)
        assertEquals(gaps.size, gaps.map { it.id }.toSet().size)
        gaps.forEach { g ->
            val blanks = g.s.split("___").size - 1
            assertEquals(g.s, blanks, g.answer.split('|').size)
            assertTrue(g.s, g.wrong.size == 3 && g.answer !in g.wrong && g.wrong.all { it.split('|').size == blanks })
            assertTrue(g.why.isNotBlank())
        }
    }

    @Test
    fun questionsAndModels() {
        val g = gaps.first { it.s.startsWith("___ piovesse") }
        val q = ConnectorDrill.question(g, Random(1))
        assertEquals(4, q.options.size)
        assertTrue(g.answer in q.options)
        assertEquals("Sebbene piovesse, siamo usciti lo stesso.", q.model)
        val two = gaps.first { it.answer == "né|né" }
        assertEquals("né … né", ConnectorQuestion.label(two.answer))
        assertEquals("Non mi piacciono né il tè né il caffè.", ConnectorQuestion.fill(two.s, two.answer))
    }

    @Test
    fun aKnownWordIsWrittenWithItsFirstLetters() {
        val g = gaps.first { it.answer == "Siccome" }
        assertNull(ConnectorDrill.cue(g, null))
        assertNull(ConnectorDrill.cue(g, ItemMemory(1, 0, 0)))
        assertEquals("si…", ConnectorDrill.cue(g, ItemMemory(2, 0, 0)))
        assertNull("a pair is picked", ConnectorDrill.cue(gaps.first { it.answer == "né|né" }, ItemMemory(4, 0, 0)))
        assertEquals(Verdict.CORRECT, ConnectorDrill.grade("siccome", g).verdict)
        assertEquals(Verdict.WRONG, ConnectorDrill.grade("sicuro", g).verdict)
        val perche = gaps.first { it.answer == "perché" }
        assertEquals(Verdict.ALMOST, ConnectorDrill.grade("perche", perche).verdict)
    }

    @Test
    fun roundsPreferTheLevel() {
        val round = ConnectorDrill.round(gaps, "A2", Random(2))
        assertEquals(ConnectorDrill.ROUND, round.size)
        val a2 = gaps.count { it.level == "A1" || it.level == "A2" }
        assertEquals(minOf(a2, 10), round.count { it.gap.level == "A1" || it.gap.level == "A2" })
    }

    @Test
    fun wordFamiliesAreWellFormed() {
        val families = ConnectorDrill.parse(File("src/main/assets/practice/families.json").readText())
        assertTrue(families.size >= 130)
        assertEquals(families.size, families.map { it.id }.toSet().size)
        families.forEach { g ->
            assertEquals(g.s, 1, g.s.split("___").size - 1)
            assertTrue(g.s, g.wrong.toSet().size == 3 && g.answer !in g.wrong && g.en.isNotBlank() && g.why.isNotBlank())
        }
    }

    @Test
    fun collocationBankIsWellFormedAndUnambiguous() {
        val coll = ConnectorDrill.parse(File("src/main/assets/practice/collocations.json").readText())
        assertTrue(coll.size >= 200)
        assertEquals(coll.size, coll.map { it.s to it.en }.toSet().size)
        // "___ ragione" can be avere or dare: only the English says which.
        coll.forEach { assertTrue(it.s, it.en.isNotBlank()) }
        coll.forEach { g ->
            assertEquals(g.s, 1, g.s.split("___").size - 1)
            assertTrue(g.s, g.wrong.size == 3 && g.answer !in g.wrong)
        }
        assertEquals("Fare una passeggiata", ConnectorDrill.question(coll.first { it.s == "___ una passeggiata" }).model)
    }

    @Test
    fun anotherWordWithTheSameBeginningAndMeaningIsRight() {
        fun gap(answer: String) = gaps.first { it.answer == answer }
        assertEquals(Verdict.CORRECT, ConnectorDrill.grade("pertanto", gap("perciò")).verdict)
        assertEquals(Verdict.CORRECT, ConnectorDrill.grade("a condizione che", gap("a patto che")).verdict)
        assertEquals(Verdict.CORRECT, ConnectorDrill.grade("dal momento che", gap("dato che")).verdict)
        assertEquals(Verdict.WRONG, ConnectorDrill.grade("però", gap("perciò")).verdict)
    }
}
