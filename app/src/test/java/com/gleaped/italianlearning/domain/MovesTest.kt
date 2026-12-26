package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.MoveFit
import com.gleaped.italianlearning.domain.practice.MoveKind
import com.gleaped.italianlearning.domain.practice.Moves
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovesTest {
    private val text = File("src/main/assets/practice/moves.txt").readText()
    private val lines = Moves.parse(text)

    private fun fit(kind: MoveKind, said: String) = Moves.check(said, lines.first { it.kind == kind })

    @Test
    fun everyLineIsWhole() {
        assertEquals(text.lines().count { it.isNotBlank() && !it.startsWith("#") }, lines.size)
        assertEquals(lines.size, lines.map { it.id }.toSet().size)
        assertEquals(MoveKind.entries.toSet(), lines.map { it.kind }.toSet())
        lines.forEach { l ->
            assertEquals(l.id, 2, l.models.size)
            l.models.forEach { assertEquals("${l.id}: $it", MoveFit.FITS, Moves.check(it, l).fit) }
        }
    }

    @Test
    fun movesInAnybodysWords() {
        val good = listOf(
            MoveKind.AGREE to "sì hai ragione anche a casa mia fa caldo",
            MoveKind.AGREE to "sono d'accordo con te non si dorme",
            MoveKind.DISAGREE to "non sono d'accordo perché c'è poca luce",
            MoveKind.DISAGREE to "capisco quello che dici però io odio il freddo",
            MoveKind.DISAGREE to "secondo me invece è l'estate",
            MoveKind.TIME to "mmm fammi pensare un momento",
            MoveKind.TIME to "bella domanda",
            MoveKind.CLARIFY to "scusa non ho capito",
            MoveKind.CLARIFY to "che cosa vuol dire solita ora",
            MoveKind.CHECK to "ok quindi il treno parte alle nove",
            MoveKind.CHECK to "allora devo prendere quello delle nove",
            MoveKind.DECLINE to "mi dispiace ma stasera devo studiare",
            MoveKind.DECLINE to "volentieri un altro giorno ma oggi sono stanca",
            MoveKind.BREAK to "scusa posso fare una domanda",
            MoveKind.CHANGE to "a proposito hai visto il film ieri",
            MoveKind.CLOSE to "scusami devo andare ci vediamo domani",
            MoveKind.KEEP to "davvero e chi era",
        )
        val missed = good.filter { (k, said) -> fit(k, said).fit != MoveFit.FITS }
        assertTrue(missed.joinToString("\n"), missed.isEmpty())
    }

    @Test
    fun aSetPhraseAloneAndAnotherMove() {
        assertEquals(MoveFit.BARE, fit(MoveKind.DISAGREE, "non sono d'accordo").fit)
        assertEquals(MoveFit.BARE, fit(MoveKind.AGREE, "hai ragione").fit)
        assertEquals(MoveFit.UNSURE to MoveKind.DISAGREE, fit(MoveKind.AGREE, "non sono d'accordo con te").let { it.fit to it.other })
        assertEquals(MoveKind.CLOSE, fit(MoveKind.AGREE, "devo andare a casa").other)
        assertEquals(MoveFit.UNSURE, fit(MoveKind.DECLINE, "sì vengo").fit)
    }

    @Test
    fun aRoundMixesTheMoves() {
        repeat(20) { seed ->
            val round = Moves.round(lines, emptyMap(), 0, "B1", Random(seed))
            assertEquals(Moves.ROUND, round.size)
            assertEquals(Moves.ROUND, round.map { it.kind }.toSet().size)
            assertTrue(round.all { it.level == "B1" })
        }
    }
}
