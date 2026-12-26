package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.Rapid
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RapidTest {
    private val patterns = Rapid.parse(File("src/main/assets/practice/rapid.txt").readText())

    private fun ok(pattern: String, cue: String, said: String) =
        Rapid.check(listOf(said), patterns.first { it.id == pattern }.lines.first { it.cue == cue }).second

    @Test
    fun everyPatternIsWhole() {
        assertEquals(patterns.size, patterns.map { it.id }.toSet().size)
        patterns.forEach { p ->
            assertEquals(p.id, 8, p.lines.size)
            p.lines.forEach { l ->
                // Repeating what was said must never count, and every answer must.
                assertFalse("${p.id}: ${l.cue}", Rapid.check(listOf(l.cue), l).second)
                l.answers.forEach { assertTrue("${p.id}: $it", Rapid.check(listOf(it), l).second) }
            }
        }
        assertEquals(setOf("A2", "B1", "B2", "C1"), patterns.map { it.level }.toSet())
    }

    @Test
    fun asPeopleAnswerAloud() {
        assertTrue(ok("ieri", "Oggi vado al mercato.", "sono andata al mercato"))
        assertTrue(ok("ieri", "Oggi mangio a casa.", "allora ieri ho mangiato a casa"))
        assertTrue(ok("lo", "Compri il pane?", "lo compro"))
        assertTrue(ok("penso", "Marco è stanco.", "penso che sia stanco"))
        assertTrue(ok("noi", "Io esco stasera.", "usciamo stasera"))
        assertFalse(ok("penso", "Marco è stanco.", "penso che marco è stanco"))
        assertFalse(ok("ho", "Hai visto Marta?", "sì l'ho visto"))
        assertFalse(ok("ieri", "Oggi vado al mercato.", "ieri ho andato al mercato"))
        assertFalse(ok("se", "Non ho tempo, quindi non vengo.", "se avrei tempo verrei"))
    }

    @Test
    fun theNextPatternIsAtTheLevelAndThenTheOneDue() {
        assertEquals("B1", Rapid.next(patterns, emptyMap(), 0, "B1", Random(1))!!.level)
        val memory = patterns.associate { it.id to ItemMemory(1, 10, 0) } + ("mai" to ItemMemory(0, 5, 1))
        assertEquals("mai", Rapid.next(patterns, memory, 6, "B1", Random(1))!!.id)
    }
}
