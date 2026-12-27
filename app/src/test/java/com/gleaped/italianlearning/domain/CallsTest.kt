package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.conversation.CallEngine
import java.io.File
import java.time.ZonedDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallsTest {
    private val calls = CallEngine.parse(File("src/main/assets/practice/calls.txt").readText())

    /** What the caller answers to [said] at the given turn. */
    private fun answer(id: String, turn: Int, said: String): String {
        val e = CallEngine(calls.first { it.id == id })
        repeat(turn) { e.goOn() }
        return e.respond(listOf(said)).lines.first()
    }

    @Test
    fun everyCallIsWhole() {
        assertTrue(calls.size >= 13)
        assertEquals(calls.size, calls.map { it.id }.toSet().size)
        val men = calls.count { it.callerIsMan }
        assertTrue("$men men of ${calls.size}", kotlin.math.abs(2 * men - calls.size) <= 1)
        calls.forEach { c ->
            assertEquals(c.id, 4, c.turns.size)
            assertEquals(c.id, 3, c.notes.size)
            c.notes.forEach { n -> assertEquals(n.question, 3, (n.wrong + n.right).toSet().size) }
            c.turns.forEach { t -> assertTrue(t.line, t.otherwise.isNotBlank() && t.answers.none { '>' in it.second }) }
        }
    }

    @Test
    fun theAnswerDependsOnWhatWasSaid() {
        val yes = "Che bello, sono contento!"
        listOf("sì certo vengo", "volentieri, grazie", "certo, non vedo l'ora", "non c'è problema, vengo").forEach { assertEquals(it, yes, answer("luca", 1, it)) }
        val no = "Oh no! Allora passa almeno per la torta, alle dieci!"
        listOf("no, mi dispiace", "purtroppo non posso", "sabato non vengo", "sabato lavoro").forEach { assertEquals(it, no, answer("luca", 1, it)) }
        assertTrue(answer("invito", 3, "porto un'insalata di riso").startsWith("Buonissimo"))
        assertTrue(answer("banca", 2, "non do il codice a nessuno").startsWith("Guardi"))
        assertTrue(answer("vinto", 2, "piazza San Marco").startsWith("Esatto"))
        assertTrue(answer("agenzia", 1, "no, non è un problema").startsWith("Ottimo"))
        assertTrue(answer("agenzia", 1, "non è un problema").startsWith("Ottimo"))
        assertTrue(answer("nino", 2, "in giardino, per favore").startsWith("Bella idea"))
        assertTrue(answer("giornalista", 1, "perché mia moglie è italiana").startsWith("Ah, il cuore"))
        assertTrue(answer("direttore", 3, "Due lingue, una vita").startsWith("Mi piace"))
    }

    @Test
    fun aCallEndsAndCanBeHeardAgain() {
        calls.forEach { c ->
            val e = CallEngine(c)
            assertEquals(c.turns[0].line, e.opening)
            assertEquals(listOf(c.turns[0].line), e.respond(listOf("può ripetere?")).lines)
            assertTrue(e.respond(listOf("come si dice umbrella?")).aside)
            repeat(3) { assertFalse(e.respond(listOf("va bene")).over) }
            val last = e.respond(listOf("va bene"))
            assertTrue(last.over)
            assertEquals(c.bye, last.lines.last())
        }
    }

    @Test
    fun aSurpriseComesByDay() {
        listOf("2026-12-27T07:00+01:00", "2026-12-27T14:00+01:00", "2026-12-27T19:30+01:00", "2026-12-27T23:50+01:00").map(ZonedDateTime::parse).forEach { now ->
            repeat(50) { i ->
                val at = CallEngine.surprise(now, Random(i))
                assertTrue("$now $at", at >= now.plusMinutes(30) && at.hour in 10..19 && at < now.plusDays(2))
            }
        }
    }
}
