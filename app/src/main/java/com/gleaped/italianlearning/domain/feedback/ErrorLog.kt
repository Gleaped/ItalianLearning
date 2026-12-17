package com.gleaped.italianlearning.domain.feedback

/** One classified mistake: which exercise (by its home lesson and index), what kind, and when. */
data class ErrorEntry(val kind: ErrorKind, val lessonId: String, val exerciseIndex: Int, val epochDay: Long)

data class ErrorShare(val kind: ErrorKind, val count: Int, val percent: Int)

/**
 * "I tuoi errori": the learner's own mistakes, sorted by kind. Stored as short lines in
 * settings, newest last, at most [CAP]. Pure Kotlin.
 */
object ErrorLog {
    const val CAP = 300

    /** The profile looks back this many days. */
    const val WINDOW_DAYS = 30

    /** Fewer mistakes than this in the window and no profile is shown. */
    const val MIN_FOR_PROFILE = 5

    /** Exercises in one "Allena i tuoi errori" round at most. */
    const val DRILL_SIZE = 10

    fun serialize(entries: List<ErrorEntry>): String =
        entries.joinToString("\n") { "${it.kind.name}|${it.lessonId}|${it.exerciseIndex}|${it.epochDay}" }

    fun parse(text: String): List<ErrorEntry> = text.lineSequence().mapNotNull { line ->
        val parts = line.split('|')
        if (parts.size != 4) return@mapNotNull null
        val kind = ErrorKind.entries.firstOrNull { it.name == parts[0] } ?: return@mapNotNull null
        val index = parts[2].toIntOrNull() ?: return@mapNotNull null
        val day = parts[3].toLongOrNull() ?: return@mapNotNull null
        ErrorEntry(kind, parts[1], index, day)
    }.toList()

    fun append(entries: List<ErrorEntry>, entry: ErrorEntry): List<ErrorEntry> = (entries + entry).takeLast(CAP)

    /** Share of each kind over the last [WINDOW_DAYS], commonest first; empty until there are enough. */
    fun profile(entries: List<ErrorEntry>, today: Long): List<ErrorShare> {
        val recent = entries.filter { it.epochDay > today - WINDOW_DAYS }
        if (recent.size < MIN_FOR_PROFILE) return emptyList()
        return recent.groupingBy { it.kind }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<ErrorKind, Int>> { it.value }.thenBy { it.key.ordinal })
            .map { (kind, count) -> ErrorShare(kind, count, (100.0 * count / recent.size).toInt()) }
    }

    /**
     * Exercises for a round on the learner's own mistakes: newest first, each once, of [kind]
     * (or of any kind when null).
     */
    fun drill(entries: List<ErrorEntry>, kind: ErrorKind? = null, size: Int = DRILL_SIZE): List<Pair<String, Int>> =
        entries.asReversed()
            .filter { kind == null || it.kind == kind }
            .map { it.lessonId to it.exerciseIndex }
            .distinct()
            .take(size)
}
