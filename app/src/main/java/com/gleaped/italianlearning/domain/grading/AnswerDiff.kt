package com.gleaped.italianlearning.domain.grading

/** A word of an answer: its text as written, where it stands in the sentence, and its form for comparing. */
data class AnswerWord(val text: String, val range: IntRange, val key: String)

/**
 * A stretch where the typed answer and the expected one part ways: the words the learner wrote
 * and the words that belong there. One side may be empty (a word missing, or one too many).
 */
data class AnswerChange(
    val given: List<AnswerWord>,
    val expected: List<AnswerWord>,
    /** Index of the first expected word, or where it would stand when [expected] is empty. */
    val expectedIndex: Int,
    /** The same word stands elsewhere in the other answer: only its place is wrong. */
    val moved: Boolean = false,
    /** The words lined up one to one; null on the side where a word has no partner. */
    val pairs: List<Pair<AnswerWord?, AnswerWord?>> = emptyList(),
)

/**
 * A typed answer lined up word by word with the expected one, so that feedback can point at the
 * exact words that differ. Pure Kotlin.
 */
class AnswerDiff private constructor(
    val given: String,
    val expected: String,
    val givenWords: List<AnswerWord>,
    val expectedWords: List<AnswerWord>,
    val changes: List<AnswerChange>,
    /** 0 for the same words; about 1 for each word that differs, less when the two words are alike. */
    val distance: Double,
) {
    /** Character ranges of the words to mark in [given] and in [expected]. */
    val givenMarks: List<IntRange> get() = changes.flatMap { c -> c.given.map { it.range } }
    val expectedMarks: List<IntRange> get() = changes.flatMap { c -> c.expected.map { it.range } }

    /** The share of the longer answer's words that differ: near 1 when the answers have little in common. */
    val changedShare: Double
        get() {
            val words = maxOf(givenWords.size, expectedWords.size)
            if (words == 0) return 0.0
            return maxOf(changes.sumOf { it.given.size }, changes.sumOf { it.expected.size }).toDouble() / words
        }

    /** The same number of words differ in the same number of places. */
    fun sameShape(other: AnswerDiff): Boolean =
        changes.size == other.changes.size && givenMarks.size == other.givenMarks.size && expectedMarks.size == other.expectedMarks.size

    companion object {
        /** The cost of a word without a partner: a little less for short ones, so "vedo lo" for "lo vedo" moves the pronoun. */
        private fun gap(key: String) = 0.7 + 0.012 * minOf(key.length, 10)

        /** "io ho andato" for "sono andato": the pronoun is the optional part, the verb is the mistake. */
        private fun gapGiven(key: String) = if (key in SUBJECTS) 0.3 else gap(key)
        private val SUBJECTS = setOf("io", "tu", "lui", "lei", "noi", "voi", "loro")

        // Letters and digits, with the apostrophe that closes an elided word: "dell'acqua" is dell' + acqua.
        private val WORD = Regex("[\\p{L}\\p{N}]+['’‘ʼ`´]?")

        fun words(text: String): List<AnswerWord> = WORD.findAll(text).map { m ->
            AnswerWord(m.value, m.range, AnswerNormalizer.keyOf(m.value))
        }.toList()

        fun of(given: String, expected: String): AnswerDiff {
            val a = words(given)
            val b = words(expected)
            val n = a.size
            val m = b.size
            val cost = Array(n + 1) { DoubleArray(m + 1) }
            for (i in n downTo 0) for (j in m downTo 0) {
                cost[i][j] = when {
                    i == n && j == m -> 0.0
                    i == n -> cost[i][j + 1] + gap(b[j].key)
                    j == m -> cost[i + 1][j] + gapGiven(a[i].key)
                    else -> minOf(
                        cost[i + 1][j + 1] + difference(a[i].key, b[j].key),
                        cost[i + 1][j] + gapGiven(a[i].key),
                        cost[i][j + 1] + gap(b[j].key),
                    )
                }
            }
            val changes = ArrayList<AnswerChange>()
            var from = ArrayList<AnswerWord>()
            var to = ArrayList<AnswerWord>()
            var pairs = ArrayList<Pair<AnswerWord?, AnswerWord?>>()
            fun close(j: Int) {
                if (from.isEmpty() && to.isEmpty()) return
                changes += AnswerChange(from, to, j - to.size, pairs = pairs)
                from = ArrayList()
                to = ArrayList()
                pairs = ArrayList()
            }
            var i = 0
            var j = 0
            while (i < n || j < m) {
                val step = if (i < n && j < m) difference(a[i].key, b[j].key) else Double.MAX_VALUE
                when {
                    i < n && j < m && near(cost[i][j], cost[i + 1][j + 1] + step) -> {
                        if (step == 0.0) {
                            close(j)
                        } else {
                            // Two words changed side by side are two changes, unless one side has more words.
                            if (from.size == to.size) close(j)
                            from += a[i]
                            to += b[j]
                            pairs += a[i] to b[j]
                        }
                        i++
                        j++
                    }
                    i < n && near(cost[i][j], cost[i + 1][j] + gapGiven(a[i].key)) -> {
                        pairs += a[i] to null
                        from += a[i++]
                    }
                    else -> {
                        pairs += null to b[j]
                        to += b[j++]
                    }
                }
            }
            close(m)
            return AnswerDiff(given, expected, a, b, markMoved(changes), cost[0][0])
        }

        private fun near(x: Double, y: Double) = kotlin.math.abs(x - y) < 1e-9

        /** A word missing in one place and extra in another has only moved. */
        private fun markMoved(changes: List<AnswerChange>): List<AnswerChange> {
            val out = changes.toMutableList()
            for (x in out.indices) {
                val extra = out[x]
                if (extra.moved || extra.expected.isNotEmpty()) continue
                val y = out.indices.firstOrNull { k ->
                    !out[k].moved && out[k].given.isEmpty() && sameWords(out[k].expected, extra.given)
                } ?: continue
                out[x] = extra.copy(moved = true)
                out[y] = out[y].copy(moved = true)
            }
            return out
        }

        /** The same words, or their short form before a vowel: "la" and "l'". */
        private fun sameWords(a: List<AnswerWord>, b: List<AnswerWord>): Boolean = a.size == b.size && a.indices.all { i ->
            val x = a[i].key
            val y = b[i].key
            x == y || (x.endsWith('\'') && y.length == x.length && y.dropLast(1) == x.dropLast(1)) ||
                (y.endsWith('\'') && x.length == y.length && x.dropLast(1) == y.dropLast(1))
        }

        /** 0 for the same word, 0.2 when only accents differ, up to 1.2 for unrelated words. */
        fun difference(a: String, b: String): Double {
            if (a == b) return 0.0
            val x = AnswerNormalizer.stripAccents(a).trimEnd('\'')
            val y = AnswerNormalizer.stripAccents(b).trimEnd('\'')
            if (x == y) return 0.2
            return 0.4 + 0.8 * distance(x, y) / maxOf(x.length, y.length)
        }

        /** Letters to change, add or drop to turn [a] into [b]. */
        fun distance(a: String, b: String): Int {
            val row = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = row[0]
                row[0] = i
                for (j in 1..b.length) {
                    val above = row[j]
                    row[j] = minOf(above + 1, row[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                    prev = above
                }
            }
            return row[b.length]
        }
    }
}
