package com.gleaped.italianlearning.domain.feedback

import com.gleaped.italianlearning.domain.tutor.Correction

/** One mistake as the notebook keeps it: what was written, what belonged there and why. */
data class NotedMistake(
    val epochDay: Long,
    val kind: ErrorKind,
    /** The words that were wrong and the right ones; either may be empty (a word missing, one too many). */
    val given: String,
    val expected: String,
    /** The whole right sentence, for context. */
    val sentence: String,
    val why: String,
    /** The Grammatica page on the rule, when there is one. */
    val topicId: String? = null,
    /** The learner put it right on the second try. */
    val fixed: Boolean = false,
)

/** A rule the learner has slipped on more than once lately. */
data class MistakePattern(val topicId: String, val count: Int, val latest: NotedMistake)

/**
 * "Quaderno degli errori": the learner's own mistakes, each with its reason. Kept in mistakes.txt,
 * one tab-separated line each, newest last. Pure Kotlin.
 */
object MistakeNotebook {
    const val CAP = 300

    /** Patterns look back this many days. */
    const val WINDOW_DAYS = 30

    /** One slip is an accident; this many on the same rule is a habit. */
    const val MIN_FOR_PATTERN = 2

    fun note(correction: Correction, sentence: String, epochDay: Long, fixed: Boolean) = NotedMistake(
        epochDay = epochDay,
        kind = correction.kind,
        given = correction.given,
        expected = correction.expected,
        sentence = sentence,
        why = correction.why,
        topicId = correction.topicId,
        fixed = fixed,
    )

    fun serialize(all: List<NotedMistake>): String = all.joinToString("\n") { m ->
        listOf(m.epochDay.toString(), m.kind.name, if (m.fixed) "1" else "0", m.topicId.orEmpty(), m.given, m.expected, m.sentence, m.why)
            .joinToString("\t") { it.replace(BREAKS, " ") }
    }

    /** Lines that do not parse are left out. */
    fun parse(text: String?): List<NotedMistake> = text.orEmpty().lineSequence().mapNotNull { line ->
        val f = line.split('\t')
        if (f.size != FIELDS) return@mapNotNull null
        NotedMistake(
            epochDay = f[0].toLongOrNull() ?: return@mapNotNull null,
            kind = ErrorKind.entries.firstOrNull { it.name == f[1] } ?: return@mapNotNull null,
            fixed = f[2] == "1",
            topicId = f[3].ifEmpty { null },
            given = f[4],
            expected = f[5],
            sentence = f[6],
            why = f[7],
        )
    }.toList()

    /** The rules slipped on most in the last [WINDOW_DAYS], commonest first, then the most recent. */
    fun patterns(all: List<NotedMistake>, today: Long): List<MistakePattern> =
        all.filter { it.epochDay > today - WINDOW_DAYS && it.topicId != null }
            .groupBy { it.topicId!! }
            .filterValues { it.size >= MIN_FOR_PATTERN }
            .map { (topic, list) -> MistakePattern(topic, list.size, list.last()) }
            .sortedWith(compareByDescending<MistakePattern> { it.count }.thenByDescending { it.latest.epochDay })

    /** The notebook newest first, the slips made in one answer together. */
    fun answers(all: List<NotedMistake>): List<List<NotedMistake>> {
        val out = ArrayList<MutableList<NotedMistake>>()
        for (m in all) {
            val last = out.lastOrNull()
            if (last != null && last.last().let { it.sentence == m.sentence && it.epochDay == m.epochDay } && last.none { it.why == m.why }) last += m
            else out += mutableListOf(m)
        }
        return out.asReversed()
    }

    private const val FIELDS = 8
    private val BREAKS = Regex("[\\t\\r\\n]+")
}
