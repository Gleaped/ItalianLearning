package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.writing.Growth
import com.gleaped.italianlearning.domain.writing.SavedWriting
import com.gleaped.italianlearning.domain.writing.Structure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class GrowthTest {
    private fun s(text: String) = Growth.structures(text)

    @Test
    fun findsTheStructures() {
        assertEquals(setOf(Structure.PASSATO_PROSSIMO), s("Ieri ho mangiato una pizza."))
        assertTrue(Structure.PASSATO_PROSSIMO in s("Siamo andati al mare e mi sono divertita."))
        assertEquals(setOf(Structure.IMPERFETTO), s("Da bambino giocavo sempre in giardino."))
        assertEquals(setOf(Structure.FUTURO), s("Domani andrò a Roma."))
        assertEquals(setOf(Structure.CONDIZIONALE), s("Vorrei un caffè."))
        assertTrue(Structure.CONGIUNTIVO in s("Penso che sia una buona idea."))
        val hypo = s("Se avessi più tempo, studierei di più.")
        assertTrue(Structure.IPOTETICO in hypo && Structure.CONGIUNTIVO in hypo && Structure.CONDIZIONALE in hypo)
        assertEquals(setOf(Structure.RELATIVO), s("È la città in cui abito."))
        assertTrue(Structure.PRONOMI_COMBINATI in s("Il libro? Glielo darò domani."))
        assertTrue(Structure.GERUNDIO in s("Ho imparato molto parlando con i miei colleghi."))
    }

    @Test
    fun ordinaryWordsAreNotMistakenForForms() {
        assertEquals(emptySet<Structure>(), s("Quando esco, la città è bella. Un motivo positivo, però."))
        assertEquals(emptySet<Structure>(), s("Mi piace questa classe e ho un interesse per la storia del mondo."))
        assertFalse(Structure.IMPERFETTO in s("Dove vivo, c'è sempre la neve."))
    }

    @Test
    fun connectorsSentencesAndVariety() {
        assertEquals(setOf("a meno che", "sebbene", "perché"), Growth.connectors("Vengo, sebbene sia tardi, a meno che piova, perché voglio."))
        assertEquals(2, Growth.sentences("Uno due. Tre quattro cinque!"))
        assertEquals(1.0, Growth.variety(Growth.words("uno due tre")), 1e-9)
        assertEquals(0.5, Growth.variety(Growth.words("ciao ciao ciao ciao a b")), 0.2)
        assertEquals(listOf("l'amico", "è", "qui"), Growth.words("L'amico è qui."))
    }

    @Test
    fun theReportShowsFirstsMonthsAndTheComparison() {
        val day = 86_400_000L
        val jan = 1_767_225_600_000L // 2026-01-01 UTC
        val texts = listOf(
            "Io sono Richard. Abito in Londra. Mi piace il caffè.",
            "Ho mangiato la pasta. Poi ho andato al cinema.",
            "Lavoro in ufficio. È bello.",
            "Se avessi più tempo, studierei di più, sebbene sia stanco.",
            "Da bambino vivevo in una casa in cui c'era un giardino, perciò giocavo fuori.",
            "Credo che domani andrò a trovarla, nonostante il tempo sia brutto, e glielo dirò.",
        ).mapIndexed { i, t -> SavedWriting("w$i", prompt = "p$i", text = t, savedAtMillis = jan + i * 20 * day) }
        val r = Growth.report(texts.reversed(), ZoneOffset.UTC)
        assertEquals(6, r.totalTexts)
        assertEquals(listOf(1, 2, 3, 4), r.months.map { it.month.monthValue }.distinct().take(4))
        assertTrue(r.firsts.first().prompt == "p5")
        assertTrue(r.firsts.any { it.what == Structure.CONGIUNTIVO.label && it.prompt == "p3" })
        assertFalse(r.firsts.any { it.what == "“poi”" })
        val c = r.comparison
        assertNotNull(c)
        assertTrue(c!!.recent.wordsPerSentence > c.early.wordsPerSentence)
        assertTrue(c.recent.structures > c.early.structures)
        assertTrue(c.early.slipsPer100 > 0.0)
        assertEquals(0.0, c.recent.slipsPer100, 1e-9)
        assertNull(Growth.report(texts.take(5)).comparison)
    }
}
