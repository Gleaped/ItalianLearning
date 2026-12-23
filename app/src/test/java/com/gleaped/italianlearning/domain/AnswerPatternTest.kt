package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.AnswerPattern
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerPatternTest {
    private val answers = listOf("Me lo puoi mandare per email?", "Puoi mandarmelo per email?")
    private val also = AnswerPattern.expandAll(listOf("Me lo [mandi|potresti mandare] [per|via] [email|mail]", "Me lo mandi [tu|]"), answers.first())

    private fun grade(input: String) = Grader.gradeTranslation(input, answers, also, Freedom.MEANING)

    @Test fun aPatternStandsForEverySentence() {
        assertEquals(listOf("Lo porti tu il vino", "Lo porti il vino"), AnswerPattern.expand("Lo porti [tu|] il vino"))
        assertEquals(10, also.size)
        assertEquals("Me lo mandi per email?", also.first())
    }

    @Test fun aSentenceInOtherWordsIsRightAndTheUsualOneIsShown() {
        val r = grade("me lo mandi via mail")
        assertEquals(Verdict.CORRECT, r.verdict)
        assertEquals("Me lo puoi mandare per email?", r.expected)
    }

    @Test fun aWrongSentenceIsPutRightInTheCoursesWordsWhenTheyAreAsNear() {
        val r = grade("Me la puoi mandare per email?")
        assertEquals(Verdict.WRONG, r.verdict)
        assertEquals("Me lo puoi mandare per email?", r.expected)
    }
}
