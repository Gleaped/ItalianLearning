package com.gleaped.italianlearning.domain.writing

/**
 * Focused written feedback: a learner acts on a few points at a time better than on a text
 * marked everywhere (focused correction on three or four error types works well, especially
 * at lower levels). The notes are ordered by what matters most for an English speaker writing
 * Italian (usage: articles, prepositions, endings, auxiliaries; then spelling; then register;
 * then style), notes that say the same thing about different words become one, and only the
 * first [SHOWN] are shown at first.
 */
object WritingFocus {
    const val SHOWN = 3

    private val PRIORITY = listOf(NoteKind.PATTERN, NoteKind.SPELLING, NoteKind.REGISTER, NoteKind.STYLE)

    /** The notes to show first, and the rest (behind "show more"). */
    data class Focus(val first: List<WritingNote>, val rest: List<WritingNote>)

    fun focus(notes: List<WritingNote>, shown: Int = SHOWN): Focus {
        val merged = notes
            .groupBy { it.kind to it.message }
            .map { (_, same) ->
                val quotes = same.mapNotNull { it.quote }.distinct()
                same.first().copy(quote = quotes.takeIf { it.isNotEmpty() }?.joinToString("”, “"))
            }
            .sortedBy { PRIORITY.indexOf(it.kind) }
        return Focus(merged.take(shown), merged.drop(shown))
    }
}
