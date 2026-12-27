package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.LivePieces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePiecesTest {
    private val rate = 1_000
    private val frame = 100

    /** Feeds [seconds] of sound at [level]; returns the lengths, in seconds, of the pieces that came out. */
    private fun LivePieces.hear(seconds: Double, level: Float): List<Double> =
        (0 until (seconds * 10).toInt()).mapNotNull { add(FloatArray(frame) { i -> if (i % 2 == 0) level else -level }) }.map { it.size / rate.toDouble() }

    private fun pieces() = LivePieces(rate, frame).apply { hear(1.0, QUIET) }

    @Test
    fun aSentenceComesOutAtThePauseAfterIt() {
        val p = pieces()
        assertTrue(p.hear(4.0, VOICE).isEmpty())
        val out = p.hear(1.0, QUIET)
        assertEquals(1, out.size)
        assertEquals(4.9, out.single(), 0.11)
    }

    @Test
    fun aWordAloneWaitsForALongerPause() {
        val p = pieces()
        p.hear(0.6, VOICE)
        assertTrue(p.hear(0.6, QUIET).isEmpty())
        assertEquals(1, p.hear(0.4, QUIET).size)
    }

    @Test
    fun whoNeverPausesIsCutWhereItIsQuietest() {
        val p = pieces()
        assertTrue(p.hear(9.0, VOICE).isEmpty())
        p.hear(0.2, VOICE / 4)
        val out = p.hear(4.0, VOICE)
        assertEquals(1, out.size)
        // In the middle of the dip, 9 seconds in, with the lead of half a second before the first word.
        assertEquals(9.6, out.single(), 0.11)
        // Nothing is lost: the rest is there when listening ends.
        assertEquals(4.1, p.rest()!!.size / rate.toDouble(), 0.11)
    }

    @Test
    fun silenceAndClicksGiveNothing() {
        val p = pieces()
        assertTrue(p.hear(30.0, QUIET).isEmpty())
        p.hear(0.1, VOICE)
        assertTrue(p.hear(5.0, QUIET).isEmpty())
        assertNull(p.rest())
    }

    @Test
    fun aRoomThatGrowsLouderIsLearned() {
        val p = pieces()
        p.hear(60.0, 0.02f)
        p.rest()
        assertTrue(p.hear(20.0, 0.02f).isEmpty())
        p.hear(4.0, VOICE)
        assertEquals(1, p.hear(1.0, 0.02f).size)
    }

    private companion object {
        const val QUIET = 0.001f
        const val VOICE = 0.1f
    }
}
