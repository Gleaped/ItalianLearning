package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.SpokenAnswer
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** A sentence somebody says, and what the learner turns it into; the first answer is the one read aloud. */
data class RapidLine(val cue: String, val answers: List<String>) {
    val model: String get() = answers.first()
}

/** One change, made to eight sentences in a row until the mouth does it by itself. */
data class RapidPattern(
    val id: String,
    val level: String,
    val title: String,
    /** What to do, in English. */
    val task: String,
    /** The words that open every answer and may be left out: "Ieri", "Sì". */
    val lead: String,
    val lines: List<RapidLine>,
)

/**
 * "A raffica": hear a sentence, say it changed, hear it right, and on to the next without touching the phone. Knowing
 * a rule and having the form ready in time are two things; this is for the second.
 */
object Rapid {
    /** So many of a round right the first time, and the pattern may rest. */
    const val ENOUGH = 6

    fun parse(text: String): List<RapidPattern> {
        val out = ArrayList<RapidPattern>()
        text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { row ->
            val p = row.split('|').map { it.trim() }
            if (row.startsWith("=")) {
                if (p.size == 5) out += RapidPattern(p[0].removePrefix("="), p[1], p[2], p[3], p[4], emptyList())
            } else if (p.size == 2 && out.isNotEmpty()) {
                val lead = out.last().lead
                val answers = p[1].split('/').map { it.trim() }
                val short = if (lead.isEmpty()) emptyList() else answers.map { it.removePrefix(lead).trimStart(',', ' ') }
                out[out.size - 1] = out.last().let { it.copy(lines = it.lines + RapidLine(p[0], (answers + short).distinct())) }
            }
        }
        return out
    }

    /** What to train next: a pattern due again, else a new one at the learner's [level] or the nearest below. */
    fun next(patterns: List<RapidPattern>, memory: Map<String, ItemMemory>, today: Long, level: String, random: Random = Random.Default): RapidPattern? =
        DrillMemory.pick(patterns.sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, 1, random).firstOrNull()

    /** The answer as it counts, and whether it is right: the change must be, a letter misheard need not. */
    fun check(alternatives: List<String>, line: RapidLine): Pair<String, Boolean> {
        val said = SpokenAnswer.pick(alternatives, line.answers, allowSlip = false, freedom = Freedom.FORM) ?: return "" to false
        val right = Grader.gradeTyped(said, line.answers, allowSlip = false, freedom = Freedom.FORM).verdict == Verdict.CORRECT
        return said to (right || line.answers.any { AnswerNormalizer.tokens(it) == AnswerNormalizer.tokens(said) })
    }
}
