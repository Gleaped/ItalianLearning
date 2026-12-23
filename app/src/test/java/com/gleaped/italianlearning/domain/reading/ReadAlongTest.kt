package com.gleaped.italianlearning.domain.reading

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadAlongTest {
    @Test
    fun splitsOnSentenceEnds() {
        val p = "La mattina Marta prende un caffè. Lavora! Poi? Riposa…  Fine."
        assertEquals(listOf("La mattina Marta prende un caffè.", "Lavora!", "Poi?", "Riposa…", "Fine."), ReadAlong.sentences(p))
    }

    @Test
    fun keepsLineBreaksInsideASentence() {
        val p = "Gentili cittadini,\nnel nostro Comune si ricicla. Grazie."
        assertEquals(listOf("Gentili cittadini,\nnel nostro Comune si ricicla.", "Grazie."), ReadAlong.sentences(p))
    }

    @Test
    fun rangesPointAtEachSentence() {
        val p = "  Ciao. Come stai?\n\nBene, grazie. "
        val r = ReadAlong.ranges(p)
        assertEquals(ReadAlong.sentences(p), r.map { p.substring(it.first, it.last + 1) })
    }

    @Test
    fun repeatedSentencesGetTheirOwnPlace() {
        val p = "Sì. No. Sì."
        val r = ReadAlong.ranges(p)
        assertEquals(listOf(0..2, 4..6, 8..10), r)
    }

    @Test
    fun aSentenceEndsWithItsClosingQuote() {
        val p = "«Quanto costa?» chiede Nina.\n\n«Dieci euro, signorina.»\n\nNina paga. «Grazie!» dice."
        assertEquals(listOf("«Quanto costa?» chiede Nina.", "«Dieci euro, signorina.»", "Nina paga.", "«Grazie!» dice."), ReadAlong.sentences(p))
    }
}
