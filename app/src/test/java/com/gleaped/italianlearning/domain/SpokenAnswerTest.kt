package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.SpokenAnswer
import com.gleaped.italianlearning.domain.grading.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpokenAnswerTest {
    @Test
    fun aRightAlternativeWinsEvenIfNotFirst() {
        val accepted = listOf("Vorrei un caffè, per favore.")
        val picked = SpokenAnswer.pick(listOf("vorrei un caffè per fare", "vorrei un caffè per favore"), accepted)
        assertEquals("vorrei un caffè per favore", picked)
        assertEquals(Verdict.CORRECT, Grader.gradeTyped(picked!!, accepted).verdict)
    }

    @Test
    fun aGapWordSaidInsideTheWholeSentenceCounts() {
        // Gap fill "Domani ___ al mare." with answer "andiamo": the learner reads the whole sentence.
        assertEquals("andiamo", SpokenAnswer.pick(listOf("domani andiamo al mare"), listOf("andiamo")))
    }

    @Test
    fun wrongAnswersAreReportedAsHeard() {
        assertEquals("domani andremo al mare", SpokenAnswer.pick(listOf("domani andremo al mare", "domani andremmo"), listOf("andiamo")))
    }

    @Test
    fun longerAcceptedAnswersAreFoundFirst() {
        assertEquals("il treno", SpokenAnswer.pick(listOf("allora il treno"), listOf("treno", "il treno")))
    }

    @Test
    fun nothingHeard() {
        assertNull(SpokenAnswer.pick(listOf(" ", ""), listOf("sì")))
        assertNull(SpokenAnswer.pick(emptyList(), listOf("sì")))
    }
}
