package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.backup.BackupCodec
import com.gleaped.italianlearning.domain.feedback.ErrorKind
import com.gleaped.italianlearning.domain.feedback.MistakeNotebook
import com.gleaped.italianlearning.domain.feedback.NotedMistake
import com.gleaped.italianlearning.domain.writing.NoteKind
import com.gleaped.italianlearning.domain.writing.WritingNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MistakeNotebookTest {
    private fun mistake(day: Long, topic: String?) = NotedMistake(day, ErrorKind.ENDING, "è", "sia", "Penso che sia tardi.", "After “Penso che” the congiuntivo.", topic)

    @Test fun roundTrip() {
        val all = listOf(mistake(1, "congiuntivo-uso"), mistake(2, null).copy(given = "", fixed = true))
        assertEquals(all, MistakeNotebook.parse(MistakeNotebook.serialize(all)))
    }

    @Test fun lineBreaksAndDamageDoNotSpread() {
        val odd = mistake(1, null).copy(sentence = "Una\triga\ndue")
        assertEquals("Una riga due", MistakeNotebook.parse(MistakeNotebook.serialize(listOf(odd)) + "\nnonsense").single().sentence)
        assertTrue(MistakeNotebook.parse(null).isEmpty())
    }

    @Test fun patternsNeedTwoRecentSlips() {
        val all = listOf(mistake(10, "articoli"), mistake(60, "articoli"), mistake(61, "congiuntivo-uso"), mistake(62, "congiuntivo-uso"), mistake(63, null), mistake(64, null))
        val patterns = MistakeNotebook.patterns(all, today = 65)
        assertEquals(listOf("congiuntivo-uso" to 2), patterns.map { it.topicId to it.count })
    }

    @Test fun slipsOfOneAnswerStandTogether() {
        val first = mistake(1, null)
        val second = first.copy(why = "Another reason.")
        val later = first.copy(epochDay = 2)
        assertEquals(listOf(listOf(later), listOf(first, second)), MistakeNotebook.answers(listOf(first, second, later)))
    }

    @Test fun isBackedUp() = assertTrue("mistakes.txt" in BackupCodec.SIDE_FILES)

    @Test
    fun slipsInTheLearnersOwnWordsAreKeptOnceADay() {
        val slip = WritingNote(NoteKind.PATTERN, "“andare” takes “essere”.", "ho andato", "passato-prossimo")
        val own = MistakeNotebook.own(slip, 70)!!
        assertEquals("ho andato", own.given)
        assertEquals("passato-prossimo", own.topicId)
        assertEquals(null, MistakeNotebook.own(WritingNote(NoteKind.STYLE, "Few linking words."), 70))
        assertEquals(listOf(own), MistakeNotebook.parse(MistakeNotebook.serialize(listOf(own))))
        assertTrue(MistakeNotebook.unseen(listOf(own), listOf(own)).isEmpty())
        assertEquals(1, MistakeNotebook.unseen(listOf(own), listOf(own.copy(epochDay = 71))).size)
        // Two slips without a sentence are two entries, not one answer.
        assertEquals(2, MistakeNotebook.answers(listOf(own, own.copy(given = "ho venuto", why = "“venire” takes “essere”."))).size)
    }
}
