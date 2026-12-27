package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.SpokenAnswer
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.speech.SpokenWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FiguresHeardTest {
    private fun heard(said: String, target: String) =
        assertTrue("$said / $target: ${SpokenWords.mark(said, target)}", SpokenWords.coversAll(said, target))

    @Test
    fun figuresAreReadAsTheyWereSaid() {
        heard("ci vediamo alle 7:30", "Ci vediamo alle sette e mezza.")
        heard("ci vediamo alle 7:30", "Ci vediamo alle sette e trenta.")
        heard("ci vediamo alle 19:30", "Ci vediamo alle sette e mezza.")
        heard("il treno parte alle 6:45", "Il treno parte alle sette meno un quarto.")
        heard("sono le 8:20", "Sono le otto e venti.")
        heard("è l'1:15", "È l'una e un quarto.")
        heard("alle 8:00", "Alle otto.")
        heard("sono 3,50 €", "Sono tre euro e cinquanta.")
        heard("costa 12,00 €", "Costa dodici euro.")
        heard("l'affitto è di 1.200 €", "L'affitto è di milleduecento euro.")
    }

    @Test
    fun theSameSoundsCutElsewhereAreTheSameWords() {
        heard("glielo detto ieri", "Gliel'ho detto ieri.")
        heard("daccordo a domani", "D'accordo, a domani!")
        heard("c'è l'ho in borsa", "Ce l'ho in borsa.")
        heard("la mica di Anna", "L'amica di Anna.")
        assertEquals(emptyList<String>(), SpokenWords.leftOver("glielo detto ieri", "Gliel'ho detto ieri."))
    }

    @Test
    fun otherWordsStayMissed() {
        assertFalse(SpokenWords.coversAll("ci vediamo alle 8:30", "Ci vediamo alle sette e mezza."))
        assertFalse(SpokenWords.coversAll("ho la penna", "Ho una pena."))
        assertFalse(SpokenWords.coversAll("lo detto ieri", "Gliel'ho detto ieri."))
    }

    @Test
    fun aTimeInFiguresUsesTheKeyword() {
        assertEquals(Verdict.CORRECT, Grader.gradeKeywords(listOf("mi alzo alle 7:30"), listOf("alle sette e mezza")).first)
    }

    @Test
    fun aTranslationSaidAloudMayHoldATime() {
        assertEquals("ci vediamo alle sette e mezza", SpokenAnswer.pick(listOf("ci vediamo alle 7:30"), listOf("Ci vediamo alle sette e mezza."), false, Freedom.NONE)?.lowercase()?.trim('.'))
    }
}
