package com.gleaped.italianlearning.domain.speech

/**
 * Prepares a recorded answer of a minute or two for the on-device recognisers, which want 16 kHz
 * mono sound and at most about half a minute of it at a time. Pure Kotlin.
 */
object LongRecording {
    const val RATE = 16_000

    /** Whisper hears 30 seconds at once; a piece stays clearly under that. */
    const val MAX_SECONDS = 25

    /** The end of a piece is looked for in its last seconds, where the speaker is quietest. */
    private const val SEARCH_SECONDS = 9
    private const val WINDOW = RATE * 3 / 10

    /** Interleaved 16-bit sound at [rate] with [channels] channels, as mono between -1 and 1 at [target] hertz. */
    fun toMono(pcm: ShortArray, rate: Int, channels: Int, target: Int = RATE): FloatArray {
        require(rate > 0 && channels > 0)
        val frames = pcm.size / channels
        val size = (frames.toLong() * target / rate).toInt()
        val out = FloatArray(size)
        for (i in 0 until size) {
            // The average of the source frames each new sample covers, which also keeps high hiss from folding back.
            val from = (i.toLong() * rate / target).toInt()
            val to = ((i + 1L) * rate / target).toInt().coerceIn(from + 1, maxOf(frames, from + 1))
            var sum = 0f
            var count = 0
            for (f in from until minOf(to, frames)) {
                for (c in 0 until channels) sum += pcm[f * channels + c]
                count += channels
            }
            out[i] = if (count == 0) 0f else sum / count / 32_768f
        }
        return out
    }

    /** [samples] in pieces of at most [MAX_SECONDS], cut where the speaker pauses, so that no word is split. */
    fun pieces(samples: FloatArray): List<FloatArray> {
        val max = MAX_SECONDS * RATE
        val out = ArrayList<FloatArray>()
        var start = 0
        while (samples.size - start > max) {
            val cut = quietest(samples, start + max - SEARCH_SECONDS * RATE, start + max)
            out += samples.copyOfRange(start, cut)
            start = cut
        }
        if (start < samples.size) out += samples.copyOfRange(start, samples.size)
        return out
    }

    /** The middle of the quietest moment between [from] and [to]. */
    private fun quietest(samples: FloatArray, from: Int, to: Int): Int {
        var best = to - WINDOW
        var least = Float.MAX_VALUE
        var at = from
        while (at + WINDOW <= to) {
            var energy = 0f
            for (i in at until at + WINDOW) energy += samples[i] * samples[i]
            if (energy < least) {
                least = energy
                best = at
            }
            at += WINDOW / 3
        }
        return best + WINDOW / 2
    }
}
