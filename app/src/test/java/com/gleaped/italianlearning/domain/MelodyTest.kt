package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.Melody
import com.gleaped.italianlearning.domain.speech.TakeLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MelodyTest {
    private val rate = 16_000

    /** A buzzing voice that holds [from] Hz and then glides to [to] over the last third of a second. */
    private fun voice(from: Double, to: Double, seconds: Double = 1.4, loud: Double = 0.2): FloatArray {
        val size = (rate * seconds).toInt()
        val glide = rate / 3
        var phase = 0.0
        return FloatArray(size) { i ->
            val left = size - i
            val hz = if (left > glide) from else to + (from - to) * left / glide
            phase += 2 * PI * hz / rate
            (loud * (1..5).sumOf { sin(phase * it) / it }).toFloat()
        }
    }

    @Test
    fun theEndOfTheVoiceIsHeard() {
        for (low in listOf(110.0, 210.0)) {
            assertEquals(Melody.End.RISES, Melody.end(voice(low, low * 1.6), rate))
            assertEquals(Melody.End.FALLS, Melody.end(voice(low, low * 0.62), rate))
            assertNull(Melody.end(voice(low, low), rate))
        }
        assertNull(Melody.end(FloatArray(rate), rate))
        assertNull(Melody.end(FloatArray(10), rate))
    }

    @Test
    fun onlyYesNoQuestionsHaveToRise() {
        listOf("Parte domani?", "Ti piace il caffè?", "Mi può aiutare?").forEach { assertTrue(it, Melody.yesNoQuestion(it)) }
        listOf("Parte domani.", "Dove abiti?", "Da quando studi italiano?", "Vuoi un tè o un caffè?", "Va bene. Vieni?", "Scusi?", "Cos'è?").forEach { assertFalse(it, Melody.yesNoQuestion(it)) }
    }

    @Test
    fun theRemarkComesOnlyWhenTheModelRises() {
        val up = voice(200.0, 320.0)
        val down = voice(120.0, 75.0)
        assertTrue(TakeLook.of("Parte domani?", up, down, rate)!!.melody!!.contains("goes down"))
        assertTrue(TakeLook.of("Parte domani?", up, up, rate)!!.melody!!.contains("goes up"))
        assertNull(TakeLook.of("Parte domani?", down, down, rate)!!.melody)
        assertNull(TakeLook.of("Dove abiti?", up, down, rate)!!.melody)
        assertNull(TakeLook.of("Parte domani?", up, FloatArray(rate), rate))
    }

    @Test
    fun silenceAroundTheVoiceIsCutOff() {
        val padded = FloatArray(rate) + voice(150.0, 150.0, seconds = 1.0) + FloatArray(rate / 2)
        val bars = TakeLook.bars(padded, rate)
        assertEquals(20, bars.size)
        assertEquals(1f, bars.max(), 0.001f)
    }
}
