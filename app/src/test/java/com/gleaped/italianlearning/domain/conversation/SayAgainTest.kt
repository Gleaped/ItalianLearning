package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.backup.BackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SayAgainTest {
    private fun repaired(text: String) = SayAgain.repaired(text, LearnerErrors.find(text))

    private val scene = Scenario(
        id = "t", level = "A1", title = "T", setting = "", partner = "Anna", goal = "", start = "a", partnerVoice = "woman",
        states = listOf(
            ConvState(id = "a", say = listOf("Dove sei andato ieri?"), hint = "h", model = "Sono andato al mare.", expect = listOf(Branch(match = listOf("andato", "mare"), next = "b"))),
            ConvState(id = "b", say = listOf("Con chi?"), hint = "h", model = "Con mia sorella.", expect = listOf(Branch(match = listOf("sorella"), next = "z")), otherwise = "z"),
            ConvState(id = "z", say = listOf("Ciao!"), end = true, goal = true),
        ),
    )

    @Test fun theWholeAnswerIsPutRight() {
        assertEquals("Ieri sono andato al mare.", repaired("ieri ho andato al mare"))
        assertEquals("Ho 30 anni e ho fame.", repaired("Sono 30 anni e sono fame"))
        assertEquals("Mi piacciono i gatti!", repaired("Mi piace i gatti!"))
    }

    @Test fun aSlipThatCannotBeFoundGivesTheRightWords() {
        assertEquals("Un amico.", SayAgain.repaired("uno, amico", LearnerErrors.find("uno amico")))
    }

    @Test fun aLongAnswerIsCutToThePart() {
        val long = "Allora ti racconto tutto dall'inizio perché è una storia lunga, ieri ho andato al mare con la mia famiglia, poi abbiamo mangiato"
        assertEquals("Ieri sono andato al mare con la mia famiglia.", repaired(long))
    }

    @Test fun theDebriefHoldsSlipsThenStuckQuestions() {
        val e = ConversationEngine(scene)
        e.open()
        e.respond(listOf("Ieri ho andato al mare"))
        e.respond(emptyList(), skipped = true)
        val (slip, stuck) = e.debrief().secondGoes
        assertEquals(SecondGo("Dove sei andato ieri?", "ho andato", "Ieri sono andato al mare.", "sono andato", manVoice = false), slip)
        assertEquals("Con chi?", stuck.question)
        assertNull(stuck.said)
        assertNull(e.debrief().wellSaid)
    }

    @Test fun aGoodAnswerIsQuoted() {
        val e = ConversationEngine(scene)
        e.open()
        e.respond(listOf("Ieri sono andato al mare"))
        assertEquals("Ieri sono andato al mare", e.debrief().wellSaid)
        assertTrue(e.debrief().secondGoes.isEmpty())
    }

    private fun go(n: Int) = SecondGo("Domanda $n?", "x", "Risposta $n.", "risposta", manVoice = n % 2 == 0)

    @Test fun answersComeBackOnAnotherDayTwoAtATime() {
        val kept = SayAgain.add(emptyList(), listOf(go(1), go(2), go(3)), today = 10)
        assertTrue(SayAgain.due(kept, 10).isEmpty())
        assertEquals(listOf(go(1), go(2)), SayAgain.due(kept, 11).map { it.go })
        val after = SayAgain.answered(kept, go(1), right = true, today = 11)
        assertEquals(listOf(go(2), go(3)), SayAgain.due(after, 12).map { it.go })
    }

    @Test fun twoRightDaysOrFourAsksEndIt() {
        val kept = SayAgain.add(emptyList(), listOf(go(1)), today = 10)
        val once = SayAgain.answered(kept, go(1), true, 11)
        assertEquals(1, once.size)
        assertTrue(SayAgain.answered(once, go(1), true, 12).isEmpty())
        assertTrue((11L..14L).fold(kept) { k, day -> SayAgain.answered(k, go(1), false, day) }.isEmpty())
    }

    @Test fun keptInAFileAndInBackups() {
        val kept = SayAgain.answered(SayAgain.add(emptyList(), listOf(go(1), go(2).copy(said = null, focus = null)), 10), go(1), true, 11)
        assertEquals(kept, SayAgain.parse(SayAgain.serialize(kept) + "\nbroken"))
        assertTrue("say_again.txt" in BackupCodec.SIDE_FILES && "say_again.txt" in BackupCodec.PROGRESS_FILES)
    }
}
