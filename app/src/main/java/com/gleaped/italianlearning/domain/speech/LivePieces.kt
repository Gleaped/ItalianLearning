package com.gleaped.italianlearning.domain.speech

import kotlin.math.sqrt

/**
 * Cuts sound that never stops (the television, a talk) into pieces a recogniser can read while the next one is being
 * said: at the first short pause once there is enough to read, and in the quietest moment when nobody pauses. Quiet
 * stretches give nothing. Pure Kotlin.
 */
class LivePieces(
    private val rate: Int = LongRecording.RATE,
    private val frame: Int = rate / 10,
) {
    private val held = FloatArray(MAX_SECONDS * rate + frame)
    private var size = 0
    private var speech = 0
    private var quiet = 0

    /** How loud each frame held is, for finding the quietest place to cut. */
    private val loud = ArrayList<Float>()

    /** The room without voices, learned from the quieter frames. */
    private var floor = 0f

    /** Takes the next [frame] samples; returns a piece when one is complete. */
    fun add(samples: FloatArray): FloatArray? {
        require(samples.size == frame)
        var sum = 0f
        for (s in samples) sum += s * s
        val level = sqrt(sum / frame)
        // The floor falls at once and rises slowly, so that a room that grows louder is learned too.
        floor = if (floor == 0f || level < floor) level else floor * 1.01f + 0.00001f
        val voice = level > maxOf(QUIETEST_VOICE, floor * VOICE_OVER_ROOM)
        if (!voice && speech == 0) {
            // Before anybody speaks only the last moment is kept, for the first sound of a word.
            hold(samples, level)
            if (loud.size > LEAD_FRAMES) drop(loud.size - LEAD_FRAMES)
            return null
        }
        hold(samples, level)
        if (voice) {
            speech++
            quiet = 0
        } else {
            quiet++
        }
        val enough = loud.size * frame >= ENOUGH_SECONDS * rate
        return when {
            quiet >= LONG_PAUSE || enough && quiet >= SHORT_PAUSE -> take(loud.size)
            loud.size * frame >= MAX_SECONDS * rate -> take(quietest())
            else -> null
        }
    }

    /** What is left when listening ends. */
    fun rest(): FloatArray? = if (loud.isEmpty()) null else take(loud.size)

    private fun hold(samples: FloatArray, level: Float) {
        samples.copyInto(held, size)
        size += frame
        loud += level
    }

    private fun drop(frames: Int) {
        held.copyInto(held, 0, frames * frame, size)
        size -= frames * frame
        repeat(frames) { loud.removeAt(0) }
    }

    /** The first [frames] as a piece, or null when they hold too little speech to be a word. */
    private fun take(frames: Int): FloatArray? {
        val piece = held.copyOf(frames * frame).takeIf { speech >= LEAST_SPEECH }
        drop(frames)
        // After a cut in the middle of speech, what follows goes on being speech.
        speech = loud.count { it > maxOf(QUIETEST_VOICE, floor * VOICE_OVER_ROOM) }
        quiet = 0
        return piece
    }

    /** The frame after which it is quietest in the last seconds held. */
    private fun quietest(): Int {
        val from = loud.size - SEARCH_SECONDS * rate / frame
        return (from until loud.size - 1).minByOrNull { loud[it] + loud[it + 1] }!! + 1
    }

    companion object {
        const val MAX_SECONDS = 12
        private const val ENOUGH_SECONDS = 3
        private const val SEARCH_SECONDS = 5

        /** In frames of a tenth of a second. */
        private const val SHORT_PAUSE = 4
        private const val LONG_PAUSE = 8
        private const val LEAD_FRAMES = 5
        private const val LEAST_SPEECH = 3
        private const val QUIETEST_VOICE = 0.003f

        /** How far a voice stands out from the room; low, because losing a word is worse than reading a noise. */
        private const val VOICE_OVER_ROOM = 1.7f
    }
}
