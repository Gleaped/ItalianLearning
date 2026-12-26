package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.DayWord
import com.gleaped.italianlearning.domain.practice.EveningWords
import com.gleaped.italianlearning.domain.reminders.ReminderComposer
import com.gleaped.italianlearning.domain.reminders.ReminderTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EveningWordsTest {
    private fun word(front: String, back: String = "x", missed: Boolean = false) = DayWord(front, back, null, missed)

    @Test
    fun missedWordsComeFirstAndTheRoundStaysShort() {
        val words = List(12) { word("w$it") } + word("persa", missed = true)
        val round = EveningWords.pick(words)
        assertEquals(EveningWords.MAX, round.size)
        assertEquals("persa", round.first().front)
        assertTrue(EveningWords.pick(words.take(2)).isEmpty())
        // The same word twice is one word.
        assertTrue(EveningWords.pick(listOf(word("la casa"), word("La casa"), word("il pane"))).isEmpty())
    }

    @Test
    fun theReminderAsksAndDoesNotTell() {
        val words = listOf(word("scegliere", "to choose (sth)"), word("la notizia", "news; piece of news"), word("spiegare", "to explain"), word("il muro", "wall"))
        val reminder = ReminderComposer.evening(words)
        assertEquals("Do you still know these in Italian? to choose · news · to explain", reminder.body)
        assertEquals(ReminderTarget.Evening, reminder.target)
        assertTrue(words.none { it.front in reminder.bigText })
    }
}
