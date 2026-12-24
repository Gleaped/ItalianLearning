package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.ReactionFit
import com.gleaped.italianlearning.domain.practice.ReactionKind
import com.gleaped.italianlearning.domain.practice.Reactions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ReactionsTest {
    private val text = File("src/main/assets/practice/reactions.txt").readText()
    private val lines = Reactions.parse(text)
    private fun fit(id: String, said: String) = Reactions.check(said, lines.first { it.id == id }).fit

    @Test
    fun everyLineIsReadAndEveryKindHasSome() {
        assertEquals(text.lines().count { it.isNotBlank() && !it.startsWith("#") }, lines.size)
        assertEquals(lines.size, lines.map { it.id }.distinct().size)
        assertEquals(ReactionKind.entries.toSet(), lines.map { it.kind }.toSet())
        assertTrue(lines.all { it.models.size == 2 && it.level in setOf("A2", "B1", "B2", "C1") })
    }

    @Test
    fun everyModelReactionCounts() {
        for (n in lines) for (m in n.models) {
            val ok = Reactions.check(m, n).fit
            assertTrue("${n.id}: $m is $ok", ok == ReactionFit.FITS)
        }
    }

    @Test
    fun theChoicesHaveOneRightAnswer() {
        for (n in lines) for (seed in 1..20) {
            val c = Reactions.choices(n, lines, Random(seed))
            assertEquals("${n.id}: $c", 3, c.distinct().size)
            assertEquals("${n.id}: $c", 1, c.count { Reactions.check(it, n).fit != ReactionFit.CLASHES })
        }
    }

    @Test
    fun reactionsInAnybodysWords() {
        assertEquals(ReactionFit.FITS, fit("good04", "bravissima sono contento per te"))
        assertEquals(ReactionFit.FITS, fit("bad05", "no che brutta cosa mi dispiace molto"))
        assertEquals(ReactionFit.FITS, fit("sorry01", "ma figurati non c'è problema"))
        assertEquals(ReactionFit.FITS, fit("luck01", "buona fortuna"))
        assertEquals(ReactionFit.FITS, fit("luck06", "vedrai che non senti niente"))
        assertEquals(ReactionFit.OPEN, fit("bad01", "ma dai davvero"))
        assertEquals(ReactionFit.UNSURE, fit("bad01", "hai provato a chiamare il tuo numero"))
        assertEquals(ReactionFit.UNSURE, fit("good01", "non sono contento"))
    }

    @Test
    fun reactionsThatSoundWrong() {
        assertEquals(ReactionFit.CLASHES, fit("bad05", "complimenti"))
        assertEquals(ReactionFit.CLASHES, fit("grief01", "che peccato"))
        assertEquals(ReactionFit.CLASHES, fit("hard03", "condoglianze"))
        // Prego answers grazie, not scusa; mi dispiace is not the answer to an apology.
        assertEquals(ReactionFit.CLASHES, fit("sorry01", "prego"))
        assertEquals(ReactionFit.CLASHES, fit("sorry01", "mi dispiace"))
    }

    @Test
    fun anyReadingOfTheMicrophoneCounts() {
        val news = lines.first { it.id == "relief01" }
        val (heard, result) = Reactions.check(listOf("meno mare", "meno male"), news)
        assertEquals("meno male", heard)
        assertEquals(ReactionFit.FITS, result.fit)
    }

    @Test
    fun missedLinesComeBackFirst() {
        val memory = mapOf("odd07" to ItemMemory(0, 10, 1))
        val round = Reactions.round(lines, Random(3), memory = memory, today = 10, level = "A2")
        assertEquals(Reactions.ROUND, round.size)
        assertTrue(round.any { it.id == "odd07" })
        assertTrue(round.filter { it.id != "odd07" }.all { it.level == "A2" })
    }
}
