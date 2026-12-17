package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ConnectorDrill
import com.gleaped.italianlearning.domain.practice.ConnectorQuestion
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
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
    fun roundsPreferTheLevel() {
        val round = ConnectorDrill.round(gaps, "A2", Random(2))
        assertEquals(ConnectorDrill.ROUND, round.size)
        val a2 = gaps.count { it.level == "A1" || it.level == "A2" }
        assertEquals(minOf(a2, 10), round.count { it.gap.level == "A1" || it.gap.level == "A2" })
    }
}
