package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.conversation.InterpretStep
import com.gleaped.italianlearning.domain.conversation.Interpreting
import com.gleaped.italianlearning.domain.conversation.LocalAside
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterpretingTest {
    private val scenes = Interpreting.parse(File("src/main/assets/practice/interpreter.txt").readText())
    private fun says() = scenes.flatMap { s -> s.steps.filterIsInstance<InterpretStep.Say>().map { s.id to it } }
    private fun say(id: String, turn: Int) = Interpreting(scenes.first { it.id == id }.steps.filterIsInstance<InterpretStep.Say>()[turn])

    @Test
    fun everySceneIsWhole() {
        assertTrue("scenes: ${scenes.size}", scenes.size >= 16)
        assertEquals(scenes.size, scenes.map { it.id }.toSet().size)
        scenes.forEach { s ->
            assertTrue(s.id, s.turns >= 4)
            assertTrue(s.id, s.steps.last() is InterpretStep.Goodbye)
            assertTrue(s.id, s.steps.first() is InterpretStep.Heard)
            s.steps.filterIsInstance<InterpretStep.Heard>().forEach { h -> assertEquals(h.italian, 3, (h.wrong + h.meaning).toSet().size) }
        }
    }

    @Test
    fun womenAndMenInEqualNumbers() {
        val men = scenes.count { it.partnerIsMan }
        assertTrue("$men men, ${scenes.size - men} women", kotlin.math.abs(2 * men - scenes.size) <= 1)
    }

    @Test
    fun everyModelCarriesEverything() {
        val failed = says().flatMap { (id, s) ->
            s.models.mapNotNull { m -> Interpreting(s).carried(listOf(m)).takeUnless { it.all }?.let { "$id: $m -> ${it.missing.map { p -> p.label }}" } }
        }
        assertEquals(emptyList<String>(), failed)
    }

    @Test
    fun halfOfItIsHalf() {
        val gola = say("farmacia", 0)
        assertEquals(listOf("since yesterday", "the cough"), gola.carried(listOf("ha mal di gola")).missing.map { it.label })
        assertTrue(gola.carried(listOf("da ieri e ha la tosse")).all)
        assertEquals(3, say("farmacia", 0).carried(listOf("buongiorno, come va?")).missing.size)
    }

    @Test
    fun inOtherWords() {
        assertTrue(say("ristorante", 0).carried(listOf("non può mangiare noci perché è allergico")).all)
        assertTrue(say("mercato", 0).carried(listOf("scusi quale pomodoro è meglio per la salsa")).all)
        assertTrue(say("mercato", 1).carried(listOf("no è troppo solo 1 kg")).all)
        assertTrue(say("riscaldamento", 0).carried(listOf("sono 3 giorni che il termosifone non va e non c'è acqua calda")).all)
        assertTrue(say("trattativa", 1).carried(listOf("200 per iniziare e se va bene 1000 l'anno")).all)
        assertTrue(say("notaio", 3).carried(listOf("chiediamo al venditore, se toglie 5000 euro firma subito")).all)
        assertTrue(say("condominio", 1).carried(listOf("alle 11 basta musica e ti avviso prima")).all)
    }

    @Test
    fun learnersComeAcross() {
        val rows = File("src/test/resources/conversation/interpreting.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('|') }
        assertTrue(rows.size > 60)
        val lost = rows.mapNotNull { (id, turn, words) ->
            say(id, turn.toInt()).carried(listOf(words)).takeUnless { it.all }?.let { "$id $turn: $words -> ${it.missing.map { p -> p.label }}" }
        }
        assertEquals("", lost.joinToString("\n"))
    }

    @Test
    fun aMomentIsNoAnswer() {
        assertEquals(LocalAside.WAIT, say("farmacia", 0).carried(listOf("un attimo")).aside)
        assertEquals(LocalAside.REPEAT, say("farmacia", 0).carried(listOf("può ripetere?")).aside)
        assertEquals(LocalAside.ENGLISH, say("farmacia", 0).carried(listOf("he has a sore throat and he can not sleep")).aside)
    }

    @Test
    fun theLevelDecidesAndTheMemoryKnowsWhatIsDone() {
        assertEquals("A2", Interpreting.pick(scenes, "A2", emptyMap(), 100)?.level)
        assertEquals("C1", Interpreting.pick(scenes, "C1", emptyMap(), 100)?.level)
    }
}
