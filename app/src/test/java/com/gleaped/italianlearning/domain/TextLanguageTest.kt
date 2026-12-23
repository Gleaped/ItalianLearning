package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.TextLanguage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextLanguageTest {
    @Test
    fun tellsItalianFromEnglish() {
        for (t in listOf("Vorrei un caffè, per favore.", "L'acqua", "Non lo so", "Ho visto un film al cinema.", "Che ore sono?", "Il bar"))
            assertTrue(t, TextLanguage.isItalian(t))
        for (t in listOf("I would like a coffee, please.", "To have to", "Why are you here?", "It doesn't matter", "A table by the window", "", "12:30"))
            assertFalse(t, TextLanguage.isItalian(t))
    }
}
