package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.oral.SpokenAnswer
import com.gleaped.italianlearning.domain.speech.LongRecording
import com.gleaped.italianlearning.domain.writing.Structure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LongRecordingTest {
    private val rate = LongRecording.RATE

    @Test
    fun stereoAt44kBecomesMonoAt16k() {
        // One second: left at half volume, right silent.
        val pcm = ShortArray(44_100 * 2) { if (it % 2 == 0) 16_384 else 0 }
        val out = LongRecording.toMono16k(pcm, 44_100, 2)
        assertEquals(16_000, out.size)
        out.forEach { assertEquals(0.25f, it, 0.001f) }
        assertEquals(0, LongRecording.toMono16k(ShortArray(0), 44_100, 1).size)
    }

    @Test
    fun aShortAnswerStaysWhole() {
        assertEquals(1, LongRecording.pieces(FloatArray(20 * rate) { 0.5f }).size)
        assertTrue(LongRecording.pieces(FloatArray(0)).isEmpty())
    }

    @Test
    fun aLongAnswerIsCutInItsPausesAndNothingIsLost() {
        // Speaking all along, with one-second pauses after 20 and 41 seconds.
        val samples = FloatArray(60 * rate) { i ->
            val second = i / rate
            if (second == 20 || second == 41) 0f else 0.5f
        }
        val pieces = LongRecording.pieces(samples)
        assertEquals(3, pieces.size)
        assertEquals(samples.size, pieces.sumOf { it.size })
        assertEquals(20, pieces[0].size / rate)
        assertEquals(41, (pieces[0].size + pieces[1].size) / rate)
        pieces.forEach { assertTrue(it.size <= LongRecording.MAX_SECONDS * rate) }
    }

    @Test
    fun aSpokenAnswerNamesWhatHeldItTogether() {
        val a = SpokenAnswer.of("Secondo me è una buona idea, però se avessi tempo andrei a piedi, quindi non so.", 30)
        assertEquals(16, a.words)
        assertEquals(32, a.pace)
        assertTrue("però" in a.connectors && "quindi" in a.connectors)
        assertTrue(Structure.IPOTETICO in a.structures)
        assertNull(SpokenAnswer.of("Sì, certo.", 4).pace)
        assertTrue(SpokenAnswer.of("Ieri ho andato al mare. Io sono 30 anni.", null).slips.isNotEmpty())
    }
}
