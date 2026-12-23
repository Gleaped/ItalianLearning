package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.AnswerDiff
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

class SameAnswerTest {
    private fun grade(input: String, vararg answers: String, freedom: Freedom = Freedom.FORM) = Grader.gradeTyped(input, answers.toList(), freedom = freedom).verdict

    @Test fun subjectPronounIsOptional() {
        assertEquals(Verdict.CORRECT, grade("Io vado a casa", "Vado a casa"))
        assertEquals(Verdict.CORRECT, grade("Vado a casa", "Io vado a casa"))
    }

    @Test fun theWrongPronounIsStillWrong() {
        assertEquals(Verdict.WRONG, grade("Tu vado a casa", "Vado a casa"))
    }

    @Test fun spellingsThatAreEquallyRight() {
        assertEquals(Verdict.CORRECT, grade("Vado a Ancona", "Vado ad Ancona"))
        assertEquals(Verdict.CORRECT, grade("fra due giorni", "tra due giorni"))
    }

    @Test fun aClauseMayStandFirstOrLast() {
        assertEquals(Verdict.CORRECT, grade("Quando arriverò, ti chiamerò", "Ti chiamerò quando arriverò."))
        assertEquals(Verdict.CORRECT, grade("Ho cenato dopo aver fatto la doccia", "Dopo aver fatto la doccia, ho cenato."))
        assertEquals(Verdict.CORRECT, grade("Verrei se avessi tempo", "Se avessi tempo, verrei."))
        assertEquals(Verdict.WRONG, grade("Verrei se avrei tempo", "Se avessi tempo, verrei."))
        assertEquals(Verdict.WRONG, grade("Quando arriva, non so", "Non so quando arriva."))
    }

    @Test fun dictationStaysWordForWord() {
        assertEquals(Verdict.WRONG, grade("Io vado a casa", "Vado a casa", freedom = Freedom.NONE))
    }

    @Test fun english() {
        assertEquals(Verdict.CORRECT, grade("I'm tired", "I am tired", freedom = Freedom.ENGLISH))
        assertEquals(Verdict.WRONG, grade("I'm hungry", "I am tired", freedom = Freedom.ENGLISH))
    }

    @Test fun theSentenceToFixIsNeverRight() {
        val r = Grader.gradeTyped("Qual'è il costo?", listOf("Qual è il costo?"), freedom = Freedom.FORM, unchanged = "Qual'è il costo?")
        assertEquals(Verdict.WRONG, r.verdict)
    }

    @Test fun aMissingApostropheIsAlmost() {
        assertEquals(Verdict.ALMOST, grade("È un amica", "È un'amica"))
        assertEquals(Verdict.ALMOST, grade("un' libro", "un libro"))
        assertEquals(Verdict.CORRECT, grade("l’ acqua", "l'acqua"))
    }

    @Test fun aWrongAnswerIsShownBesideTheClosestRightOne() {
        assertEquals("Mi reco al mare", Grader.closest("Mi reca al mare", listOf("Vado al mare", "Mi reco al mare")))
        // Nothing close: the course's first wording.
        assertEquals("Vado al mare", Grader.closest("boh", listOf("Vado al mare", "Mi reco al mare")))
        // Little words are all alike: the course's order decides.
        assertEquals("Le scrivo per un appuntamento", Grader.closest("ti scrivo per un appuntamento", listOf("Le scrivo per un appuntamento", "Vi scrivo per un appuntamento")))
    }

    @Test fun theDifferingWordsAreMarked() {
        val d = AnswerDiff.of("Ieri ho andato al mare", "Ieri sono andato al mare")
        assertEquals(listOf("ho"), d.givenMarks.map { d.given.substring(it) })
        assertEquals(listOf("sono"), d.expectedMarks.map { d.expected.substring(it) })
    }
}
