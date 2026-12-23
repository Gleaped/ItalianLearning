package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.progress.CTestScore
import com.gleaped.italianlearning.domain.progress.MonthlyLook
import com.gleaped.italianlearning.domain.progress.MonthlyLook.Kind
import com.gleaped.italianlearning.domain.progress.VoiceTake
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthlyLookTest {
    private val today = 20_000L
    private fun take(daysAgo: Long) = VoiceTake(today - daysAgo, "take-${today - daysAgo}.m4a")
    private fun score(daysAgo: Long) = CTestScore(today - daysAgo, "B1", 12, 20)

    @Test
    fun nothingIsAskedOfSomeoneWhoNeverStarted() {
        assertNull(MonthlyLook.due(emptyList(), emptyList(), today, 0))
    }

    @Test
    fun aMonthLaterTheVoiceComesFirstAndThenTheTest() {
        assertEquals(Kind.VOICE, MonthlyLook.due(listOf(take(28)), listOf(score(40)), today, 0))
        assertEquals(Kind.C_TEST, MonthlyLook.due(listOf(take(3)), listOf(score(40)), today, 0))
        assertNull(MonthlyLook.due(listOf(take(27)), listOf(score(27)), today, 0))
    }

    @Test
    fun onlyTheLatestTakeCounts() {
        assertNull(MonthlyLook.due(listOf(take(90), take(5)), emptyList(), today, 0))
    }

    @Test
    fun notNowKeepsItQuietForTwoWeeks() {
        assertNull(MonthlyLook.due(listOf(take(60)), emptyList(), today, today - 13))
        assertEquals(Kind.VOICE, MonthlyLook.due(listOf(take(60)), emptyList(), today, today - 14))
    }
}
