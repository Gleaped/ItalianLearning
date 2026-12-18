package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.LanguageCheck
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageCheckTest {
    // A stand-in for the dictionary's common forms.
    private val known = setOf(
        "vorrei", "un", "caffe", "per", "favore", "dove", "la", "stazione", "dei", "treni", "mi", "chiamo", "e",
        "ho", "tre", "fratelli", "acqua", "quanto", "costa", "questo", "libro", "eco", "volta",
    )

    @Test
    fun italianStaysItalian() {
        assertFalse(LanguageCheck.looksForeign("Vorrei un caffè, per favore.", known))
        assertFalse(LanguageCheck.looksForeign("Dov'è la stazione dei treni?", known))
        assertFalse(LanguageCheck.looksForeign("Mi chiamo Riccardo e ho tre fratelli.", known))
        assertFalse(LanguageCheck.looksForeign("l'acqua", known))
        assertFalse(LanguageCheck.looksForeign("", known))
    }

    @Test
    fun otherLanguagesAreCaught() {
        // What Parakeet wrote for English-accented Italian in testing.
        assertTrue(LanguageCheck.looksForeign("Marion Calf, per favor.", known))
        assertTrue(LanguageCheck.looksForeign("Chymo Ricardo Eco Tree Fratelli.", known))
        assertTrue(LanguageCheck.looksForeign("And to Costa Questa Libro?", known))
        assertTrue(LanguageCheck.looksForeign("Привет", known))
    }
}
