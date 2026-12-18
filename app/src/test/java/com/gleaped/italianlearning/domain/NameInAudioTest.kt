package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.NameInAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lines that greet the learner by name are recorded without it; same results as render_pack.py. */
class NameInAudioTest {
    @Test
    fun leavesOutAGreetingName() {
        assertEquals("Ciao! Vuoi venire a cena sabato?", NameInAudio.spoken("Ciao {name}! Vuoi venire a cena sabato?"))
        assertEquals("Buongiorno. Mi dica.", NameInAudio.spoken("Buongiorno, {name}. Mi dica."))
        assertEquals("Allora, lei che ne pensa?", NameInAudio.spoken("Allora, {name}, lei che ne pensa?"))
        assertEquals("Perfetto, grazie mille! Mi sei di grande aiuto.", NameInAudio.spoken("Perfetto, grazie mille {name}! Mi sei di grande aiuto."))
        assertEquals("Pronto? Ciao, sono Marco. Dimmi!", NameInAudio.spoken("Pronto? Ciao {name}, sono Marco. Dimmi!"))
        assertEquals("E tu, come va? Un abbraccio", NameInAudio.spoken("E tu, come va? Un abbraccio, {name}"))
        assertEquals("Cordiali saluti,", NameInAudio.spoken("Cordiali saluti,\n\n{name} Smith"))
    }

    @Test
    fun keepsANameThatCarriesTheMeaning() {
        assertNull(NameInAudio.spoken("Mi chiamo {name}. Piacere!"))
        assertNull(NameInAudio.spoken("{name} compra la frutta."))
    }

    @Test
    fun findsTheRecordingForAnyName() {
        assertEquals(listOf("Ciao! Vuoi venire a cena sabato?"), NameInAudio.recordedForms("Ciao Siobhan! Vuoi venire a cena sabato?", "Siobhan"))
        assertEquals(listOf("Ciao, sono Marco. Dimmi!"), NameInAudio.recordedForms("Ciao Marco, sono Marco. Dimmi!", "Marco"))
        // Part of a longer word is not the name.
        assertTrue(NameInAudio.recordedForms("Alla stazione, Al.", "Al").none { it.startsWith("la stazione") })
        assertTrue(NameInAudio.recordedForms("Ciao! Come stai?", "Siobhan").isEmpty())
    }
}
