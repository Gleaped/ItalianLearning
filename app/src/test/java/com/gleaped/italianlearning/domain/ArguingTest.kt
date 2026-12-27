package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.conversation.ArgueMove
import com.gleaped.italianlearning.domain.conversation.ArgueMove.CONCESSION
import com.gleaped.italianlearning.domain.conversation.ArgueMove.EXAMPLE
import com.gleaped.italianlearning.domain.conversation.ArgueMove.PROPOSAL
import com.gleaped.italianlearning.domain.conversation.ArgueMove.REASON
import com.gleaped.italianlearning.domain.conversation.ArguingEngine
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArguingTest {
    private val all = ArguingEngine.parse(File("src/main/assets/practice/opinions.txt").readText())
    private fun engine(id: String) = ArguingEngine(all.first { it.id == id }, random = Random(1))

    @Test
    fun everyOpinionIsWhole() {
        assertEquals(16, all.size)
        assertEquals(16, all.map { it.id }.toSet().size)
        assertEquals(8, all.count { it.partnerIsMan })
        all.forEach {
            assertTrue(it.id, it.rebuttals.size >= 3)
            assertEquals(it.id, 2, it.models.size)
        }
    }

    @Test
    fun theMovesAreHeard() {
        fun check(text: String, vararg moves: ArgueMove) = assertEquals(text, moves.toSet(), ArguingEngine.moves(text))
        check("Non sono d'accordo perché al mare mi rilasso", REASON)
        check("Per esempio io vado al mare a giugno", EXAMPLE)
        check("Mio fratello lavora da casa e sta benissimo", EXAMPLE)
        check("Hai ragione, però a giugno non c'è nessuno", CONCESSION)
        check("Sì, costa molto, ma è bello", CONCESSION)
        check("Lo farei anche se costa molto", CONCESSION)
        check("Si potrebbe fare un permesso per gli anziani", PROPOSAL)
        check("Hai ragione", )
        check("Ma non è vero", )
        check("Perché dici così?", )
        check("È vero che è caro, ma visto che lo uso ogni giorno, per esempio per andare al lavoro, basterebbe pagarlo a rate", REASON, EXAMPLE, CONCESSION, PROPOSAL)
    }

    @Test
    fun theModelsArgue() {
        all.forEach { o -> assertTrue(o.id + " " + o.models.map { ArguingEngine.moves(it) }, o.models.flatMap { ArguingEngine.moves(it) }.toSet().size >= 1) }
        assertTrue(all.flatMap { it.models }.flatMap { ArguingEngine.moves(it) }.toSet().size == 4)
    }

    @Test
    fun anArgumentGetsItsAnswerAndThenTheNextPush() {
        val e = engine("mare")
        val first = e.respond(listOf("Non sono d'accordo perché al mare posso nuotare"))
        assertEquals(setOf(REASON), first.made)
        assertEquals("Sì, l'acqua. Ma dopo dieci minuti ho freddo ed esco!", first.lines[0])
        assertEquals("Fammi un esempio.", first.lines[1])
        val second = e.respond(listOf("Per esempio l'anno scorso ho nuotato ogni giorno"))
        assertEquals(e.opinion.bait, second.lines.last())
        val third = e.respond(listOf("È vero, ma la mattina è vuoto"))
        assertEquals("E allora tu che cosa proponi?", third.lines.last())
        val last = e.respond(listOf("Possiamo andare insieme domenica"))
        assertTrue(last.over)
        assertEquals(listOf(e.opinion.ending), last.lines)
    }

    @Test
    fun givingInIsTooEasyAndTheTalkAlwaysEnds() {
        val e = engine("auto")
        assertEquals(listOf(ArguingEngine.TOO_EASY), e.respond(listOf("Sì, hai ragione")).lines)
        assertEquals(listOf(ArguingEngine.MORE), e.respond(listOf("No, mai")).lines)
        assertTrue(e.respond(listOf("Puoi ripetere?")).slow)
        var over = false
        var turns = 0
        while (!over && turns < 20) {
            over = e.respond(listOf("Secondo me questa cosa non va mica tanto")).over
            turns++
        }
        assertTrue(over)
        assertFalse(turns > 8)
    }

    @Test
    fun noLineIsSaidTwiceInARow() {
        all.forEach { o ->
            val e = ArguingEngine(o, random = Random(3))
            var before = emptyList<String>()
            repeat(6) {
                val r = e.respond(listOf("A me questa idea non piace proprio per niente"))
                assertFalse(o.id, r.lines == before)
                before = r.lines
            }
        }
    }
}
