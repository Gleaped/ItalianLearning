package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.progress.TalkDay
import com.gleaped.italianlearning.domain.progress.TalkLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TalkLogTest {
    @Test
    fun wordsAddUpByDay() {
        var days = TalkLog.add(emptyList(), "Ieri sono andato al mare", 100)
        days = TalkLog.add(days, "L'acqua era fredda!", 100)
        days = TalkLog.add(days, "Sì", 101)
        days = TalkLog.add(days, "…", 101)
        assertEquals(listOf(TalkDay(100, 2, 9, 5), TalkDay(101, 1, 1, 1)), days)
        assertEquals(days, TalkLog.parse(TalkLog.serialize(days)))
    }

    @Test
    fun theWeekAndTheMonths() {
        val s = TalkLog.summary(listOf(TalkDay(50, 40, 200, 9), TalkDay(94, 20, 140, 12), TalkDay(99, 20, 180, 21)), 100)
        assertEquals(520, s.words)
        assertEquals(320, s.week)
        assertEquals(21, s.longest)
        assertEquals(8.0, s.perTurn!!, 0.01)
        assertEquals(5.0, s.perTurnBefore!!, 0.01)
        assertNull(TalkLog.summary(listOf(TalkDay(100, 3, 20, 9)), 100).perTurn)
    }

    @Test
    fun aDamagedLineIsLeftOut() = assertEquals(listOf(TalkDay(5, 1, 2, 2)), TalkLog.parse("x\n5 1 2 2\n5 1\n-1 2 3 4"))
}
