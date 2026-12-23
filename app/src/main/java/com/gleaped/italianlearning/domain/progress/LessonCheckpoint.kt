package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.domain.grading.Verdict

/**
 * Where the learner stopped in a lesson, so it can be resumed later (also after the app
 * was closed in the background). [index] is the next exercise to show; it equals the number
 * of exercises when only the re-ask round is left. [verdicts] holds the result of each
 * exercise done so far (null = not scored or skipped).
 */
data class LessonCheckpoint(
    val unitId: String,
    val lessonId: String,
    val index: Int,
    val verdicts: Map<Int, Verdict?>,
    /** Timed papers only: seconds already used. */
    val elapsedSeconds: Int = 0,
    /** How much of each many-part exercise was right, 0 to 1: without it, a resumed paper would lose part marks. */
    val shares: Map<Int, Double> = emptyMap(),
    /** The day it was saved, or 0 when that is not known. */
    val savedDay: Long = 0,
)

/** Text form of a [LessonCheckpoint] for the settings store. */
object LessonCheckpointCodec {
    private const val FIELD = '\n'

    /** Between one lesson and the next in a list. */
    private const val RECORD = '\u001E'

    /** Unfinished lessons kept, besides timed papers. */
    private const val KEPT = 5

    /** Every unfinished lesson, the newest first. Text from before there was a list holds one. */
    fun decodeAll(raw: String?): List<LessonCheckpoint> = raw.orEmpty().split(RECORD).mapNotNull { decode(it) }

    fun encodeAll(list: List<LessonCheckpoint>): String = list.joinToString(RECORD.toString()) { encode(it) }

    /**
     * [list] with [saved] in front. Opening another lesson must not lose the place in the last one, and a
     * half-done exam paper is never dropped for newer lessons.
     */
    fun put(list: List<LessonCheckpoint>, saved: LessonCheckpoint): List<LessonCheckpoint> {
        val all = listOf(saved) + remove(list, saved.lessonId)
        val lessons = all.filter { it.elapsedSeconds == 0 }.take(KEPT)
        return all.filter { it.elapsedSeconds > 0 || it in lessons }
    }

    fun remove(list: List<LessonCheckpoint>, lessonId: String): List<LessonCheckpoint> = list.filter { it.lessonId != lessonId }

    fun encode(c: LessonCheckpoint): String {
        val verdicts = c.verdicts.entries.sortedBy { it.key }.joinToString(",") { (i, v) ->
            "$i:" + when (v) {
                Verdict.CORRECT -> "C"
                Verdict.ALMOST -> "A"
                Verdict.WRONG -> "W"
                null -> "-"
            }
        }
        val shares = c.shares.entries.sortedBy { it.key }.joinToString(",") { (i, s) -> "$i:$s" }
        return listOf(c.unitId, c.lessonId, c.index.toString(), verdicts, c.elapsedSeconds.toString(), shares, c.savedDay.toString())
            .joinToString(FIELD.toString())
    }

    /** Null for missing or damaged text. */
    fun decode(raw: String?): LessonCheckpoint? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(FIELD)
        // Time used, part marks and the day were added later, in that order; older text has fewer fields.
        if (parts.size !in 4..7) return null
        val elapsed = if (parts.size >= 5) parts[4].toIntOrNull()?.takeIf { it >= 0 } ?: return null else 0
        val index = parts[2].toIntOrNull() ?: return null
        if (parts[0].isBlank() || parts[1].isBlank() || index < 0) return null
        val verdicts = LinkedHashMap<Int, Verdict?>()
        for (item in parts[3].split(',')) {
            if (item.isBlank()) continue
            val i = item.substringBefore(':').toIntOrNull() ?: return null
            verdicts[i] = when (item.substringAfter(':', "")) {
                "C" -> Verdict.CORRECT
                "A" -> Verdict.ALMOST
                "W" -> Verdict.WRONG
                "-" -> null
                else -> return null
            }
        }
        val shares = parts.getOrNull(5).orEmpty().split(',').mapNotNull { item ->
            val i = item.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
            val share = item.substringAfter(':', "").toDoubleOrNull()?.takeIf { it in 0.0..1.0 } ?: return@mapNotNull null
            i to share
        }.toMap()
        return LessonCheckpoint(parts[0], parts[1], index, verdicts, elapsed, shares, parts.getOrNull(6)?.toLongOrNull() ?: 0)
    }
}
