package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.ListenFor
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenForTest {
    @Test
    fun namesTheSoundThatIsReallyThere() {
        mapOf(
            "La penna è sul tavolo." to "long nn in “penna”",
            "Prendo dell'acqua." to "long cq in “acqua”",
            "Vorrei un tè." to "rr in “vorrei”",
            "Domani parto per la città." to "long tt in “città”",
            "Ieri parlò di te." to "end of “parlò”",
            "Mio figlio dorme." to "gl in “figlio”",
            "Il bagno è libero." to "gn in “bagno”",
            "Vieni domani?" to "melody of the question",
            "Vado al mare." to "last vowel",
            "Oggi Anna canta." to "gg in “oggi”",
        ).forEach { (text, part) -> assertTrue("$text: ${ListenFor.of(text)}", part in ListenFor.of(text)) }
    }
}
