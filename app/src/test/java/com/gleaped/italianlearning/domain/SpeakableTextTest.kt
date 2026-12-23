package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.RoleplayTurn
import com.gleaped.italianlearning.domain.speech.SpeakableText
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeakableTextTest {

    @Test
    fun `gender notes are not spoken`() {
        assertEquals("l'umido", SpeakableText.forCard("l'umido (m.)"))
        assertEquals("l'allerta meteo", SpeakableText.forCard("l'allerta meteo (f.)"))
    }

    @Test
    fun `notes in the middle are removed without doubling spaces`() {
        assertEquals("fare una domanda", SpeakableText.forCard("fare (porre) una domanda"))
        assertEquals("buttare", SpeakableText.forCard("buttare (via)"))
    }

    @Test
    fun `plain text is unchanged`() {
        assertEquals("Come si fa a…?", SpeakableText.forCard("Come si fa a…?"))
        assertEquals("la raccolta differenziata", SpeakableText.forCard("la raccolta differenziata"))
    }

    @Test
    fun `no space is left before punctuation`() {
        assertEquals("tenerci, volerci", SpeakableText.forCard("tenerci (a), volerci"))
    }

    @Test
    fun `text that is only a note is kept`() {
        assertEquals("(m.)", SpeakableText.forCard("(m.)"))
    }

    @Test
    fun onlyTheHalfWithTheGapIsSaidAloud() {
        assertEquals(
            "Ha detto che era stanca.",
            SpeakableText.gapPart("«Sono stanca.» → Ha detto che ___ stanca.", "«Sono stanca.» → Ha detto che era stanca."),
        )
        assertEquals("I posti sono limitati.", SpeakableText.gapPart("I posti sono ___. → participio", "I posti sono limitati. → participio"))
        assertEquals("Vado a casa.", SpeakableText.gapPart("Vado ___ casa.", "Vado a casa."))
    }

    @Test
    fun anItalianVoiceDoesNotReadEnglishTasks() {
        assertEquals("", SpeakableText.italianPart("You are at a café. Order one coffee and three croissants."))
        assertEquals("Che cosa fai?", SpeakableText.italianPart("Che cosa fai? Say where you work or what you study."))
        val italian = "Sei al mercato. Chiedi un chilo di mele e mezzo chilo di pomodori."
        assertEquals(italian, SpeakableText.italianPart(italian))
    }

    @Test
    fun aPartnersNameIsShownButNotSpoken() {
        assertEquals("Esatto, parto il primo agosto.", RoleplayTurn("npc", "Sara: Esatto, parto il primo agosto.").said)
        assertEquals("Io sto guidando: sto tornando a casa.", RoleplayTurn("npc", "Io sto guidando: sto tornando a casa.").said)
        assertEquals("Perfetto: Marco viene.", RoleplayTurn("you", "Perfetto: Marco viene.").said)
    }

    @Test
    fun ofTwoGendersTheFirstIsSaid() {
        assertEquals("limpido", SpeakableText.forCard("limpido/a"))
        assertEquals("l'iscritto", SpeakableText.forCard("l'iscritto/a"))
        assertEquals("il coinquilino", SpeakableText.forCard("il/la coinquilino/a"))
        assertEquals("il testimone", SpeakableText.forCard("il/la testimone"))
    }
}
