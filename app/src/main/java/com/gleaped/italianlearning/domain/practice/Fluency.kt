package com.gleaped.italianlearning.domain.practice

import kotlin.math.max
import kotlin.math.roundToInt

/** How fluently one round went: how much of it was speech, and how often speech broke off. */
data class FluencyMeasure(
    /** Seconds from the first word to the end of the round. */
    val seconds: Int,
    /** Share of that time spent speaking, 0 to 100. */
    val speakingShare: Int,
    /** Silences of [Fluency.LONG_PAUSE_MS] or more between words. */
    val longPauses: Int,
    /** The longest silence between words, in seconds (one decimal). */
    val longestPause: Double,
) {
    /** Long pauses per minute of speaking time: the "breakdown" side of fluency. */
    val pausesPerMinute: Double get() = if (seconds <= 0) 0.0 else ((longPauses * 600.0 / seconds).roundToInt()) / 10.0
}

/** One finished 3-2-1 session, as kept in fluency.txt. */
data class FluencySession(val epochDay: Long, val rounds: List<FluencyMeasure>)

/**
 * "Scioltezza", a 4/3/2-style fluency task: the same topic is told three times, in two minutes,
 * then ninety seconds, then one (less at A1). Saying the same content again under time pressure moves the
 * effort from finding words to saying them, and speech gets faster with fewer long pauses
 * (Nation's fluency strand; studies of the 4/3/2 technique).
 *
 * Fluency is measured offline from the microphone level alone, sampled every [SAMPLE_MS]: speech
 * against silence, and long silences between words. No speech recognition is needed, and nothing
 * is kept but the numbers.
 */
object Fluency {
    const val SAMPLE_MS = 100
    private val ROUND_SECONDS = listOf(120, 90, 60)
    private val BEGINNER_SECONDS = listOf(45, 35, 25)

    /** How long each of the three rounds lasts; at A1 nobody has two minutes to say yet. */
    fun roundSeconds(level: String): List<Int> = if (level == "A1") BEGINNER_SECONDS else ROUND_SECONDS

    /** A silence at least this long between words counts as a breakdown. */
    const val LONG_PAUSE_MS = 1500

    /** Silences shorter than this are the gaps between words and syllables, part of speech. */
    const val BRIDGE_MS = 300

    /** The level below which a frame is never speech (the recorder reports 0 to 32767). */
    const val MIN_LEVEL = 900

    /**
     * Frames at or above this level count as speech: a share of how loudly this learner speaks, as in
     * the oral exam. It must not be worked out from the quieter frames: someone who hardly pauses has
     * no quiet frames, and their own voice would be taken for the noise of the room.
     */
    fun threshold(levels: List<Int>): Int {
        if (levels.isEmpty()) return MIN_LEVEL
        val sorted = levels.sorted()
        val loud = sorted[(sorted.size * 0.9).toInt().coerceAtMost(sorted.lastIndex)]
        // Even in fluent speech one frame in twenty falls between words, and shows how loud the room is.
        val room = sorted[(sorted.size * 0.05).toInt()]
        return maxOf(MIN_LEVEL, (loud * 0.15).toInt(), minOf(room * 2, loud / 2))
    }

    fun measure(levels: List<Int>): FluencyMeasure {
        val cut = threshold(levels)
        val speech = levels.map { it >= cut }.toBooleanArray()
        val first = speech.indexOfFirst { it }
        if (first < 0) return FluencyMeasure(0, 0, 0, 0.0)
        val last = speech.indexOfLast { it }
        val bridge = BRIDGE_MS / SAMPLE_MS
        val long = LONG_PAUSE_MS / SAMPLE_MS
        var spoken = 0
        var pauses = 0
        var longest = 0
        var i = first
        while (i <= last) {
            if (speech[i]) {
                spoken++
                i++
                continue
            }
            var j = i
            while (j <= last && !speech[j]) j++
            val gap = j - i
            if (gap < bridge) spoken += gap
            if (gap >= long) pauses++
            longest = max(longest, gap)
            i = j
        }
        // The round runs on after the last word; that silence counts against the share, not as a pause.
        val frames = levels.size - first
        return FluencyMeasure(
            seconds = frames * SAMPLE_MS / 1000,
            speakingShare = (spoken * 100 / frames).coerceIn(0, 100),
            longPauses = pauses,
            longestPause = (longest * SAMPLE_MS / 100) / 10.0,
        )
    }

    fun serialize(sessions: List<FluencySession>): String = sessions.joinToString("\n") { s ->
        (listOf(s.epochDay.toString()) + s.rounds.map { "${it.seconds}:${it.speakingShare}:${it.longPauses}:${it.longestPause}" }).joinToString(",")
    }

    fun parse(text: String?): List<FluencySession> = text.orEmpty().lines().mapNotNull { line ->
        val parts = line.trim().split(',')
        val day = parts.firstOrNull()?.toLongOrNull() ?: return@mapNotNull null
        val rounds = parts.drop(1).mapNotNull { r ->
            val f = r.split(':')
            if (f.size != 4) return@mapNotNull null
            FluencyMeasure(
                f[0].toIntOrNull() ?: return@mapNotNull null,
                f[1].toIntOrNull() ?: return@mapNotNull null,
                f[2].toIntOrNull() ?: return@mapNotNull null,
                f[3].toDoubleOrNull() ?: return@mapNotNull null,
            )
        }
        if (rounds.isEmpty()) null else FluencySession(day, rounds)
    }

    /** One line on how the last round compares with the first. */
    fun verdict(rounds: List<FluencyMeasure>): String? {
        val a = rounds.firstOrNull { it.seconds > 0 } ?: return null
        val b = rounds.lastOrNull { it.seconds > 0 }?.takeIf { it !== a } ?: return null
        val share = b.speakingShare - a.speakingShare
        val pauses = b.pausesPerMinute - a.pausesPerMinute
        return when {
            share >= 5 && pauses <= 0.0 -> "More speech and fewer long pauses by the last round: that is fluency growing."
            share >= 5 -> "You spoke more of the time by the last round."
            pauses < 0.0 -> "Fewer long pauses by the last round."
            else -> "About the same each round. Next time keep the same story and push the pace a little."
        }
    }
}
