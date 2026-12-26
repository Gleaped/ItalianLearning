package com.gleaped.italianlearning.domain.dictionary

import kotlin.math.log10

/**
 * Finds Italian words from English. The dictionary is written Italian to English, so this looks the
 * English word up in the meanings: an entry whose first meaning is exactly that word comes before one
 * that only mentions it, and among equals the more common Italian word wins. Pure Kotlin.
 */
object EnglishSearch {
    private val LEAD = Regex("^(?:to|the|a|an)\\s+")
    private val NOTE = Regex("\\([^)]*\\)")
    private const val NO_MATCH = 100.0
    private const val MENTION = 4.0

    /** The word to look for: lowercase, without "to" or an article. */
    fun term(query: String): String = LEAD.replace(query.trim().lowercase(), "").trim()

    /** Whether one of the first meanings of [row] is [english] itself, not only a longer one that mentions it. */
    fun means(english: String, row: LemmaRow): Boolean = distance(term(english), row) < MENTION - 1

    fun rank(term: String, rows: List<LemmaRow>): List<LemmaRow> = rows
        .map { it to distance(term, it) }
        .filter { it.second < NO_MATCH }
        .sortedBy { (row, distance) -> distance * 0.7 + log10((row.freqRank ?: 100_000).toDouble().coerceAtLeast(1.0)) * 0.8 }
        .map { it.first }

    /** 0 when the first meaning is [term] itself; more for later meanings and for mentions inside a longer one. */
    private fun distance(term: String, row: LemmaRow): Double {
        val whole = Regex("(?<![a-z])" + Regex.escape(term) + "(?![a-z])")
        var best = NO_MATCH
        row.glosses.forEachIndexed { sense, gloss ->
            NOTE.replace(gloss.lowercase(), "").split(',').forEachIndexed { i, raw ->
                val meaning = LEAD.replace(raw.trim().trimEnd('.'), "").trim()
                val found = when {
                    meaning == term -> (if (sense > 0) 1.0 else 0.0) + (if (i > 0) 0.5 else 0.0) + (if (sense > 2) 1.0 else 0.0)
                    whole.containsMatchIn(meaning) -> MENTION + (if (sense > 0) 1.0 else 0.0)
                    else -> NO_MATCH
                }
                if (found < best) best = found
            }
        }
        return best
    }
}
