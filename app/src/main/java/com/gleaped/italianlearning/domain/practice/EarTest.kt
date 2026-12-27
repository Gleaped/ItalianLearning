package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** A real person's sentence: [clip] is its recording in assets/voices/real. */
data class EarLine(val clip: String, val text: String)

/** A word of the sentence, and whether it was caught. */
data class EarWord(val text: String, val caught: Boolean)

/** One test: the share of words caught, in per cent, and the clips it used. */
data class EarResult(val epochDay: Long, val percent: Int, val clips: List<String>)

/**
 * "Prova d'orecchio": once a month six sentences said by real people, each a little quicker than the last, heard
 * twice at most and written down. The share of the words caught is one plain number that can be compared over months. The sentences are heard
 * nowhere else in the app, so it measures the ear and not the memory. Pure Kotlin.
 */
object EarTest {
    /** How fast each sentence plays: the same steps every time, or two results could not be compared. */
    val SPEEDS = listOf(1f, 1f, 1.2f, 1.2f, 1.4f, 1.4f)
    const val HEARINGS = 2
    const val DAYS_BETWEEN = 28L

    fun parse(text: String): List<EarLine> = text.lineSequence().map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && '|' in it }
        .map { EarLine(it.substringBefore('|').trim(), it.substringAfter('|').trim()) }.toList()

    /**
     * Six sentences: a short, a middling and a long one by a woman and the same by a man, so that every test is as
     * hard as the last. [lines] go from the shortest to the longest; those of earlier tests come back only when there are no others.
     */
    fun pick(lines: List<EarLine>, log: List<EarResult>, random: Random = Random.Default): List<EarLine> {
        val times = log.flatMap { it.clips }.groupingBy { it }.eachCount()
        val womanFirst = random.nextBoolean()
        val chosen = listOf('w', 'm').map { who ->
            val own = lines.filter { it.clip.startsWith(who) }
            val third = (own.size + 2) / 3
            own.chunked(third.coerceAtLeast(1)).map { part -> part.shuffled(random).minBy { times[it.clip] ?: 0 } }
        }
        val (first, second) = if (womanFirst) chosen else chosen.reversed()
        return first.zip(second).flatMap { (a, b) -> listOf(a, b) }
    }

    /**
     * The words of [said] with those found in [typed], in the same order. A letter left out or doubled is a slip of the pen,
     * but the last letter counts: it is what the ear has to catch.
     */
    fun mark(typed: String, said: String): List<EarWord> {
        val words = said.split(' ').filter { w -> w.any { it.isLetterOrDigit() } }
        // "l'acqua" is two words for the ear.
        val asked = words.flatMapIndexed { i, w -> AnswerNormalizer.tokens(w).map { i to it } }
        val got = AnswerNormalizer.tokens(typed)
        val best = Array(asked.size + 1) { IntArray(got.size + 1) }
        for (i in asked.indices.reversed()) for (j in got.indices.reversed()) {
            best[i][j] = maxOf(best[i + 1][j], best[i][j + 1], if (same(asked[i].second, got[j])) best[i + 1][j + 1] + 1 else 0)
        }
        val caught = BooleanArray(asked.size)
        var i = 0
        var j = 0
        while (i < asked.size && j < got.size) {
            when {
                same(asked[i].second, got[j]) && best[i][j] == best[i + 1][j + 1] + 1 -> { caught[i] = true; i++; j++ }
                best[i + 1][j] >= best[i][j + 1] -> i++
                else -> j++
            }
        }
        val parts = asked.indices.groupBy { asked[it].first }
        return words.mapIndexed { at, w -> EarWord(w, parts[at].orEmpty().all { caught[it] }) }
    }

    private val SILENT = mapOf("ho" to "o", "hai" to "ai", "ha" to "a", "hanno" to "anno")

    private fun same(asked: String, typed: String): Boolean {
        val a = SILENT[asked] ?: asked
        val b = SILENT[typed] ?: typed
        if (a == b) return true
        if (a.length < 5 || b.length < 4 || abs(a.length - b.length) > 1 || a.last() != b.last()) return false
        return oneSlip(a, b)
    }

    /** One letter changed, missing or too many. */
    private fun oneSlip(a: String, b: String): Boolean {
        val start = a.commonPrefixWith(b).length
        val end = a.drop(start).commonSuffixWith(b.drop(start)).length
        return maxOf(a.length, b.length) - start - end <= 1
    }

    fun percent(marked: List<List<EarWord>>): Int {
        val all = marked.flatten()
        return if (all.isEmpty()) 0 else (100.0 * all.count { it.caught } / all.size).roundToInt()
    }

    /** What the lost words have in common: true when most of them are the little ones, which Parole piccole trains. Null when next to nothing was lost. */
    fun mostlySmall(marked: List<List<EarWord>>): Boolean? {
        val lost = marked.flatten().filter { !it.caught }
        if (lost.size < 3) return null
        return lost.count { SmallWords.isSmall(it.text) } * 2 > lost.size
    }

    /** What a result means for listening outside the app. */
    fun meaning(percent: Int): Pair<String, String> = when {
        percent >= 95 -> "Orecchio da italiano" to "You catch practically every word, even when they hurry. Time to choose what you listen to for pleasure."
        percent >= 85 -> "Orecchio fino" to "You catch nearly every word. Podcasts made for Italians are within reach."
        percent >= 65 -> "Orecchio attento" to "You catch most of the words: enough to follow, though details slip by."
        percent >= 40 -> "Orecchio in ascolto" to "You catch about half of the words. The topic is clear, the sentence not yet."
        else -> "Orecchio curioso" to "You catch single words, islands in the stream. Every ear begins there, and this number grows with every hour you listen."
    }

    /** The day the next test is worth taking; null when it already is. */
    fun nextDay(log: List<EarResult>, today: Long): Long? =
        log.lastOrNull()?.let { it.epochDay + DAYS_BETWEEN }?.takeIf { it > today }

    fun encode(log: List<EarResult>): String = log.joinToString(";") { "${it.epochDay}:${it.percent}:${it.clips.joinToString(",")}" }

    fun decode(text: String?): List<EarResult> = text.orEmpty().split(';').mapNotNull { part ->
        val f = part.split(':')
        val day = f.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        val percent = f.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..100 } ?: return@mapNotNull null
        EarResult(day, percent, f.getOrNull(2).orEmpty().split(',').filter { it.isNotEmpty() })
    }.sortedBy { it.epochDay }
}
