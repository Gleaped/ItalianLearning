package com.gleaped.italianlearning.domain.practice

import kotlin.random.Random

/** A recording from a finished lesson: what is said, and where it comes from. */
data class RadioLine(val lessonId: String, val level: String, val text: String) {
    val words: Int get() = text.split(Regex("\\s+")).count { w -> w.any { it.isLetter() } }
}

/**
 * "Radio": a stream of the listening recordings from lessons already finished, played one after
 * another at natural speed. Listening again to material that is already understood is the
 * easiest form of extensive listening: lots of input at a comfortable level, no questions.
 */
object Radio {
    const val SIZE = 15
    const val PAUSE_MS = 1_400L

    /**
     * An episode: up to [size] different recordings, from [levels] when given, never two from the
     * same lesson in a row. Recordings under five words are left out (single words, not listening).
     */
    fun episode(lines: List<RadioLine>, size: Int = SIZE, levels: Set<String> = emptySet(), random: Random = Random.Default): List<RadioLine> {
        val pool = lines
            .filter { it.words >= 5 && (levels.isEmpty() || it.level in levels) }
            .distinctBy { it.text.trim().lowercase() }
            .shuffled(random)
            .take(size)
        // Spread lessons apart: greedily take the next line from a different lesson than the last.
        val left = pool.toMutableList()
        val out = ArrayList<RadioLine>(left.size)
        while (left.isNotEmpty()) {
            val pick = left.firstOrNull { it.lessonId != out.lastOrNull()?.lessonId } ?: left.first()
            left.remove(pick)
            out += pick
        }
        return out
    }

    /** Minutes an episode takes, at roughly 150 words a minute plus the pauses. */
    fun minutes(lines: List<RadioLine>): Int {
        val seconds = lines.sumOf { it.words } * 60 / 150 + lines.size * PAUSE_MS / 1000
        return ((seconds + 59) / 60).toInt().coerceAtLeast(1)
    }
}
