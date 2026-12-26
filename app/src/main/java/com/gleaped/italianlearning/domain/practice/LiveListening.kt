package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.Place
import kotlin.random.Random

/** A line somebody says; [voice] is the code of its recording (a to f). [marked] is the stretch worth hearing, as places in [text]. */
data class LiveTurn(val voice: Char, val text: String, val marked: List<IntRange> = emptyList())

/** A short piece of real talk with one question. [right] first said, then [wrong]; [note] says what there was to hear. */
data class LivePiece(
    val id: String,
    val level: String,
    val place: Place,
    val title: String,
    val turns: List<LiveTurn>,
    val question: String,
    val right: String,
    val wrong: List<String>,
    val note: String,
)

/** How hard a piece is to hear: the voices' [speed], how far they stand out ([snr], in decibels) and the pause between speakers. */
data class LiveStage(val number: Int, val italian: String, val english: String, val speed: Float, val snr: Float, val gapMs: Int)

/** Where the learner is on the ladder. [streak] counts the pieces understood at the first hearing since the last step. */
data class LiveLadder(val stage: Int = 1, val streak: Int = 0) {
    fun encode(): String = "$stage:$streak"

    companion object {
        fun decode(text: String): LiveLadder {
            val (stage, streak) = text.split(':').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return LiveLadder()
            return LiveLadder(stage.coerceIn(1, LiveListening.STAGES.size), streak.coerceAtLeast(0))
        }
    }
}

/**
 * "Dal vivo": people talking on the phone, in a bar, in a station, as fast and as untidily as they do. The ear learns
 * it by steps: as pieces are understood at the first hearing the speech gets quicker, the noise louder and the
 * speakers start to talk over one another. Pure Kotlin.
 */
object LiveListening {
    const val ROUND = 6

    val STAGES = listOf(
        LiveStage(1, "Con calma", "A little noise, unhurried", 0.95f, 16f, 350),
        LiveStage(2, "Normale", "Everyday speed", 1.05f, 11f, 200),
        LiveStage(3, "Dal vivo", "Quick, with people around", 1.15f, 7f, 60),
        LiveStage(4, "Tra amici", "Fast, one after the other", 1.25f, 5f, -100),
        LiveStage(5, "Nella confusione", "Fast, loud, all at once", 1.35f, 3f, -250),
    )

    /** Pieces understood at the first hearing before the next step up. */
    const val STEP_UP = 3

    fun stage(number: Int): LiveStage = STAGES[(number - 1).coerceIn(STAGES.indices)]

    /** One step up after [STEP_UP] pieces understood at once, one down after a miss; a piece that took more hearings leaves things as they are. */
    fun next(ladder: LiveLadder, right: Boolean, hearings: Int): LiveLadder = when {
        !right -> LiveLadder((ladder.stage - 1).coerceAtLeast(1))
        hearings > 1 -> ladder
        ladder.streak + 1 < STEP_UP -> ladder.copy(streak = ladder.streak + 1)
        else -> LiveLadder((ladder.stage + 1).coerceAtMost(STAGES.size))
    }

    fun parse(text: String): List<LivePiece> {
        val out = ArrayList<LivePiece>()
        var head: List<String>? = null
        var turns = ArrayList<LiveTurn>()
        var question = ""
        var right = ""
        var wrong = ArrayList<String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val rest = line.drop(1).trim()
            when {
                line[0] == '@' -> {
                    head = rest.split('|').map { it.trim() }
                    turns = ArrayList()
                    question = ""
                    right = ""
                    wrong = ArrayList()
                }
                line[0] == '?' -> question = rest
                line[0] == '=' -> right = rest
                line[0] == '-' -> wrong += rest
                line[0] == '!' -> {
                    val h = head?.takeIf { it.size == 4 } ?: continue
                    val place = Place.of(h[2]) ?: continue
                    out += LivePiece(h[0], h[1], place, h[3], turns, question, right, wrong, quoted(rest))
                }
                line.length > 2 && line[0] in VOICES && line[1] == ':' -> turns += turn(line[0], line.drop(2).trim())
            }
        }
        return out
    }

    const val VOICES = "abcdef"

    /** The men among [VOICES]; the others are women. */
    const val MEN = "bcf"

    private fun turn(voice: Char, text: String): LiveTurn {
        val said = StringBuilder()
        val marked = ArrayList<IntRange>()
        text.split('*').forEachIndexed { i, part ->
            if (i % 2 == 1) marked += said.length until said.length + part.length
            said.append(part)
        }
        return LiveTurn(voice, said.toString(), marked)
    }

    /** The Italian inside an English note, in quotation marks. */
    internal fun quoted(note: String): String =
        note.split('*').mapIndexed { i, part -> if (i % 2 == 1) "«$part»" else part }.joinToString("")

    /** A round: pieces due again first, then new ones, those of the learner's [level] before the rest; never harder than one level up. */
    fun round(
        pieces: List<LivePiece>,
        level: String,
        memory: Map<String, ItemMemory> = emptyMap(),
        today: Long = 0,
        random: Random = Random.Default,
        size: Int = ROUND,
    ): List<LivePiece> {
        val mine = StartLevel.LEVEL_ORDER.indexOf(level)
        // Their own level first, then the one above, then back down to the easy ones.
        fun turn(p: LivePiece): Int = when (val gap = StartLevel.LEVEL_ORDER.indexOf(p.level) - mine) {
            0, 1 -> gap
            else -> 1 - gap
        }
        val near = pieces.filter { StartLevel.LEVEL_ORDER.indexOf(it.level) <= mine + 1 }.shuffled(random).sortedBy(::turn)
        return DrillMemory.pick(near, { it.id }, memory, today, size, random)
    }

    fun options(piece: LivePiece, random: Random): List<String> = (piece.wrong + piece.right).shuffled(random)
}
