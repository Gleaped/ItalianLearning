package com.gleaped.italianlearning.domain.speech

import kotlin.math.max

/** Tidies the text Whisper returns. */
object WhisperText {
    private val tags = Regex("""\[[^\]]*]|\([^)]*\)|\*[^*]*\*""")
    private val spaces = Regex("""[\s\u00a0\u2000-\u200a\u202f\u205f\u3000]+""")

    /** Whisper marks non-speech as "[BLANK_AUDIO]", "(musica)" and the like; those are not words. */
    fun clean(raw: String): String = raw.replace(tags, " ").replace(spaces, " ").trim()
}

/**
 * How long the microphone waits while the learner thinks. A sentence that is only repeated is over at the first
 * pause; an answer of one's own is looked for word by word, and half a sentence must not be taken for the whole.
 */
enum class Patience(val silenceMs: Int, val maxMs: Int) {
    REPEATING(1_300, 30_000),
    TALKING(2_200, 45_000),
    THINKING(4_000, 90_000),
    ;

    /** Android's own recogniser stops at the first pause whatever it is asked, so its results are joined into one answer. */
    val joins: Boolean get() = this == THINKING
}

/**
 * Decides when to stop listening from the loudness (RMS, 0 to 1) of consecutive audio frames:
 * after speech has begun and then fallen quiet for [silenceMs], when nothing is said for
 * [noSpeechMs], or at [maxMs].
 */
class Endpointer(
    private val frameMs: Int = 100,
    private val silenceMs: Int = 1_300,
    private val noSpeechMs: Int = 8_000,
    private val maxMs: Int = 30_000,
    private val minThreshold: Double = 0.012,
) {
    enum class Decision { CONTINUE, STOP_AFTER_SPEECH, STOP_NO_SPEECH, STOP_MAX }

    private var frames = 0
    private var noiseFloor = 0.0
    private var speechFrames = 0
    private var quietRun = 0

    /** Frames of speech heard so far. */
    val speechMillis: Int get() = speechFrames * frameMs

    /** Quiet frames at the end of what was heard; the caller may trim them. */
    val trailingQuietFrames: Int get() = quietRun

    val heardSpeech: Boolean get() = speechMillis >= MIN_SPEECH_MS

    fun onFrame(rms: Double): Decision {
        frames++
        val threshold = max(minThreshold, noiseFloor * 3.0)
        if (rms > threshold) {
            speechFrames++
            quietRun = 0
        } else {
            quietRun++
            // The room's background level, learned only from frames that were not speech.
            noiseFloor = if (noiseFloor == 0.0) rms else noiseFloor * 0.9 + rms * 0.1
        }
        val elapsed = frames * frameMs
        return when {
            elapsed >= maxMs -> Decision.STOP_MAX
            heardSpeech && quietRun * frameMs >= silenceMs -> Decision.STOP_AFTER_SPEECH
            !heardSpeech && elapsed >= noSpeechMs -> Decision.STOP_NO_SPEECH
            else -> Decision.CONTINUE
        }
    }

    companion object {
        /** Less than this much speech is treated as noise, which Whisper would otherwise "transcribe". */
        const val MIN_SPEECH_MS = 300
    }
}

/** Speed settings for whisper.cpp on a phone CPU. Pure Kotlin so they can be unit-tested. */
object WhisperTuning {
    /** Whisper's encoder sees audio in 20 ms frames, 1500 of them for its full 30 s window. */
    private const val SAMPLES_PER_FRAME = 320
    private const val FULL_CTX = 1500

    /**
     * Encoder window for [sampleCount] samples at 16 kHz: the audio's own length plus about 2.5 s of
     * margin, rounded up to a multiple of 64, and never under about 10 s. Encoding a 4 s answer this way
     * costs around a third of the full 30 s window; much smaller windows start to cost accuracy.
     */
    fun audioCtx(sampleCount: Int): Int {
        val frames = (sampleCount + SAMPLES_PER_FRAME - 1) / SAMPLES_PER_FRAME
        val padded = ((frames + 128 + 63) / 64) * 64
        val ctx = max(MIN_CTX, padded)
        return if (ctx >= FULL_CTX) 0 else ctx
    }

    private const val MIN_CTX = 512

    /**
     * Threads for whisper.cpp from each core's maximum frequency. ggml splits every step evenly between
     * threads, so a slow little core holds the fast ones back: use the big cores only (at least two,
     * at most four). The Realme 7 has 2 fast Cortex-A76 cores and 6 Cortex-A55 cores, so it gets 2.
     */
    fun threads(maxFreqsKhz: List<Long>, availableProcessors: Int): Int {
        val known = maxFreqsKhz.filter { it > 0 }
        if (known.isEmpty() || known.distinct().size == 1) return availableProcessors.coerceIn(2, 4)
        val slowest = known.min()
        return known.count { it > slowest }.coerceIn(2, 4)
    }

    /**
     * Whether the CPU has the ARMv8.2 dot-product and half-precision vector instructions the native
     * library is built for, from the "Features" line of /proc/cpuinfo. Without them it would crash.
     */
    fun cpuSupported(cpuinfo: String): Boolean {
        val features = cpuinfo.lineSequence()
            .filter { it.trimStart().startsWith("Features", ignoreCase = true) }
            .map { line -> line.substringAfter(':').trim().split(Regex("\\s+")).toSet() }
            .toList()
        if (features.isEmpty()) return false
        // Every core must have them, since the thread can run on any core.
        return features.all { "asimddp" in it && "asimdhp" in it }
    }

    /**
     * A short Italian prompt that tells Whisper what kind of text to expect: Italian spelling with
     * accents and apostrophes, and numbers written as words, the way the app's answers are written.
     */
    const val PROMPT = "Ciao! Sì, è vero: c'è un caffè. Ho ventitré anni e tre fratelli. Dov'è la stazione?"
}
