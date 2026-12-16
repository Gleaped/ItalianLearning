package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.feedback.SecondChance
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecondChanceTest {
    @Test
    fun hintNamesLengthAndFirstLetterButNotTheAnswer() {
        val h = SecondChance.hint("Sono andato")
        assertTrue(h.contains("2 words"))
        assertTrue(h.contains("“s”"))
        assertFalse(h.contains("Sono andato"))
    }

    @Test
    fun hintHandlesOneWordAndMissingAnswer() {
        assertTrue(SecondChance.hint("andò").contains("one word"))
        assertTrue(SecondChance.hint(null).startsWith("Not quite"))
        assertTrue(SecondChance.hint("   ").startsWith("Not quite"))
    }

    @Test
    fun offeredOnlyForFirstWrongTypedAnswerInTheMainRound() {
        assertTrue(SecondChance.offered(wrong = true, typed = true, inReAskRound = false, alreadyTried = false))
        assertFalse(SecondChance.offered(wrong = false, typed = true, inReAskRound = false, alreadyTried = false))
        assertFalse(SecondChance.offered(wrong = true, typed = false, inReAskRound = false, alreadyTried = false))
        assertFalse(SecondChance.offered(wrong = true, typed = true, inReAskRound = true, alreadyTried = false))
        assertFalse(SecondChance.offered(wrong = true, typed = true, inReAskRound = false, alreadyTried = true))
    }
}
