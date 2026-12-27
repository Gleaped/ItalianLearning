package com.gleaped.italianlearning.domain.life

import kotlin.math.ln

/** An English sentence and how it is said in Italian: one way, or two. */
data class FoundSentence(val english: String, val italian: List<String>, val own: Boolean)

/**
 * "Come si dice…?": about 100,000 English sentences with their Italian, searched on the phone. It finds
 * whole sentences close to the one typed, so the learner sees how the thing is said ("I'm running late" is
 * "sono in ritardo") and changes a word, where a dictionary would hand over the pieces. Made by
 * tools/dictionary/sentences.py. Pure Kotlin.
 */
class SentenceBank(private val text: String) {
    /** Where each line begins, with one more at the end. */
    private val starts: IntArray
    private val postings: Map<String, IntArray>
    private val weight: HashMap<String, Float>
    /** The weight of all the words of each sentence. */
    private val total: FloatArray

    val size: Int get() = starts.size - 1

    init {
        val at = ArrayList<Int>(110_000)
        var i = 0
        while (i < text.length) {
            at += i
            val end = text.indexOf('\n', i)
            i = if (end < 0) text.length else end + 1
        }
        at += text.length
        starts = at.toIntArray()
        val lists = HashMap<String, IntList>()
        for (line in 0 until size) words(english(line)).toSet().forEach { lists.getOrPut(it) { IntList() }.add(line) }
        postings = lists.mapValues { it.value.trimmed() }
        weight = HashMap(postings.size * 2)
        postings.forEach { (word, lines) -> weight[word] = ln(size.toFloat() / (1 + lines.size)).coerceAtLeast(0.05f) }
        total = FloatArray(size)
        postings.forEach { (word, lines) -> lines.forEach { total[it] += weight.getValue(word) } }
    }

    private fun english(line: Int): String = text.substring(starts[line], text.indexOf('\t', starts[line]))

    private fun found(line: Int): FoundSentence {
        val parts = text.substring(starts[line], starts[line + 1]).trimEnd('\n').split('\t')
        return FoundSentence(parts[0], parts.getOrElse(1) { "" }.split(" | "), parts.getOrNull(2) == "a")
    }

    /** The sentences closest to [query], best first; empty when nothing says much the same. */
    fun find(query: String, limit: Int = 8): List<FoundSentence> {
        val asked = words(query)
        val unique = asked.toSet()
        if (unique.isEmpty() || size == 0) return emptyList()
        // A word the bank has never seen still counts against what is found.
        val unknown = ln(size.toFloat())
        val sum = unique.sumOf { (weight[it] ?: unknown).toDouble() }.toFloat()
        val shared = FloatArray(size)
        unique.forEach { w -> postings[w]?.forEach { shared[it] += weight.getValue(w) } }
        val pairs = asked.zipWithNext().toSet()
        return (0 until size)
            .filter { shared[it] > 0f }
            .map { it to 2 * shared[it] / (sum + total[it]) }
            .sortedByDescending { it.second }
            .take(CANDIDATES)
            .map { (line, score) ->
                val sentence = found(line)
                val same = if (pairs.isEmpty()) 0f else words(sentence.english).zipWithNext().toSet().count { it in pairs }.toFloat() / pairs.size
                sentence to score + IN_ORDER * same + if (sentence.own) OWN else 0f
            }
            .filter { it.second >= ENOUGH }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.italian.first() }
            .take(limit)
    }

    /** A list of ints without a box for each. */
    private class IntList {
        private var data = IntArray(4)
        private var n = 0
        fun add(v: Int) {
            if (n == data.size) data = data.copyOf(n * 2)
            data[n++] = v
        }
        fun trimmed(): IntArray = data.copyOf(n)
    }

    companion object {
        private const val CANDIDATES = 80
        private const val IN_ORDER = 0.3f
        private const val OWN = 0.1f
        private const val ENOUGH = 0.55f

        private val WORD = Regex("[a-z]+")
        private val SHORT = listOf(
            "won't" to "will not", "can't" to "can not", "cannot" to "can not", "let's" to "let us", "gonna" to "going to", "wanna" to "want to",
            "n't" to " not", "'re" to " are", "'ve" to " have", "'ll" to " will", "'d" to " would", "'m" to " am",
        )
        private val IS = Regex("\\b(it|he|she|that|what|there|where|who|how|here)'s\\b")
        private val ENDINGS = listOf("ing", "ed", "es", "s")

        /** The words of an English sentence, short forms written out and endings taken off. */
        fun words(sentence: String): List<String> {
            var s = sentence.lowercase().replace('’', '\'')
            SHORT.forEach { (from, to) -> s = s.replace(from, to) }
            s = IS.replace(s, "$1 is")
            return WORD.findAll(s).map { stem(it.value) }.toList()
        }

        private fun stem(word: String): String {
            val end = ENDINGS.firstOrNull { word.endsWith(it) && word.length - it.length >= 3 }
            val root = if (end == null) word else word.dropLast(end.length)
            return if (root.length > 3 && root.endsWith('e')) root.dropLast(1) else root
        }
    }
}
