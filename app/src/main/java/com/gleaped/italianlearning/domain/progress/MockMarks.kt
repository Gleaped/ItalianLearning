package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.content.ClozeText
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.FreeWrite
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.domain.grading.Verdict
import kotlin.math.roundToInt

/** Raw marks for one part of a simulated paper; converted to the exam's points by [points]. */
data class MockResult(val epochDay: Long, val lessonId: String, val part: ExamPart, val raw: Double, val max: Int) {
    val points: Int get() = if (max <= 0) 0 else (raw / max * part.max).roundToInt()
}

/**
 * Marks a simulated paper the way the CELI 3 does (docs/celi3-exam.md) instead of counting every
 * exercise the same: a multiple-choice answer in A.1 is worth three marks, a statement in A.2 one,
 * a composition twenty. The exercise's instruction names its task ("A.1", "C.2 (3/7)"); warm-up
 * questions and speaking added to a written paper have none and do not count. Pure Kotlin.
 */
object MockMarks {
    /** Mocks are few and long: the latest few of each part are plenty. */
    private const val KEEP = 60
    private val TASK = Regex("^\\s*([A-D])\\.([1-3])")

    private fun taskOf(e: Exercise): String? =
        TASK.find(e.instruction.orEmpty())?.let { it.groupValues[1] + "." + it.groupValues[2] }

    /** The part of the exam [e] belongs to and the marks it carries; null when it is not marked. */
    fun worth(e: Exercise): kotlin.Pair<ExamPart, Int>? = when (taskOf(e)) {
        "A.1" -> (e as? Reading)?.let { ExamPart.READING to 3 * it.questions.size }
        "A.2" -> (e as? Reading)?.let { ExamPart.READING to it.questions.size }
        // The text itself comes with a warm-up question; the four open answers are what is marked.
        "A.3" -> (e as? FreeWrite)?.let { ExamPart.READING to 12 }
        "B.1", "B.2" -> ExamPart.WRITING to 20
        // A whole text to complete carries a mark for every gap.
        "C.1", "C.3" -> ExamPart.LANGUAGE to ((e as? ClozeText)?.gaps?.size ?: 1)
        "C.2" -> ExamPart.LANGUAGE to 2
        "D.1" -> ExamPart.LISTENING to 3
        "D.2" -> ExamPart.LISTENING to 1
        else -> null
    }

    fun share(verdict: Verdict?): Double = when (verdict) {
        Verdict.CORRECT -> 1.0
        Verdict.ALMOST -> 0.5
        Verdict.WRONG, null -> 0.0
    }

    /** The share of a text nobody has scored yet: its part of the paper then gets no mark at all, rather than a made-up one. */
    const val NOT_SCORED = -1.0

    /** The marks of a finished paper; [shares] is how much of each exercise was right, 0 to 1. What was skipped earns nothing. */
    fun mark(lesson: Lesson, epochDay: Long, shares: Map<Int, Double>): List<MockResult> {
        if (!lesson.timed) return emptyList()
        val raw = LinkedHashMap<ExamPart, Double>()
        val max = HashMap<ExamPart, Int>()
        val open = HashSet<ExamPart>()
        lesson.exercises.forEachIndexed { i, e ->
            val (part, marks) = worth(e) ?: return@forEachIndexed
            if ((shares[i] ?: 0.0) < 0) open += part
            raw[part] = (raw[part] ?: 0.0) + marks * (shares[i] ?: 0.0).coerceIn(0.0, 1.0)
            max[part] = (max[part] ?: 0) + marks
        }
        return raw.filterKeys { it !in open }.map { (part, r) -> MockResult(epochDay, lesson.id, part, r, max.getValue(part)) }
    }

    fun add(all: List<MockResult>, new: List<MockResult>): List<MockResult> = (all + new).takeLast(KEEP)

    fun serialize(all: List<MockResult>): String =
        all.joinToString("\n") { "${it.epochDay},${it.lessonId},${it.part.name},${it.raw},${it.max}" }

    fun parse(raw: String?): List<MockResult> = raw.orEmpty().lineSequence().mapNotNull { line ->
        val p = line.trim().split(',')
        if (p.size != 5) return@mapNotNull null
        val part = ExamPart.entries.firstOrNull { it.name == p[2] } ?: return@mapNotNull null
        MockResult(
            epochDay = p[0].toLongOrNull() ?: return@mapNotNull null,
            lessonId = p[1],
            part = part,
            raw = p[3].toDoubleOrNull() ?: return@mapNotNull null,
            max = p[4].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null,
        )
    }.toList()
}
