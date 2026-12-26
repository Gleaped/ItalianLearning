package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DescribingTest {
    private val words = DescribingEngine.parse(File("src/main/assets/practice/describe.txt").readText())
    private val byWord = words.associateBy { it.word }

    private fun DescribeWord.told(vararg said: String): List<DescribeReply> = DescribingEngine(this, random = Random(1)).let { e -> said.map { e.respond(listOf(it)) } }

    @Test
    fun everyLineIsWhole() {
        val rows = File("src/main/assets/practice/describe.txt").readLines().count { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(rows, words.size)
        assertEquals(words.size, byWord.size)
        words.forEach { w ->
            assertTrue(w.word, w.clues.size == 2 && w.clues.all { it.isNotEmpty() } && w.near.endsWith("?") && w.model.endsWith("."))
        }
        // One word must not count twice.
        val twice = words.flatMap { w -> w.clues[0].filter { a -> w.clues[1].any { b -> a.startsWith(b) || b.startsWith(a) } }.map { "${w.word}: $it" } }
        assertEquals(emptyList<String>(), twice)
        // As many for the woman as for the man, at every level.
        words.groupBy { it.level }.forEach { (level, all) -> assertTrue(level, kotlin.math.abs(all.count { it.toMan } * 2 - all.size) <= 1) }
    }

    /** The app's own description must lead to the word, and must not contain it. */
    @Test
    fun theModelsLeadToTheWord() {
        val wrong = words.filter { it.told(it.model).single().kind != DescribeReply.Kind.GUESSED }
        assertTrue(wrong.joinToString("\n") { "${it.word}: ${it.model}" }, wrong.isEmpty())
    }

    @Test
    fun descriptionsInAnybodysWords() {
        val rows = File("src/test/resources/conversation/describing.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('|') }
        val missed = rows.filter { (word, said) -> byWord.getValue(word).told(said).single().kind != DescribeReply.Kind.GUESSED }
        assertTrue("${missed.size} of ${rows.size}:\n" + missed.joinToString("\n"), missed.isEmpty())
        assertEquals(emptySet<String>(), byWord.keys - rows.map { it[0] }.toSet())
    }

    /** What was said for another word must not bring out this one: the guess has to be earned. */
    @Test
    fun aDescriptionOfSomethingElseIsNotEnough() {
        val pairs = words.flatMap { w -> words.filter { it.word != w.word }.map { w to it } }
        val lucky = pairs.filter { (w, other) -> w.told(other.model).single().kind == DescribeReply.Kind.GUESSED }
        // Neighbours such as the two receipts share almost everything.
        assertTrue("${lucky.size}:\n" + lucky.joinToString("\n") { (w, o) -> "${w.word} <- ${o.model}" }, lucky.size <= pairs.size / 200)
    }

    @Test
    fun halfADescriptionGetsAWrongGuessAndThenAQuestion() {
        val replies = byWord.getValue("il cavatappi").told("è una cosa", "è per il vino", "no, non quello", "serve per aprire")
        assertEquals(
            listOf(DescribeReply.Kind.QUESTION, DescribeReply.Kind.WRONG_GUESS, DescribeReply.Kind.QUESTION, DescribeReply.Kind.GUESSED),
            replies.map { it.kind },
        )
        assertEquals("L'apribottiglie?", replies[1].lines.single())
        assertTrue(replies.last().lines.single().contains("il cavatappi"))
    }

    @Test
    fun sayingTheWordItselfOrAskingForIt() {
        val w = byWord.getValue("il cavatappi")
        assertEquals(DescribeReply.Kind.KNEW, w.told("è un cavatappi").single().kind)
        assertEquals(DescribingEngine.OTHER_WORDS, w.told("come si dice corkscrew").single().lines.single())
        assertEquals(DescribeReply.Kind.GAVE_UP, w.told("è bello", "è rosso", "boh", "mi piace").last().kind)
    }

    @Test
    fun roundsKeepOnePartnerAndTakeTurns() {
        val memory = HashMap<String, ItemMemory>()
        val partners = (0 until 6).map { day ->
            val round = DescribingEngine.round(words, "B1", memory, day.toLong(), Random(day))
            assertEquals(DescribingEngine.ROUND, round.size)
            round.forEach { memory[it.word] = DrillMemory.answer(memory[it.word], true, day.toLong()) }
            round.map { it.toMan }.distinct().single()
        }
        assertEquals(3, partners.count { it })
        assertTrue(DescribingEngine.round(words, "A2", emptyMap(), 0).all { it.level == "A2" })
    }

    /** The recorded lines are listed a second time in the voice script. */
    @Test
    fun theVoicesKnowEveryLine() {
        val script = File("../tools/audio/render_pack.py").readText()
        assertEquals(emptyList<String>(), DescribingEngine.common.filter { "\"$it\"" !in script })
    }
}
