package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.speech.Place

/** A voice message: [lines] by one [voice], [questions] on what it was for, and two [replies] one could send. */
data class VoiceNote(
    val id: String,
    val level: String,
    val sender: String,
    /** Who the sender is to the learner, in English. */
    val scene: String,
    val place: Place,
    val voice: Char,
    val lines: List<String>,
    val questions: List<TableQuestion>,
    val replies: List<String>,
    val note: String,
) {
    /** For the studio of "Dal vivo": the lines one after another in their place. */
    val piece: LivePiece get() = LivePiece(id, level, place, sender, lines.map { LiveTurn(voice, it) }, "", "", emptyList(), "")
}

/**
 * "Vocali": Italians send voice messages rather than write, and never come to the point at once. One listens the way
 * they do, also at one and a half times the speed, finds out what is wanted and answers. Pure Kotlin.
 */
object VoiceNotes {
    /** The speeds every messenger offers. */
    val SPEEDS = listOf(1f, 1.5f, 2f)

    /** Little noise and short breaths: the difficulty is in how people ramble. */
    val STAGE = LiveStage(1, "Vocale", "A voice message", 1f, 15f, 220)

    fun parse(text: String): List<VoiceNote> {
        val out = ArrayList<VoiceNote>()
        var head: List<String>? = null
        var voice = 'a'
        val lines = ArrayList<String>()
        val questions = ArrayList<TableQuestion>()
        val replies = ArrayList<String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.length < 2 || line[0] == '#') continue
            val rest = line.drop(1).trim()
            when {
                line[0] == '@' -> {
                    head = rest.split('|').map { it.trim() }
                    lines.clear()
                    questions.clear()
                    replies.clear()
                }
                line[0] == '?' -> questions += TableQuestion(rest, "", emptyList())
                line[0] == '=' -> questions += (questions.removeLastOrNull() ?: continue).copy(right = rest)
                line[0] == '-' -> questions += (questions.removeLastOrNull() ?: continue).let { it.copy(wrong = it.wrong + rest) }
                line[0] == '~' -> replies += rest
                line[0] == '!' -> {
                    val h = head?.takeIf { it.size == 5 } ?: continue
                    val place = Place.of(h[4]) ?: continue
                    out += VoiceNote(h[0], h[1], h[2], h[3], place, voice, lines.toList(), questions.toList(), replies.toList(), LiveListening.quoted(rest))
                }
                line[0] in 'a'..'f' && line[1] == ':' -> {
                    voice = line[0]
                    lines += line.drop(2).trim()
                }
            }
        }
        return out
    }

    /** The message to offer: one missed and due again, then the first new one from the learner's [level] down, then up, then the one heard longest ago. */
    fun next(all: List<VoiceNote>, level: String, states: Map<String, ItemMemory>, today: Long): VoiceNote? {
        val own = RealItalian.LEVELS.indexOf(level)
        fun distance(n: VoiceNote) = (RealItalian.LEVELS.indexOf(n.level) - own).let { if (it <= 0) -it else it + RealItalian.LEVELS.size }
        return all.filter { n -> states[n.id]?.let { it.due <= today && it.box < DrillMemory.LEARNED } == true }.minByOrNull { states.getValue(it.id).due }
            ?: all.filter { it.id !in states }.minByOrNull(::distance)
            ?: all.minByOrNull { states[it.id]?.due ?: 0 }
    }
}
