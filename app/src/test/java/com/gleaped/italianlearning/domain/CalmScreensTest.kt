package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ErrorCorrection
import com.gleaped.italianlearning.content.Translate
import com.gleaped.italianlearning.domain.feedback.FeedbackReasons
import com.gleaped.italianlearning.domain.lesson.InstructionHelp
import com.gleaped.italianlearning.domain.profile.StartLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalmScreensTest {
    private fun translate(instruction: String?, direction: String = Translate.DIRECTION_EN_IT) =
        Translate(instruction = instruction, direction = direction, source = "x", answers = listOf("y"))

    @Test
    fun beginnersReadTheInstructionInBothLanguages() {
        assertEquals(listOf("Traduci.", "Translate into Italian."), InstructionHelp.lines(translate("Traduci."), "A1"))
        assertEquals(listOf("Traduci.", "Translate into English."), InstructionHelp.lines(translate("Traduci.", Translate.DIRECTION_IT_EN), "A2"))
    }

    @Test
    fun fromB1TheItalianStandsAlone() {
        assertEquals(listOf("Traduci."), InstructionHelp.lines(translate("Traduci."), "B1"))
        assertEquals(listOf("Traduci."), InstructionHelp.lines(translate("Traduci."), null))
    }

    @Test
    fun anEnglishInstructionIsNotSaidTwice() {
        assertEquals(listOf("Translate."), InstructionHelp.lines(translate("Translate."), "A1"))
    }

    @Test
    fun anExerciseWithoutInstructionStillSaysWhatToDo() {
        val e = ErrorCorrection(sentence = "Io ha fame.", answers = listOf("Io ho fame."))
        assertEquals(listOf("There is one mistake. Write the sentence correctly."), InstructionHelp.lines(e, "C1"))
    }

    @Test
    fun aWrongAnswerShowsOneReasonAndKeepsTheRest() {
        val r = FeedbackReasons.of(listOf("First.", "Second."), "Third.", right = false)
        assertEquals("First.", r.shown)
        assertEquals(listOf("Second.", "Third."), r.more)
        assertEquals("Third.", FeedbackReasons.of(emptyList(), "Third.", right = false).shown)
    }

    @Test
    fun aRightAnswerExplainsOnlyWhenAsked() {
        val r = FeedbackReasons.of(emptyList(), "Because.", right = true)
        assertNull(r.shown)
        assertEquals(listOf("Because."), r.more)
        assertEquals(FeedbackReasons(null, emptyList()), FeedbackReasons.of(emptyList(), " ", right = true))
    }

    @Test
    fun practiceStartsAtTheLearnersLevel() {
        val offered = listOf("A2", "B1", "B2", "C1")
        assertEquals("A2", StartLevel.fit("A1", offered))
        assertEquals("B2", StartLevel.fit("B2", offered))
        assertEquals("B1", StartLevel.fit("B2", listOf("A2", "B1", "C1")))
    }

    @Test
    fun theExamStaysOutOfABeginnersWay() {
        assertFalse(StartLevel.examMatters("A1", 0L))
        assertTrue(StartLevel.examMatters("A1", 20_000L))
        assertTrue(StartLevel.examMatters("B1", 0L))
    }

    @Test
    fun `an instruction leaves out the stage and the authors' notes`() {
        assertEquals("Scegli la forma giusta.", InstructionHelp.plain("Riscaldamento: scegli la forma giusta (b2-05)."))
        assertEquals("Scegli il connettivo.", InstructionHelp.plain("Riscaldamento (c1-09): scegli il connettivo."))
        assertEquals("Ascolta e scrivi.", InstructionHelp.plain("Ascolta e scrivi."))
        assertEquals("Completa (essere).", InstructionHelp.plain("Riscaldamento: completa (essere)."))
    }
}
