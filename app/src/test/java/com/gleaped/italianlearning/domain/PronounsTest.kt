package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.PronounDrill
import com.gleaped.italianlearning.domain.practice.PronounLevel
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PronounsTest {
    private val cache = mutableMapOf<PronounLevel, List<com.gleaped.italianlearning.domain.practice.PronounItem>>()
    private fun all(level: PronounLevel) = cache.getOrPut(level) { List(20000) { PronounDrill.item(level, Random(it)) } }

    private fun find(level: PronounLevel, prompt: String) = all(level).first { it.prompt == prompt }

    @Test
    fun combinedPronouns() {
        assertEquals("Marta glielo dà.", find(PronounLevel.TWO, "Marta dà il libro a Paolo.").model)
        assertEquals("Marta me le manda.", find(PronounLevel.TWO, "Marta manda le foto a me.").model)
        assertEquals("Luca gliela dice.", find(PronounLevel.TWO, "Luca dice la verità a Giulia.").model)
    }

    @Test
    fun pastAgreesAndElides() {
        val item = all(PronounLevel.PAST).first { it.prompt == "Marta ha mandato la lettera a Paolo." && it.replace.contains(",") }
        assertEquals(listOf("Marta gliel'ha mandata.", "Marta gliela ha mandata."), item.answers)
        assertTrue(PronounDrill.check("marta gliel’ha mandata", item))
        assertFalse(PronounDrill.check("Marta gliel'ha mandato.", item))
        val plural = all(PronounLevel.PAST).first { it.prompt == "Luca ha dato i biglietti a Giulia." && !it.replace.contains(",") }
        assertEquals(listOf("Luca li ha dati a Giulia."), plural.answers)
    }

    @Test
    fun theSubjectMayBeLeftOut() {
        val item = all(PronounLevel.TWO).first { it.prompt == "Marta dà il libro a Paolo." }
        assertTrue(PronounDrill.check("Glielo dà.", item))
        assertFalse(PronounDrill.check("Lo dà.", item))
        val loro = all(PronounLevel.ONE).first { it.prompt == "Marta dà il libro ai ragazzi." && it.replace == "ai ragazzi" }
        assertTrue(PronounDrill.check("Marta dà loro il libro.", loro))
        val glass = all(PronounLevel.ONE).first { it.prompt == "Luca beve un bicchiere d'acqua." }
        assertTrue(PronounDrill.check("Ne beve un bicchiere", glass))
    }

    @Test
    fun attachedForms() {
        val imps = all(PronounLevel.VERB_END).map { it.prompt to it.model }.toMap()
        assertEquals("Dammelo!", imps["Da' il libro a me!"])
        assertEquals("Daglielo!", imps["Da' il libro a Paolo!"])
        assertEquals("Diccela!", imps["Di' la verità a noi!"])
        assertEquals("Restituiscicele!", imps["Restituisci le chiavi a noi!"])
        val inf = all(PronounLevel.VERB_END).first { it.prompt == "Marta vuole dare il libro a te." }
        assertEquals(listOf("Marta vuole dartelo.", "Marta te lo vuole dare."), inf.answers)
    }

    @Test
    fun everyItemAcceptsItsModelAndRoundsDontRepeat() {
        PronounLevel.entries.forEach { level ->
            all(level).forEach { assertTrue(it.prompt, PronounDrill.check(it.model, it)) }
            val round = PronounDrill.round(level, Random(5))
            assertEquals(PronounDrill.ROUND, round.size)
            assertEquals(round.size, round.map { it.prompt }.toSet().size)
        }
        val ne = all(PronounLevel.ONE).first { it.prompt == "Marta compra tre mele." }
        assertEquals("Marta ne compra tre.", ne.model)
    }
}
