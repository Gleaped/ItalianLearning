package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.practice.ItemMemory
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AskingTest {
    private val people = AskingEngine.parse(File("src/main/assets/practice/people.json").readText())
    private val lines = PartnerLines.parse(File("src/main/assets/partner/lines.json").readText())
    private fun meet(id: String) = AskingEngine(people.first { it.id == id }, Random(1), lines).also { it.open() }

    @Test
    fun everyPersonIsComplete() {
        assertTrue(people.size >= 14)
        assertEquals(people.size, people.map { it.id }.distinct().size)
        people.forEach { p ->
            assertEquals("${p.id} has six things to find out", 6, p.facts.size)
            assertTrue("${p.id}: ${p.voice}", p.voice == "woman" || p.voice == "man")
            assertTrue("${p.id} asks back now and then", p.facts.count { it.back != null } in 1..3)
            p.facts.forEach { assertTrue("${p.id}: ${it.ask}", it.ask.endsWith("?")) }
            p.lines.forEach { line -> assertTrue("${p.id}: $line", line.isNotBlank() && line.last() in ".!?…") }
        }
    }

    /** Richard's rule: as many women as men, at most one apart. */
    @Test
    fun womenAndMenAreEven() {
        val women = people.count { it.voice == "woman" }
        assertTrue("$women of ${people.size}", kotlin.math.abs(2 * women - people.size) <= 1)
    }

    @Test
    fun theModelQuestionsFindEverything() {
        val wrong = people.flatMap { p ->
            val e = meet(p.id)
            p.facts.mapIndexedNotNull { i, f ->
                e.show(i)
                val r = e.respond(listOf(f.ask))
                "${p.id}: ${f.ask} -> ${r.found}, ${r.lines}".takeIf { r.found != i || r.wrongAddress }
            }.also { assertTrue(p.id, it.isNotEmpty() || e.allFound) }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun questionsInAnybodysWords() {
        val rows = File("src/test/resources/conversation/asking.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        val wrong = rows.mapNotNull { row ->
            val (id, said, want) = row.split('|')
            val r = meet(id).respond(listOf(said))
            val got = when {
                r.found != null -> "${r.found!! + 1}"
                r.kind == AskReply.Kind.ANSWER -> "extra"
                r.kind == AskReply.Kind.REACTION -> "tell"
                else -> "none"
            }
            "$row, not $got: ${r.lines}".takeIf { got != want }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test
    fun theyAskBackAndListen() {
        val e = meet("chi-elisa")
        val first = e.respond(listOf("Di dove sei?"))
        assertEquals("E tu, di dove sei?", first.lines.last())
        val told = e.respond(listOf("Sono di Londra"))
        assertEquals(AskReply.Kind.REACTION, told.kind)
        assertEquals("E di me che cosa vuoi sapere?", told.lines.last())
        // The same question once more brings the answer, but nothing new and no question back.
        val again = e.respond(listOf("Di dove sei?"))
        assertEquals(1, again.lines.size)
        assertEquals(null, again.found)
        assertEquals(1, e.found.size)
    }

    @Test
    fun answerAndQuestionInOneBreath() {
        val e = meet("chi-elisa")
        e.respond(listOf("Che lavoro fai?"))
        assertEquals(1, e.respond(listOf("Sono medico. E dove abiti?")).found)
    }

    @Test
    fun tuToASignoraIsNoticed() {
        assertTrue(meet("chi-rosa").respond(listOf("Come ti chiami?")).wrongAddress)
        assertFalse(meet("chi-rosa").respond(listOf("Come si chiama?")).wrongAddress)
        assertFalse(meet("chi-elisa").respond(listOf("Dove abiti?")).wrongAddress)
    }

    @Test
    fun repeatsAndSaysGoodbye() {
        val e = meet("chi-paolo")
        val answer = e.respond(listOf("Hai figli?")).lines.joinToString(" ")
        assertEquals(answer, e.respond(listOf("puoi ripetere")).lines.single())
        assertEquals(AskReply.Kind.HOW_TO_SAY, e.respond(listOf("come si dice neighbour")).kind)
        val bye = e.respond(listOf("Grazie, ciao, a domani!"))
        assertTrue(bye.ended && e.ended)
        assertEquals(AskReply.Kind.NOT_HEARD, meet("chi-paolo").respond(listOf("")).kind)
    }

    @Test
    fun newPeopleFirstThenThoseLongestAgo() {
        assertEquals("A2", AskingEngine.next(people, "A2", emptyMap(), 10)?.level)
        val met = people.associate { it.id to ItemMemory(1, 20, 0) } + ("chi-rosa" to ItemMemory(1, 5, 0))
        assertEquals("chi-rosa", AskingEngine.next(people, "C1", met, 10)?.id)
        assertNotNull(AskingEngine.next(people, "A1", emptyMap(), 10))
    }
}
