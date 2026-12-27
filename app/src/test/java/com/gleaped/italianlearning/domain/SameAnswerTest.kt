package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.AnswerDiff
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test fun anotherWordForTheSameThing() {
        val right = listOf(
            "Che cosa fai stasera?" to "Cosa fai questa sera?", "Vado in auto" to "Vado in macchina", "L'auto è nuova" to "La macchina è nuova", "Vivo a Roma" to "Abito a Roma",
            "Ho iniziato il corso" to "Ho cominciato il corso", "Lavoro tutti i giorni" to "Lavoro ogni giorno", "Ti spedisco una foto" to "Ti mando una fotografia",
            "Partiamo la prossima settimana" to "Partiamo la settimana prossima", "Sono rimasta qua" to "Sono restata qui", "Mi spiace, non c'è niente" to "Mi dispiace, non c'è nulla",
        )
        right.forEach { (given, stored) -> assertEquals(given, Verdict.CORRECT, grade(given, stored, freedom = Freedom.MEANING)) }
        val wrong = listOf("Vivo una vita tranquilla" to "Abito una vita tranquilla", "Ho cominciato" to "Ho finito", "Un'auto rosso" to "Una macchina rossa", "Inizio il corso" to "Ho iniziato il corso")
        wrong.forEach { (given, stored) -> assertTrue(given, grade(given, stored, freedom = Freedom.MEANING) != Verdict.CORRECT) }
        // Where the form is what is practised, the word stays the one asked for.
        assertTrue(grade("Vivo a Roma", "Abito a Roma", freedom = Freedom.FORM) != Verdict.CORRECT)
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
