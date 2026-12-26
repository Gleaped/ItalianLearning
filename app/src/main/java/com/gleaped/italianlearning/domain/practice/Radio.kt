package com.gleaped.italianlearning.domain.practice

import kotlin.random.Random

/**
 * A recording from a finished lesson: what is said, and where it comes from. A text to read has its [sentences],
 * each recorded on its own, and a [title]; talk between people has its [turns], each with its voice.
 */
data class RadioLine(val lessonId: String, val level: String, val text: String, val sentences: List<String> = emptyList(), val title: String = "", val turns: List<LiveTurn> = emptyList()) {
    val words: Int get() = text.split(Regex("\\s+")).count { w -> w.any { it.isLetter() } }
}

/**
 * "Radio": a stream of the listening recordings from lessons already finished, played one after
 * another at natural speed. Listening again to material that is already understood is the
 * easiest form of extensive listening: lots of input at a comfortable level, no questions.
 */
object Radio {
    /** How long an episode lasts, as far as there is enough to play. */
    const val MINUTES = 10
    const val PAUSE_MS = 1_400L

    /** Episodes that follow by themselves, so that a phone forgotten in a pocket goes quiet at some point. */
    const val IN_A_ROW = 4

    /** The talk of "Dal vivo" and "A tavola" the learner has met, to be overheard again; [met] holds the ids. */
    fun talk(pieces: List<LivePiece>, met: Set<String>): List<RadioLine> =
        pieces.filter { it.id in met }.map { p -> RadioLine(p.id, p.level, p.turns.joinToString("\n") { it.text }, title = p.title, turns = p.turns) }

    /** Texts in an episode: a change from the short recordings, not a book. */
    private const val TEXTS = 2

    /**
     * An episode: about [minutes] of different recordings with at most two texts among them, never two from the
     * same lesson in a row. What was [heard] just before comes only when there is nothing else.
     * Recordings under five words are left out (single words, not listening).
     */
    fun episode(lines: List<RadioLine>, minutes: Int = MINUTES, heard: Set<String> = emptySet(), random: Random = Random.Default): List<RadioLine> {
        val pool = ArrayList<RadioLine>()
        var seconds = 0
        var texts = 0
        for (line in lines.filter { it.words >= 5 }.distinctBy { it.text.trim().lowercase() }.shuffled(random).sortedBy { it.text in heard }) {
            if (seconds >= minutes * 60) break
            val isText = line.sentences.isNotEmpty()
            if (isText && texts == TEXTS) continue
            if (isText) texts++
            seconds += seconds(line)
            pool += line
        }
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
    fun minutes(lines: List<RadioLine>): Int = ((lines.sumOf(::seconds) + 59) / 60).coerceAtLeast(1)

    private fun seconds(line: RadioLine): Int = line.words * 60 / 150 + ((line.sentences.size + 1) * PAUSE_MS / 1000).toInt().coerceAtMost(line.words)
}
