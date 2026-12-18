package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.progress.CTestHistory
import com.gleaped.italianlearning.domain.progress.CTestScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CTestHistoryTest {
    @Test
    fun levelsComeFromTheExerciseId() {
        assertEquals("B1", CTestHistory.levelOf("celi-14-l1-e02"))
        assertEquals("C1", CTestHistory.levelOf("celi-14-l3-e02"))
        assertNull(CTestHistory.levelOf("celi-13-l1-e02"))
        assertNull(CTestHistory.levelOf(null))
    }

    @Test
    fun roundTripsAndSkipsBadLines() {
        val scores = listOf(CTestScore(100, "B1", 18, 20), CTestScore(100, "B2", 12, 20))
        val text = CTestHistory.serialize(scores) + "\nrubbish\n101,A1,3,4\n102,B1,9,5"
        assertEquals(scores, CTestHistory.parse(text))
    }

    @Test
    fun latestAndChangePerLevel() {
        var s = emptyList<CTestScore>()
        s = CTestHistory.add(s, CTestScore(100, "B2", 10, 20))
        s = CTestHistory.add(s, CTestScore(128, "B2", 14, 20))
        s = CTestHistory.add(s, CTestScore(128, "B1", 19, 20))
        s = CTestHistory.add(s, CTestScore(128, "B1", 20, 20)) // same day, same level: replaces
        val levels = CTestHistory.levels(s)
        assertEquals(listOf("B1", "B2"), levels.map { it.level })
        assertEquals(100, levels[0].latest.percent)
        assertNull(levels[0].change)
        assertEquals(20, levels[1].change)
    }

    @Test
    fun retakeAfterFourWeeks() {
        assertNull(CTestHistory.daysUntilRetake(emptyList(), 200))
        val s = listOf(CTestScore(200, "B1", 10, 20))
        assertEquals(28L, CTestHistory.daysUntilRetake(s, 200))
        assertEquals(0L, CTestHistory.daysUntilRetake(s, 240))
    }
}
