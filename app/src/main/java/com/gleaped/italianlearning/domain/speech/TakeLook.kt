package com.gleaped.italianlearning.domain.speech

import kotlin.math.sqrt

/**
 * What a learner can see of their own recording next to the model: how loud each moment is, on one
 * scale of time, and one remark on the melody of a question when it is safe to make one. A long
 * tt or pp shows as a gap, a strong syllable as a tall bar. Pure Kotlin.
 */
class TakeLook(val model: List<Float>, val mine: List<Float>, val melody: String?, val caption: String = "") {
    companion object {
        const val BARS_A_SECOND = 20

        /** Longer lines would be too fine to read on a phone. */
        const val MAX_SECONDS = 6

        /** Null when either recording holds next to nothing, or the line is too long to look at. */
        fun of(text: String, model: FloatArray, mine: FloatArray, sampleRate: Int): TakeLook? {
            val a = bars(model, sampleRate)
            val b = bars(mine, sampleRate)
            if (a.size < MIN_BARS || b.size < MIN_BARS || a.size > MAX_SECONDS * BARS_A_SECOND) return null
            return TakeLook(a, b.take(a.size * 3), melody(text, model, mine, sampleRate), ListenFor.look(text))
        }

        /** Loudness from 0 to 1, from the first sound to the last. */
        fun bars(samples: FloatArray, sampleRate: Int): List<Float> {
            val size = sampleRate / BARS_A_SECOND
            val loud = (0 until samples.size / size).map { i ->
                var sum = 0.0
                for (k in i * size until (i + 1) * size) sum += samples[k] * samples[k]
                sqrt(sum / size).toFloat()
            }
            val top = loud.maxOrNull()?.takeIf { it > SILENCE } ?: return emptyList()
            val scaled = loud.map { it / top }
            val first = scaled.indexOfFirst { it > EDGE }
            val last = scaled.indexOfLast { it > EDGE }
            return scaled.subList(first, last + 1)
        }

        /** Only when the model clearly goes up: some questions end low in good Italian too. */
        private fun melody(text: String, model: FloatArray, mine: FloatArray, sampleRate: Int): String? {
            if (!Melody.yesNoQuestion(text) || Melody.end(model, sampleRate) != Melody.End.RISES) return null
            return when (Melody.end(mine, sampleRate)) {
                Melody.End.RISES -> "Your voice goes up at the end, as in the model. It sounds like a question."
                Melody.End.FALLS -> "Your voice goes down at the end, so this sounds like a statement. In the model it goes up."
                null -> null
            }
        }

        private const val MIN_BARS = 6
        private const val SILENCE = 0.003f
        private const val EDGE = 0.08f
    }
}
