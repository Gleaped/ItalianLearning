package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.conversation.CompanyEngine
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyTest {
    private val raw = File("src/main/assets/practice/company.txt").readText()
    private val all = CompanyEngine.parse(raw)

    @Test
    fun everySceneIsWhole() {
        assertEquals(raw.lines().count { it.startsWith("=") }, all.size)
        all.forEach { c ->
            assertEquals(c.id, 4, c.rounds.size)
            assertEquals(c.id, 1, c.rounds.count { it.cutIn != null })
            assertEquals(c.id, 3, c.notes.size)
            c.notes.forEach { assertEquals(it.question, 3, (it.wrong + it.right).toSet().size) }
            c.rounds.forEach { r ->
                assertTrue("${c.id}: ${r.lines}", r.lines.size >= 2)
                assertTrue(c.id, r.otherwise.isNotBlank() && r.answers.isNotEmpty() && r.answers.none { '>' in it.second })
            }
            // Both have something to say.
            val said = c.rounds.flatMap { it.lines }
            assertTrue(c.id, said.count { it.man } >= 4 && said.count { !it.man } >= 4)
        }
        val asking = all.flatMap { it.rounds }
        assertTrue("${asking.count { it.man }} of ${asking.size} by men", asking.count { it.man } * 10 in asking.size * 3..asking.size * 7)
    }

    @Test
    fun theModelBreaksIn() {
        all.forEach { c ->
            val e = CompanyEngine(c)
            while (e.round?.cutIn == null) assertFalse(e.goOn().over)
            val reply = e.respond(listOf(e.round!!.cutIn!!.model))
            assertTrue("${c.id}: ${reply.lines}", reply.brokeIn && !reply.aside)
        }
    }

    @Test
    fun whoSaysSomethingElseGetsASecondTry() {
        val c = all.first { it.id == "vacanze" }
        val e = CompanyEngine(c)
        e.respond(listOf("io preferisco il mare"))
        assertTrue(e.respond(listOf("vengo anch'io")).aside)
        assertTrue(e.respond(listOf("i treni non partono, c'è uno sciopero")).brokeIn)
        val other = CompanyEngine(c)
        other.goOn()
        assertEquals(c.rounds[1].cutIn!!.model, other.goOn().shown)
        assertTrue(other.round!!.lines.first().line.startsWith("Allora partiamo il due"))
    }

    @Test
    fun theOtherOneMayAnswer() {
        val e = CompanyEngine(all.first { it.id == "pizza" })
        val reply = e.respond(listOf("Mi piacerebbe un ristorante giapponese")).lines.first()
        assertEquals("Bella idea, finalmente qualcosa di diverso.", reply.line)
        assertFalse(reply.man)
        while (e.round != null) e.goOn()
        assertTrue(e.respond(listOf("ciao")).over)
    }
}
