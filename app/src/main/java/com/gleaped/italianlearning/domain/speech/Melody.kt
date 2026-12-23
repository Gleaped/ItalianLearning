package com.gleaped.italianlearning.domain.speech

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Where the voice goes at the end of a sentence. "Parte domani" and "Parte domani?" have the same words:
 * only the melody tells them apart. Pure Kotlin, on mono samples from -1 to 1.
 */
object Melody {
    enum class End { RISES, FALLS }

    /** How the voice in [samples] ends; null when it stays level or there is too little voice to tell. */
    fun end(samples: FloatArray, sampleRate: Int): End? {
        val pitch = pitches(samples, sampleRate)
        val voiced = pitch.filter { it > 0f }
        if (voiced.size < MIN_VOICED) return null
        val middle = voiced.sorted()[voiced.size / 2]
        val tail = voiced.takeLast(TAIL).map { semitones(it, middle) }.sorted()
        val last = tail[tail.size / 2]
        return when {
            last >= CLEAR_RISE -> End.RISES
            last <= CLEAR_FALL -> End.FALLS
            else -> null
        }
    }

    /** True for a question that a yes or a no answers: those rise. "Dove abiti?" and its kind may fall. */
    fun yesNoQuestion(text: String): Boolean {
        val said = text.trim()
        if (!said.endsWith("?") || said.dropLast(1).any { it in ".!?…:;" }) return false
        val words = WORD.findAll(said.lowercase().replace('’', '\'')).map { it.value }.toList()
        return words.size >= 2 && words.none { it in ASKING } && " o " !in said.lowercase()
    }

    private fun semitones(hz: Float, from: Float): Double = 12 * ln(hz.toDouble() / from) / ln(2.0)

    /** The pitch of each hundredth of a second in Hz; 0 where there is no voice. */
    internal fun pitches(samples: FloatArray, sampleRate: Int): FloatArray {
        // Speech pitch needs no more than about 8 kHz, and the work grows with the square of the rate.
        val step = maxOf(1, sampleRate / 8_000)
        val rate = sampleRate / step
        val x = FloatArray(samples.size / step) { i -> var s = 0f; for (k in 0 until step) s += samples[i * step + k]; s / step }
        val shortest = rate / MAX_HZ
        val longest = rate / MIN_HZ
        val window = longest * 2
        val hop = rate / 100
        if (x.size < window + longest) return FloatArray(0)
        val loud = sqrt(x.fold(0.0) { a, v -> a + v * v } / x.size)
        val raw = FloatArray((x.size - window - longest) / hop + 1) { f ->
            val from = f * hop
            var energy = 0.0
            for (i in from until from + window) energy += x[i] * x[i]
            if (sqrt(energy / window) < loud * QUIET) return@FloatArray 0f
            var best = 0.0
            val scores = DoubleArray(longest + 1)
            for (lag in shortest..longest) {
                var cross = 0.0
                var other = 0.0
                for (i in from until from + window) {
                    cross += x[i] * x[i + lag]
                    other += x[i + lag] * x[i + lag]
                }
                scores[lag] = cross / sqrt(energy * other + 1e-12)
                if (scores[lag] > best) best = scores[lag]
            }
            if (best < CERTAIN) return@FloatArray 0f
            // The shortest lag that is nearly as good: a longer one would be an octave too low.
            val lag = (shortest + 1 until longest).firstOrNull { scores[it] >= best * NEARLY && scores[it] >= scores[it - 1] && scores[it] >= scores[it + 1] } ?: return@FloatArray 0f
            rate.toFloat() / lag
        }
        // A single stray frame is not a note.
        return FloatArray(raw.size) { i ->
            val around = (i - 2..i + 2).mapNotNull { raw.getOrNull(it) }.filter { it > 0f }.sorted()
            if (raw[i] == 0f || around.size < 3) 0f else around[around.size / 2]
        }
    }

    private const val MIN_HZ = 65
    private const val MAX_HZ = 480
    private const val MIN_VOICED = 25
    private const val TAIL = 8
    private const val QUIET = 0.12
    private const val CERTAIN = 0.55
    private const val NEARLY = 0.9
    private const val CLEAR_RISE = 3.0
    private const val CLEAR_FALL = -3.0
    private val WORD = Regex("[\\p{L}']+")
    private val ASKING = setOf(
        "chi", "che", "cosa", "cos'è", "cos'era", "come", "com'è", "com'era", "dove", "dov'è", "dov'era", "quando", "quand'è", "quanto", "quanta", "quanti", "quante", "quant'è", "quale", "quali", "qual", "perché",
    )
}
