package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.StressMark
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.SoundDrill
import com.gleaped.italianlearning.domain.practice.SoundScore
import com.gleaped.italianlearning.domain.speech.ListenFor
import com.gleaped.italianlearning.domain.speech.PairSaid
import com.gleaped.italianlearning.domain.speech.SoundHint
import com.gleaped.italianlearning.domain.srs.Cards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundFeedbackTest {
    @Test
    fun `a recogniser's spelling costs nothing`() {
        assertEquals(Verdict.CORRECT to 1.0, Grader.gradeSpeakRepeat(listOf("o 7 anni e una penna"), "Ho sette anni e una penna."))
        assertEquals(Verdict.CORRECT to 1.0, Grader.gradeSpeakRepeat(listOf("abito al 9º piano e pago 7 €"), "Abito al nono piano e pago sette euro."))
        assertEquals(Verdict.CORRECT to 1.0, Grader.gradeSpeakRepeat(listOf("anno fame"), "Hanno fame."))
        assertEquals(Verdict.CORRECT, Cards.gradeSpoken(listOf("7"), "sette")?.verdict)
    }

    @Test
    fun `a missed word says what to do`() {
        assertTrue("Only one n" in SoundHint.of("abito al nonno piano", "Abito al nono piano.")!!)
        assertTrue("wait a beat" in SoundHint.of("vorrei un gato", "Vorrei un gatto.")!!)
        assertTrue("gli" in SoundHint.of("la mia familia", "La mia famiglia")!!)
        assertTrue("last vowel" in SoundHint.of("sono arrivato", "Sono arrivata.")!!)
        assertTrue("always k" in SoundHint.between("anche", "ance")!!)
        assertNull(SoundHint.of("vorrei un cane", "Vorrei un gatto."))
        assertTrue("gli" in SoundHint.between("figlio", "filo")!!)
        assertTrue("last vowel: parlò" in SoundHint.of("ieri parlo con marta", "Ieri parlò con Marta.")!!)
        assertNull(SoundHint.of("ieri parlò con marta", "Ieri parlò con Marta."))
        assertNull(SoundHint.of("vorrei un gatto", "Vorrei un gatto."))
    }

    @Test
    fun `a twin written with a digit is still heard`() {
        assertEquals(PairSaid.Said.TARGET, PairSaid.judge(listOf("7"), "sette", "sete"))
        assertEquals(PairSaid.Said.OTHER, PairSaid.judge(listOf("9º"), "nonno", "nono"))
    }

    @Test
    fun `the best guess says which twin it was`() {
        assertEquals(PairSaid.Said.TARGET, PairSaid.judge(listOf("palla", "pala"), "palla", "pala"))
        assertEquals(PairSaid.Said.CLOSER_TO_OTHER, PairSaid.judge(listOf("pala", "palla"), "palla", "pala"))
        assertEquals(PairSaid.Said.OTHER, PairSaid.judge(listOf("la pala"), "palla", "pala"))
        assertEquals(PairSaid.Said.CLOSER_TO_OTHER, PairSaid.judge(listOf("papa"), "papà", "papa"))
        assertEquals(PairSaid.Said.TARGET, PairSaid.judge(listOf("Papà."), "papà", "papa"))
        assertEquals(PairSaid.Said.UNCLEAR, PairSaid.judge(listOf("boh"), "papà", "papa"))
    }

    @Test
    fun `only a stopped double leaves a gap in the picture`() {
        assertTrue("gap: is yours" in ListenFor.look("Vorrei un gatto."))
        assertTrue("no gap" in ListenFor.look("La palla è rossa."))
        assertTrue("strong syllables" in ListenFor.look("La casa è bella e grande.".replace("bella", "bianca")))
    }

    @Test
    fun `old answers fade from the ear's score`() {
        var scores = mapOf("nn" to SoundScore(20, 40))
        repeat(40) { scores = SoundDrill.record(scores, "nn", right = true) }
        val now = scores.getValue("nn")
        assertTrue(now.right * 100 / now.total >= 85)
    }

    @Test
    fun `stress is marked only where it cannot be guessed`() {
        assertEquals(1, StressMark.of("numero", "/ˈnu.me.ro/"))
        assertEquals(3, StressMark.of("telefono", "/teˈlɛ.fo.no/"))
        assertNull(StressMark.of("casa", "/ˈka.za/"))
        assertNull(StressMark.of("grazie", "/ˈɡrat.tsje/"))
        assertNull(StressMark.of("città", "/t͡ʃitˈta/"))
        assertNull(StressMark.of("numero", null))
    }
}
