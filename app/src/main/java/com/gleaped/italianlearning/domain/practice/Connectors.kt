package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.GradeResult
import com.gleaped.italianlearning.domain.grading.Grader
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** One connector gap: [s] has ___ for each blank; [answer] and each of [wrong] fill them, blanks joined by |. [en] is the meaning asked for, where more than one word would fit. */
@Serializable
data class ConnectorGap(val id: String, val s: String, val answer: String, val wrong: List<String>, val why: String, val level: String, val en: String = "")

@Serializable
private data class ConnectorFile(val gaps: List<ConnectorGap>)

data class ConnectorQuestion(val gap: ConnectorGap, val options: List<String>) {
    /** The sentence with the right connector in place. */
    val model: String get() = fill(gap.s, gap.answer)

    companion object {
        fun fill(sentence: String, choice: String): String {
            var out = sentence
            choice.split('|').forEach { out = out.replaceFirst("___", it) }
            return out.replaceFirstChar { it.uppercase() }
        }

        /** How an option reads on its button: "o … o". */
        fun label(choice: String): String = choice.split('|').joinToString(" … ")
    }
}

/**
 * "Connettivi": the words that hold an argument together (sebbene, purché, anzi, eppure, infatti,
 * a meno che…), the backbone of B2–C1 writing and the CELI. Pick the one that fits the gap;
 * each answer explains the meaning and the mood it takes.
 */
object ConnectorDrill {
    const val ROUND = 10

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<ConnectorGap> = runCatching { json.decodeFromString(ConnectorFile.serializer(), text).gaps }.getOrDefault(emptyList())

    /** From this box on (right twice running) the word is written, not picked. */
    private const val WRITE_FROM = 2
    private const val SHORT_WORD = 3

    /**
     * How the word to write begins ("si…"), once [state] says it has been picked right often enough; null when the
     * four choices are shown. The first two letters keep a word that would fit as well from being marked wrong. Very
     * short words and pairs (né … né) are always picked.
     */
    fun cue(gap: ConnectorGap, state: ItemMemory?): String? =
        if ((state?.box ?: 0) < WRITE_FROM || '|' in gap.answer || gap.answer.length <= SHORT_WORD) null else gap.answer.take(2).lowercase() + "…"

    /** The verdict on a written word; a missing accent or one slip in a longer phrase is "almost". */
    fun grade(input: String, gap: ConnectorGap): GradeResult = Grader.gradeTyped(input, listOf(gap.answer), allowSlip = true)

    fun question(gap: ConnectorGap, random: Random = Random.Default): ConnectorQuestion =
        ConnectorQuestion(gap, (listOf(gap.answer) + gap.wrong).distinct().shuffled(random))

    /**
     * A round: the gaps due again first ([DrillMemory.pick]), then new ones at or below [maxLevel],
     * shuffled, then harder ones if there aren't enough.
     */
    fun round(
        gaps: List<ConnectorGap>,
        maxLevel: String = "C1",
        random: Random = Random.Default,
        size: Int = ROUND,
        memory: Map<String, ItemMemory> = emptyMap(),
        today: Long = 0,
    ): List<ConnectorQuestion> {
        val order = listOf("A1", "A2", "B1", "B2", "C1")
        val cap = order.indexOf(maxLevel).let { if (it < 0) order.size else it }
        val (fit, above) = gaps.partition { order.indexOf(it.level) <= cap }
        return DrillMemory.pick(fit.shuffled(random) + above.shuffled(random), { it.id }, memory, today, size, random).map { question(it, random) }
    }
}
