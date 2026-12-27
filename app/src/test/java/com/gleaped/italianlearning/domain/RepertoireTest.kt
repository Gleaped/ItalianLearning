package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.phrases.PhraseFunction
import com.gleaped.italianlearning.domain.phrases.PhraseUse
import com.gleaped.italianlearning.domain.phrases.Repertoire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class RepertoireTest {
    private val bank = Repertoire.parse(File("src/main/assets/phrases/repertoire.json").readText())

    @Test
    fun aDeniedPhraseIsNotTheOther() {
        val bank = Repertoire.parse(java.io.File("src/main/assets/phrases/repertoire.json").readText())
        fun said(text: String) = Repertoire.found(text, bank).map { id -> bank.first { it.id == id }.it }
        assertTrue("sono d'accordo" !in said("No, non sono d'accordo") && "non sono d'accordo" in said("No, non sono d'accordo"))
        assertTrue("sono d'accordo" in said("Sono d'accordo con te"))
        assertTrue("sono d'accordo" in said("Prima non ero convinta, ora sono d'accordo"))
    }

    @Test
    fun bankIsWellFormed() {
        assertTrue(bank.size >= 100)
        assertEquals(bank.size, bank.map { it.id }.toSet().size)
        bank.forEach { p ->
            assertTrue(p.id, p.kind != null)
            assertTrue(p.id, p.level in setOf("A2", "B1", "B2", "C1"))
            assertTrue(p.id, p.forms.isNotEmpty())
            // Every phrase must be found in its own Italian.
            assertTrue(p.id, p.id in Repertoire.found(p.it, bank))
        }
        PhraseFunction.entries.forEach { k -> assertTrue(k.key, bank.count { it.function == k.key } >= 5) }
    }

    @Test
    fun findsPhrasesIgnoringAccentsCaseAndApostrophes() {
        val ids = Repertoire.found("Secondo me hai ragione, PERO non sono d’accordo su tutto.", bank)
        assertTrue("secondo-me" in ids)
        assertTrue("hai-ragione" in ids)
        assertTrue("pero" in ids)
        assertTrue("non-sono-d-accordo" in ids)
    }

    @Test
    fun matchesWholeWordsOnly() {
        // "forse" must not match inside "forsennato"; "per me" must not match "per meno".
        val ids = Repertoire.found("Era forsennato, per meno di niente.", bank)
        assertFalse("forse" in ids)
        assertFalse("per-me" in ids)
    }

    @Test
    fun alternativeFormsCount() {
        assertTrue("per-esempio" in Repertoire.found("Ad esempio, il treno.", bank))
        assertTrue("dall-altro" in Repertoire.found("D'altra parte costa poco.", bank))
    }

    @Test
    fun countsOncePerDay() {
        var uses = Repertoire.record(emptyMap(), listOf("secondo-me"), today = 10)
        uses = Repertoire.record(uses, listOf("secondo-me"), today = 10)
        assertEquals(1, uses.getValue("secondo-me").days)
        uses = Repertoire.record(uses, listOf("secondo-me", "quindi"), today = 11)
        assertEquals(PhraseUse(2, 11), uses["secondo-me"])
        assertEquals(PhraseUse(1, 11), uses["quindi"])
        assertEquals(listOf("cioe"), Repertoire.newToday(uses, listOf("quindi", "cioe")))
    }

    @Test
    fun roundTrips() {
        val uses = mapOf("a" to PhraseUse(2, 100), "b" to PhraseUse(1, 101))
        assertEquals(uses, Repertoire.deserialize(Repertoire.serialize(uses)))
        assertEquals(mapOf("a" to PhraseUse(1, 5)), Repertoire.deserialize("a:1:5;broken;c:x:1;d:0:3"))
        assertTrue(Repertoire.deserialize(null).isEmpty())
    }

    @Test
    fun targetsStayAtLevelPreferUnusedAndSpreadFunctions() {
        val uses = bank.filter { it.level == "A2" }.associate { it.id to PhraseUse(5, 1) }
        repeat(20) { seed ->
            val t = Repertoire.targets(bank, uses, "B1", random = Random(seed))
            assertEquals(3, t.size)
            t.forEach { assertEquals("B1", it.level) }
            assertEquals(3, t.map { it.function }.toSet().size)
        }
        assertTrue(Repertoire.targets(bank, emptyMap(), "A2").all { it.level == "A2" })
        val all = bank.associate { it.id to PhraseUse(Repertoire.OWNED_DAYS, 1) }
        assertTrue(Repertoire.targets(bank, all, "C1").isEmpty())
    }

    @Test
    fun tallyCountsUsedAndOwned() {
        val uses = mapOf("secondo-me" to PhraseUse(3, 1), "per-me" to PhraseUse(1, 1))
        val opinion = Repertoire.tally(bank, uses).first { it.kind == PhraseFunction.OPINION }
        assertEquals(2, opinion.used)
        assertEquals(1, opinion.owned)
        assertEquals(bank.count { it.function == "opinion" }, opinion.total)
    }

    @Test
    fun theSceneGetsAPhraseThatFits() {
        fun pick(text: String, argues: Boolean, uses: Map<String, PhraseUse> = emptyMap()) =
            (0..20).mapNotNull { Repertoire.forScene(bank, uses, "B2", text, argues, Random(it)) }
        assertTrue(pick("Visto che fa bello, usciamo.", argues = false).all { it.id == "visto-che" })
        assertTrue(pick("Buongiorno.", argues = false).all { it.function in setOf("polite", "react", "hedge", "repair", "cause") && it.level != "C1" })
        assertTrue(pick("Buongiorno.", argues = true).none { it.function == "polite" })
        val owned = mapOf("visto-che" to PhraseUse(Repertoire.OWNED_DAYS, 1))
        assertTrue(pick("Visto che fa bello, usciamo.", argues = false, uses = owned).none { it.id == "visto-che" })
    }
}
