package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.SameAnswer
import com.gleaped.italianlearning.domain.grading.Verdict
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** The kinds of mistake English speakers make in Italian. */
enum class TrapKind(val label: String, val description: String) {
    FALSE_FRIEND("Falsi amici", "Words that look English and mean something else"),
    SAYING("Detto all'inglese", "Ideas Italian puts another way: ho fame, fare una foto"),
    STRUCTURE("Costruzioni", "Piacere, mancare, double negatives, articles"),
    PREPOSITION("Preposizioni", "a Roma, in Italia, da Marco, aspettare with no per"),
    GENDER("Genere e numero", "il problema, la foto, le uova"),
    TENSE("Tempi e ausiliari", "sono andato, abitavo, non sapevo"),
}

@Serializable
data class Trap(
    val id: String,
    val kind: String,
    val level: String,
    val en: String,
    val right: String,
    val wrong: List<String>,
    val why: String,
) {
    val trapKind: TrapKind get() = TrapKind.entries.firstOrNull { it.name == kind } ?: TrapKind.SAYING
}

@Serializable
private data class TrapFile(val traps: List<Trap>)

/** How well one trap is known: a Leitner box and the day it is next due. */
data class TrapState(val box: Int, val due: Long, val misses: Int)

/** One question in a round. CHOOSE shows the two versions; WRITE asks for the Italian from the English. */
enum class TrapMode { CHOOSE, WRITE }

data class TrapQuestion(val trap: Trap, val mode: TrapMode, val options: List<String>)

/**
 * "Trappole": the mistakes English speakers typically make in Italian, practised on purpose.
 * New traps are a choice between the natural sentence and the English-shaped one; once a trap
 * has been avoided twice it comes back as a sentence to write, which is harder and sticks better.
 * A miss sends it back to the start and it returns the next round.
 */
object Traps {
    const val ROUND = 10
    /** Days until a trap comes back, by box. */
    val INTERVALS = listOf(0, 1, 3, 7, 21, 60)
    /** From this box on, a trap is written rather than chosen. */
    const val WRITE_FROM = 2
    /** From this box on, a trap counts as disarmed. */
    const val DISARMED = 3

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<Trap> = runCatching { json.decodeFromString(TrapFile.serializer(), text).traps }.getOrDefault(emptyList())

    private val LEVELS = listOf("A1", "A2", "B1", "B2", "C1")
    private fun levelRank(level: String) = LEVELS.indexOf(level).let { if (it < 0) LEVELS.size else it }

    /**
     * Ten traps: the ones due (missed ones first), then new ones, those at the learner's own [level] first,
     * then, if the bank is all ahead of schedule, the ones due soonest.
     */
    fun round(
        all: List<Trap>,
        states: Map<String, TrapState>,
        today: Long,
        kind: TrapKind? = null,
        size: Int = ROUND,
        random: Random = Random.Default,
        /** The learner's level; without one, new traps start from the easiest. */
        level: String? = null,
    ): List<TrapQuestion> {
        val pool = all.filter { kind == null || it.trapKind == kind }
        val due = pool.filter { t -> states[t.id]?.let { it.due <= today } == true }
            .sortedWith(compareBy({ states.getValue(it.id).box }, { states.getValue(it.id).due }))
        val fresh = pool.filter { it.id !in states }
            .shuffled(random)
            .sortedBy { if (level == null) levelRank(it.level) else StartLevel.distance(it.level, level) }
        val later = pool.filter { t -> states[t.id]?.let { it.due > today } == true }
            .sortedBy { states.getValue(it.id).due }
        val picked = (due + fresh + later).distinctBy { it.id }.take(size).shuffled(random)
        return picked.map { question(it, states[it.id], random) }
    }

    fun question(trap: Trap, state: TrapState?, random: Random = Random.Default): TrapQuestion {
        val mode = if ((state?.box ?: 0) >= WRITE_FROM) TrapMode.WRITE else TrapMode.CHOOSE
        return TrapQuestion(trap, mode, (listOf(trap.right) + trap.wrong).shuffled(random))
    }

    /** Moves a trap up a box when avoided, back to the start when fallen into. */
    fun answer(state: TrapState?, avoided: Boolean, today: Long): TrapState {
        val box = if (avoided) ((state?.box ?: 0) + 1).coerceAtMost(INTERVALS.size - 1) else 0
        val misses = (state?.misses ?: 0) + if (avoided) 0 else 1
        return TrapState(box, today + INTERVALS[box], misses)
    }

    /**
     * Grades a written answer. CORRECT when it matches the natural sentence, WRONG when it is the
     * trap itself, and null when it is something else, which the learner judges against the model.
     */
    fun gradeWritten(input: String, trap: Trap): Verdict? {
        if (input.isBlank()) return Verdict.WRONG
        val result = Grader.gradeTyped(input, listOf(trap.right), allowSlip = true)
        if (result.verdict != Verdict.WRONG) return result.verdict
        val typed = AnswerNormalizer.stripAccents(AnswerNormalizer.withoutPunctuation(input))
        if (trap.wrong.any { AnswerNormalizer.stripAccents(AnswerNormalizer.withoutPunctuation(it)) == typed }) return Verdict.WRONG
        // The same sentence with "io", or with another everyday word: "ho freddo ora" for "adesso ho freddo".
        if (trap.wrong.any { SameAnswer.match(input, it, Freedom.MEANING) != null }) return null
        return Verdict.CORRECT.takeIf { SameAnswer.match(input, trap.right, Freedom.MEANING)?.accentsOff == false }
    }

    fun disarmed(states: Map<String, TrapState>): Int = states.values.count { it.box >= DISARMED }

    fun dueCount(all: List<Trap>, states: Map<String, TrapState>, today: Long): Int =
        all.count { t -> states[t.id]?.let { it.due <= today } == true }

    fun serialize(states: Map<String, TrapState>): String =
        states.entries.sortedBy { it.key }.joinToString("\n") { (id, s) -> "$id\t${s.box}\t${s.due}\t${s.misses}" }

    fun deserialize(text: String?): Map<String, TrapState> {
        if (text.isNullOrBlank()) return emptyMap()
        return text.lineSequence().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 4) return@mapNotNull null
            val box = p[1].toIntOrNull() ?: return@mapNotNull null
            val due = p[2].toLongOrNull() ?: return@mapNotNull null
            val misses = p[3].toIntOrNull() ?: return@mapNotNull null
            p[0] to TrapState(box.coerceIn(0, INTERVALS.size - 1), due, misses)
        }.toMap()
    }
}
