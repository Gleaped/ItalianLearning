package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.Fluency
import com.gleaped.italianlearning.domain.practice.FluencyMeasure
import com.gleaped.italianlearning.domain.practice.FluencySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FluencyTest {
    private fun frames(vararg runs: Pair<Int, Int>): List<Int> = runs.flatMap { (level, n) -> List(n) { level } }

    @Test
    fun silenceIsNoSpeech() {
        val m = Fluency.measure(frames(200 to 100))
        assertEquals(0, m.seconds)
        assertEquals(0, m.speakingShare)
    }

    @Test
    fun leadInIsIgnoredAndShortGapsAreSpeech() {
        // 2 s of quiet before starting, then 5 s of speech with 0.2 s gaps between words.
        val words = (1..10).flatMap { frames(6000 to 3, 300 to 2) }
        val m = Fluency.measure(frames(300 to 20) + words)
        assertEquals(5, m.seconds)
        assertEquals(0, m.longPauses)
        // Only the trailing 0.2 s after the last word is not speech.
        assertEquals(96, m.speakingShare)
    }

    @Test
    fun longSilencesBetweenWordsAreCounted() {
        val m = Fluency.measure(frames(6000 to 20, 300 to 20, 6000 to 20, 300 to 30, 6000 to 10))
        assertEquals(2, m.longPauses)
        assertEquals(3.0, m.longestPause, 0.001)
        assertEquals(10, m.seconds)
        assertEquals(50, m.speakingShare)
        assertEquals(12.0, m.pausesPerMinute, 0.001)
    }

    @Test
    fun aNoisyRoomRaisesTheThreshold() {
        // Background at 2000 would count as speech with a fixed cut; speech at 9000 still does.
        val m = Fluency.measure(frames(2000 to 30, 9000 to 30, 2000 to 30, 9000 to 10))
        assertEquals(1, m.longPauses)
    }

    @Test
    fun sessionsRoundTrip() {
        val s = listOf(FluencySession(20000, listOf(FluencyMeasure(118, 62, 5, 3.4), FluencyMeasure(88, 70, 3, 2.1), FluencyMeasure(59, 78, 1, 1.6))))
        assertEquals(s, Fluency.parse(Fluency.serialize(s) + "\nnonsense\n12,1:2"))
    }

    @Test
    fun verdictComparesFirstAndLast() {
        assertNull(Fluency.verdict(listOf(FluencyMeasure(100, 60, 4, 2.0))))
        val v = Fluency.verdict(listOf(FluencyMeasure(120, 60, 6, 3.0), FluencyMeasure(60, 75, 1, 1.5)))
        assertNotNull(v)
        assertEquals(true, v!!.startsWith("More speech and fewer"))
    }

    @Test
    fun speakingWithoutStoppingIsNotTakenForNoise() {
        // Nine seconds of speech at changing loudness, with one quiet frame in ten between words.
        val busy = (1..9).flatMap { frames(12000 to 3, 5000 to 4, 7000 to 2, 400 to 1) }
        val nonStop = Fluency.measure(busy)
        assertEquals(0, nonStop.longPauses)
        assertEquals(true, nonStop.speakingShare >= 95)
        // The same with a two-second stop after each three seconds must never score higher.
        val halting = Fluency.measure(busy.chunked(30).flatMap { it + frames(400 to 20) })
        assertEquals(true, halting.speakingShare < nonStop.speakingShare)
        assertEquals(2, halting.longPauses)
    }
}
