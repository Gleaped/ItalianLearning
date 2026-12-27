package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.writing.Diary
import com.gleaped.italianlearning.domain.writing.SavedWriting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryTest {
    private fun entry(day: Long) = SavedWriting(id = "d$day", exerciseId = Diary.idFor(day), prompt = "p", text = "t", savedAtMillis = 0)

    @Test
    fun spokenSentencesAreWrittenAsSentences() {
        assertEquals("Oggi sono stato al mare.", Diary.withSpoken("", "oggi sono stato al mare"))
        assertEquals("Ciao. È bello!", Diary.withSpoken("Ciao", "è bello!"))
        assertEquals("Ciao! Tutto bene.", Diary.withSpoken("Ciao! ", "tutto bene"))
        assertEquals("Ciao", Diary.withSpoken("Ciao", " "))
    }

    @Test
    fun everyLevelHasADozenQuestions() {
        Diary.LEVELS.forEach { level -> assertTrue(level, Diary.PROMPTS.count { it.level == level } >= 12) }
        assertEquals(Diary.PROMPTS.size, Diary.PROMPTS.map { it.italian }.toSet().size)
    }

    @Test
    fun questionsRotateByDayAndShift() {
        val a = Diary.promptFor(100, "B1")
        assertEquals(a, Diary.promptFor(100, "B1"))
        assertNotEquals(a, Diary.promptFor(101, "B1"))
        assertEquals(Diary.promptFor(101, "B1"), Diary.promptFor(100, "B1", shift = 1))
        assertEquals("B2", Diary.promptFor(5, "B2").level)
        assertTrue(Diary.promptFor(-3, "C1").level == "C1")
    }

    @Test
    fun countsSentencesLoosely() {
        assertEquals(3, Diary.sentenceCount("Ieri sono uscito. Ho visto Marco! Era felice"))
        assertEquals(0, Diary.sentenceCount("..."))
    }

    @Test
    fun streakEndsTodayOrYesterday() {
        assertEquals(3, Diary.streak(listOf(entry(10), entry(9), entry(8), entry(5)), today = 10))
        assertEquals(2, Diary.streak(listOf(entry(9), entry(8)), today = 10))
        assertEquals(0, Diary.streak(listOf(entry(7)), today = 10))
        assertEquals(10L, Diary.dayOf(entry(10)))
    }
}
