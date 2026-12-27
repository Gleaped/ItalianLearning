package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.conversation.Heard
import com.gleaped.italianlearning.domain.conversation.Retelling
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetellingTest {
    private val raw = File("src/main/assets/practice/messages.txt").readText()
    private val all = Retelling.parse(raw)

    @Test
    fun everyMessageIsWhole() {
        assertEquals(raw.lines().count { it.startsWith("=") }, all.size)
        assertEquals(all.size, all.count { it.senderIsMan } * 2)
        all.forEach { m ->
            assertTrue(m.id, m.sentences.size >= 4 && m.told.size >= 4 && m.model.size >= 2)
            // Everything asked for was said.
            val heard = m.sentences.flatMap { Heard.of(it).tokens }
            m.told.forEach { assertTrue("${m.id}: ${it.point.label}", it.point.isIn(heard)) }
        }
    }

    @Test
    fun theModelSaysItAll() {
        all.forEach { m ->
            val r = Retelling(m)
            val reply = r.respond(listOf(m.model.joinToString(" ")))
            assertTrue("${m.id}: still ${reply.lines}", reply.over)
            assertEquals(m.id, emptyList<Any>(), reply.slips)
            assertEquals(m.told.size, r.alone)
        }
    }

    @Test
    fun oneSentenceIsNotTheWholeMessage() {
        // Whoever has told one thing is asked for the others.
        all.forEach { m -> m.model.forEach { assertFalse("${m.id}: $it", Retelling(m).respond(listOf(it)).over) } }
    }

    @Test
    fun whatIsMissingIsAskedFor() {
        val m = all.first { it.id == "giulia-treno" }
        val r = Retelling(m)
        assertEquals("E a che ora arriva?", r.respond(listOf("ha perso il treno e porta una torta")).lines.single())
        val copied = r.respond(listOf("arrivo tardi alle nove"))
        assertEquals("arriva tardi", copied.slips.single().better)
        assertEquals("Ma noi che facciamo, l'aspettiamo?", copied.lines.single())
        assertTrue(r.respond(listOf("bello")).aside)
        assertTrue("cominciate" in r.help().shown!!)
        assertTrue(r.help().over)
        assertEquals(3, r.alone)
    }
}
