package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.Followed
import com.gleaped.italianlearning.domain.practice.RealItalian
import com.gleaped.italianlearning.domain.practice.RealLog
import com.gleaped.italianlearning.domain.practice.RealOpen
import com.gleaped.italianlearning.domain.practice.RealSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RealItalianTest {
    private val text = File("src/main/assets/practice/vero.txt").readText()
    private val all = RealItalian.parse(text)

    private fun log(vararg heard: Pair<String, Followed>) =
        heard.foldIndexed(RealLog()) { i, l, (id, f) -> l.plus(RealSession(100L + i, id, 20, f)) }

    @Test
    fun everySourceIsReadWhole() {
        assertEquals(text.lines().count { it.startsWith("@") }, all.size)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        for (s in all) {
            assertTrue(s.id, s.level in RealItalian.LEVELS && s.about.isNotBlank() && s.ear.isNotBlank() && s.how.isNotBlank())
            assertTrue(s.id, s.address.startsWith("https://") && ' ' !in s.address)
            // The log is kept with these marks between its parts.
            assertFalse(s.id, s.id.any { it in ";|:" } || s.id == RealItalian.OTHER)
        }
        for (l in RealItalian.LEVELS) assertTrue(l, all.count { it.level == l } >= 3)
    }

    @Test
    fun suggestsTheLearnersLevelInDifferentKinds() {
        for (l in RealItalian.LEVELS) {
            val some = RealItalian.suggest(all, l, RealLog())
            assertEquals(3, some.size)
            assertEquals(l, some.first().level)
            assertEquals(3, some.map { it.id }.distinct().size)
        }
    }

    @Test
    fun easyThingsLeadUpAndLostOnesDown() {
        assertEquals("B2", RealItalian.aim("B1", log("skam" to Followed.ALL, "easy-podcast" to Followed.ALL), all))
        assertEquals("A2", RealItalian.aim("B1", log("skam" to Followed.LITTLE, "easy-podcast" to Followed.LITTLE), all))
        assertEquals("B1", RealItalian.aim("B1", log("skam" to Followed.MOST, "easy-podcast" to Followed.GIST), all))
        // Easy at A2 does not send a B1 learner to B2.
        assertEquals("B1", RealItalian.aim("B1", log("peppa" to Followed.ALL, "lucrezia" to Followed.ALL), all))
        // Never beyond one level from the learner's own, nor off the scale.
        assertEquals("B1", RealItalian.aim("A2", log("barbero" to Followed.ALL, "wilson" to Followed.ALL), all))
        assertEquals("A1", RealItalian.aim("A1", log("super-easy" to Followed.LITTLE, "coffee-break" to Followed.LITTLE), all))
        // A single one says nothing yet, and what is not in the list neither.
        assertEquals("B1", RealItalian.aim("B1", log("skam" to Followed.ALL, "altro" to Followed.ALL), all))
    }

    @Test
    fun staysWithAVoiceThatStillTeaches() {
        assertEquals("bordone", RealItalian.suggest(all, "B2", log("indagini" to Followed.MOST, "bordone" to Followed.GIST)).first().id)
        assertFalse(RealItalian.suggest(all, "B1", log("skam" to Followed.ALL)).first().id == "skam")
        assertFalse(RealItalian.suggest(all, "B1", log("skam" to Followed.LITTLE)).any { it.id == "skam" })
    }

    @Test
    fun theLogCountsAndSurvivesBeingKept() {
        var l = RealLog()
        repeat(250) { l = l.plus(RealSession(it.toLong(), "skam", 10, Followed.MOST)) }
        assertEquals(2500, l.minutes)
        assertEquals(70, l.week(249))
        assertEquals(l, RealLog.decode(l.encode()))
        assertEquals(RealLog(), RealLog.decode(""))
        assertEquals(RealLog(30), RealLog.decode("30|x;y|5;skam;a;2|5;skam;10;9"))
    }

    @Test
    fun guessesTheMinutes() {
        val open = RealOpen("skam", 1_000_000)
        assertEquals(open, RealOpen.decode(open.encode()))
        assertNull(RealOpen.decode(""))
        fun after(minutes: Int) = RealItalian.guess(open, open.since + minutes * 60_000L)
        assertEquals(5, after(1))
        assertEquals(25, after(24))
        assertEquals(20, after(600))
        assertEquals(5, RealItalian.guess(open, 0))
        assertEquals("45 min", RealItalian.hours(45))
        assertEquals("2 h", RealItalian.hours(120))
        assertEquals("1 h 5 min", RealItalian.hours(65))
    }
}
