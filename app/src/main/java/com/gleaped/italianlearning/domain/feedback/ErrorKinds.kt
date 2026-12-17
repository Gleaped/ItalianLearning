package com.gleaped.italianlearning.domain.feedback

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer

/** What kind of slip a wrong typed answer was. Learner corpora show most errors fall in a few of these. */
enum class ErrorKind(val italian: String, val english: String, val tip: String) {
    ARTICLE("Articolo", "Article", "Check the article: il, lo, la, l', i, gli, le; un, uno, una, un'."),
    PREPOSITION("Preposizione", "Preposition", "Check the preposition, and whether it joins the article: di + il = del, in + la = nella."),
    ENDING("Desinenza", "Ending", "Right word, wrong ending: check gender and number, or the verb's person and tense."),
    WORD_ORDER("Ordine", "Word order", "Right words, different order: check where pronouns, adverbs and adjectives go."),
    SPELLING("Ortografia", "Spelling", "Very close: check the spelling, double consonants especially."),
    MISSING("Parola mancante", "Missing word", "A word is missing."),
    EXTRA("Parola in più", "Extra word", "There is a word too many."),
    WORD_CHOICE("Lessico", "Word choice", "A different word was needed here."),
}

/**
 * Names the kind of mistake in a wrong typed answer by lining it up with the expected answer word
 * by word. Pure Kotlin. Returns null when the two are too different to say anything useful.
 */
object ErrorClassifier {
    val ARTICLES = setOf("il", "lo", "la", "l", "i", "gli", "le", "un", "uno", "una")
    private val SIMPLE_PREPOSITIONS = setOf("di", "a", "da", "in", "con", "su", "per", "tra", "fra", "d")
    private val JOINED_PREPOSITIONS = setOf(
        "del", "dello", "della", "dell", "dei", "degli", "delle", "al", "allo", "alla", "all", "ai", "agli", "alle", "dal", "dallo", "dalla", "dall", "dai", "dagli", "dalle", "nel", "nello", "nella", "nell", "nei", "negli", "nelle", "sul", "sullo", "sulla", "sull", "sui", "sugli", "sulle", "col", "coi",
    )
    val PREPOSITIONS: Set<String> = SIMPLE_PREPOSITIONS + JOINED_PREPOSITIONS

    /** When one answer has several slips, the one named first here is reported ("di il" for "del" is a preposition slip). */
    private val PRIORITY = listOf(
        ErrorKind.PREPOSITION, ErrorKind.ARTICLE, ErrorKind.ENDING, ErrorKind.WORD_ORDER,
        ErrorKind.SPELLING, ErrorKind.MISSING, ErrorKind.EXTRA, ErrorKind.WORD_CHOICE,
    )

    /** Differences beyond this many words: too far apart to name one kind. */
    private const val MAX_DIFFS = 3

    fun tokens(text: String): List<String> =
        AnswerNormalizer.stripAccents(AnswerNormalizer.withoutPunctuation(text))
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

    fun classify(given: String, expected: String): ErrorKind? {
        val a = tokens(given)
        val b = tokens(expected)
        if (a.isEmpty() || b.isEmpty() || a == b) return null
        if (a.size == b.size && a.sorted() == b.sorted()) return ErrorKind.WORD_ORDER
        val diffs = diff(a, b)
        if (diffs.isEmpty() || diffs.size > MAX_DIFFS) return null
        return diffs.map { kindOf(it) }.minByOrNull { PRIORITY.indexOf(it) }
    }

    /** One difference: [given] null = word missing, [expected] null = word extra. */
    private data class Diff(val given: String?, val expected: String?)

    private fun kindOf(d: Diff): ErrorKind {
        val g = d.given
        val e = d.expected
        return when {
            g != null && e != null -> when {
                g in ARTICLES && e in ARTICLES -> ErrorKind.ARTICLE
                g in PREPOSITIONS && e in PREPOSITIONS -> ErrorKind.PREPOSITION
                // "del" for "di", "nella" for "in la": a preposition met an article.
                (g in PREPOSITIONS || g in ARTICLES) && (e in PREPOSITIONS || e in ARTICLES) -> ErrorKind.PREPOSITION
                sameStem(g, e) -> ErrorKind.ENDING
                distance(g, e) <= 2 -> ErrorKind.SPELLING
                else -> ErrorKind.WORD_CHOICE
            }
            e != null -> when (e) {
                in ARTICLES -> ErrorKind.ARTICLE
                in PREPOSITIONS -> ErrorKind.PREPOSITION
                else -> ErrorKind.MISSING
            }
            g != null -> when (g) {
                in ARTICLES -> ErrorKind.ARTICLE
                in PREPOSITIONS -> ErrorKind.PREPOSITION
                else -> ErrorKind.EXTRA
            }
            else -> ErrorKind.WORD_CHOICE
        }
    }

    /** Same word with another ending of up to four letters: parlo / parla, parliamo / parlano, rosso / rosse. */
    fun sameStem(a: String, b: String): Boolean {
        if (a == b || a.length < 3 || b.length < 3) return false
        val common = a.zip(b).takeWhile { (x, y) -> x == y }.count()
        // An ending changes the final letters; "parlo" / "parto" differ inside the word, so that is spelling.
        val endingChanged = a.last() != b.last() || a.length != b.length
        return endingChanged && common >= 3 && a.length - common <= 4 && b.length - common <= 4
    }

    fun distance(a: String, b: String): Int {
        val row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = row[0]
            row[0] = i
            for (j in 1..b.length) {
                val tmp = row[j]
                row[j] = minOf(row[j] + 1, row[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return row[b.length]
    }

    /** Lines the words up (longest common subsequence) and pairs what is left between the matches. */
    private fun diff(a: List<String>, b: List<String>): List<Diff> {
        val n = a.size
        val m = b.size
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            lcs[i][j] = if (a[i] == b[j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        }
        val out = ArrayList<Diff>()
        val gap = ArrayList<String>()
        val missing = ArrayList<String>()
        fun flush() {
            val pairs = minOf(gap.size, missing.size)
            for (k in 0 until pairs) out += Diff(gap[k], missing[k])
            for (k in pairs until gap.size) out += Diff(gap[k], null)
            for (k in pairs until missing.size) out += Diff(null, missing[k])
            gap.clear()
            missing.clear()
        }
        var i = 0
        var j = 0
        while (i < n || j < m) {
            when {
                i < n && j < m && a[i] == b[j] -> { flush(); i++; j++ }
                j < m && (i == n || lcs[i][j + 1] >= lcs[i + 1][j]) -> { missing += b[j]; j++ }
                else -> { gap += a[i]; i++ }
            }
        }
        flush()
        return out
    }
}
