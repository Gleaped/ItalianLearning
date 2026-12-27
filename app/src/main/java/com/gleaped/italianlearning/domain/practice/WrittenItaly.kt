package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** What a piece is written on, which decides how it is shown. */
enum class WrittenLook(val id: String) {
    SIGN("sign"),
    PAPER("paper"),
    TICKET("ticket"),
    LABEL("label"),
    SCREEN("screen"),
    ;

    companion object {
        fun of(id: String): WrittenLook? = entries.firstOrNull { it.id == id }
    }
}

data class WrittenQuestion(val ask: String, val right: String, val wrong: List<String>) {
    fun options(random: Random = Random.Default): List<String> = (wrong + right).shuffled(random)
}

/** A sign, a bill, a label: [text] as it stands, what to find in it, and the [words] that only such texts use. */
data class WrittenPiece(
    val id: String,
    val level: String,
    val look: WrittenLook,
    val place: String,
    val text: String,
    val questions: List<WrittenQuestion>,
    val words: List<String>,
)

/**
 * "Cartelli e bollette": the Italian of walls, tickets, tins and envelopes. Nobody meets it in a course, everybody
 * meets it on the first day: abbreviations, si prega di, verrà sospesa, entro e non oltre. Pure Kotlin.
 */
object WrittenItaly {
    const val ROUND = 4

    /** Pieces from assets/practice/scritte.txt, whose head explains the marks. */
    fun parse(source: String): List<WrittenPiece> {
        val pieces = mutableListOf<WrittenPiece>()
        var head: List<String>? = null
        val body = mutableListOf<String>()
        val questions = mutableListOf<WrittenQuestion>()
        val words = mutableListOf<String>()
        fun close() {
            val h = head
            val look = h?.getOrNull(2)?.let(WrittenLook::of)
            if (h != null && h.size == 4 && look != null && questions.isNotEmpty()) {
                pieces += WrittenPiece(h[0], h[1], look, h[3], body.joinToString("\n").trim(), questions.toList(), words.toList())
            }
            body.clear()
            questions.clear()
            words.clear()
        }
        for (line in source.lineSequence()) {
            when {
                line.startsWith("#") -> Unit
                line.startsWith("@ ") -> {
                    close()
                    head = line.drop(2).split('|').map { it.trim() }
                }
                line.startsWith("? ") -> line.drop(2).split('|').map { it.trim() }.takeIf { it.size == 4 }?.let { questions += WrittenQuestion(it[0], it[1], it.drop(2)) }
                line.startsWith("! ") -> words += line.drop(2).trim()
                else -> body += line.trimEnd()
            }
        }
        close()
        return pieces
    }

    /** A round, easiest first: what is due again, then pieces not met yet near the learner's [level]. */
    fun round(pieces: List<WrittenPiece>, level: String, memory: Map<String, ItemMemory>, today: Long, random: Random = Random.Default): List<WrittenPiece> =
        DrillMemory.pick(pieces.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, ROUND, random).sortedBy { it.level }
}
