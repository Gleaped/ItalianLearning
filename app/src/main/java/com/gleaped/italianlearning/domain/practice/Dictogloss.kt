package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.reading.ReadAlong
import com.gleaped.italianlearning.domain.speech.SpokenWord
import com.gleaped.italianlearning.domain.speech.SpokenWords

/** A short stretch of a reading passage to hear and write back. */
data class GlossText(val id: String, val level: String, val title: String, val sentences: List<String>, val source: String? = null) {
    val text: String get() = sentences.joinToString(" ")
}

/** How much of the text came back: every word marked, and the share of the words that carry meaning. */
data class GlossResult(val words: List<SpokenWord>, val keyCaught: Int, val keyTotal: Int) {
    val percent: Int get() = if (keyTotal == 0) 0 else keyCaught * 100 / keyTotal
}

/**
 * "Ricostruisci", a dictogloss: hear a short text twice at normal speed, without seeing it, then
 * write it back as fully as you can. Rebuilding a text makes the learner notice the gap between
 * what they understood and what they can produce (noticing, the output hypothesis), and pushes
 * attention onto the small words and endings that listening alone lets slip.
 */
object Dictogloss {
    const val PLAYS = 2
    const val MIN_WORDS = 18
    const val MAX_WORDS = 45
    val LEVELS = listOf("A2", "B1", "B2", "C1")

    private val LEVEL_IN_ID = Regex("-(a1|a2|b1|b2|c1)-")

    /** Words that carry little meaning on their own; recall is scored on the rest. */
    internal val FUNCTION_WORDS = setOf(
        "il", "lo", "la", "i", "gli", "le", "l", "un", "uno", "una", "di", "a", "da", "in", "con", "su", "per", "tra", "fra",
        "e", "o", "ma", "che", "non", "si", "mi", "ti", "ci", "vi", "ne", "del", "della", "dei", "delle", "degli", "dello",
        "al", "alla", "ai", "alle", "agli", "allo", "dal", "dalla", "nel", "nella", "nei", "nelle", "sul", "sulla", "è",
    )

    /** The level of [unit]: its own, the one in a library unit's id, or B2 for the CELI 3 track. */
    fun levelOf(unit: CourseUnit): String? = when {
        unit.level in LEVELS -> unit.level
        unit.level == "CELI3" -> "B2"
        else -> LEVEL_IN_ID.find(unit.id)?.groupValues?.get(1)?.uppercase()?.takeIf { it in LEVELS }
    }

    /** Consecutive sentences of [passage], [MIN_WORDS] to [MAX_WORDS] words each; shorter tails are dropped. */
    fun chunks(passage: String): List<List<String>> {
        val out = ArrayList<List<String>>()
        var cur = ArrayList<String>()
        var words = 0
        for (s in ReadAlong.sentences(passage)) {
            val n = AnswerNormalizer.wordCount(s)
            if (words > 0 && words + n > MAX_WORDS) {
                if (words >= MIN_WORDS) out += cur
                cur = ArrayList()
                words = 0
            }
            cur += s
            words += n
            if (words >= MIN_WORDS) {
                out += cur
                cur = ArrayList()
                words = 0
            }
        }
        return out.filter { c -> c.sumOf { AnswerNormalizer.wordCount(it) } in MIN_WORDS..MAX_WORDS }
    }

    /** Every text at [level] from the reading passages of [units]. */
    fun texts(units: Collection<CourseUnit>, level: String): List<GlossText> =
        units.filter { levelOf(it) == level }.sortedBy { it.id }.flatMap { unit ->
            unit.lessons.flatMap { lesson ->
                lesson.exercises.filterIsInstance<Reading>().flatMapIndexed { ri, r ->
                    chunks(r.passage).mapIndexed { ci, c -> GlossText("${lesson.id}:$ri:$ci", level, r.title.ifBlank { lesson.title }, c, r.passage) }
                }
            }
        }

    /** The text for a day; [shift] steps to the next one ("Another text"). */
    fun pick(texts: List<GlossText>, epochDay: Long, shift: Int): GlossText? =
        if (texts.isEmpty()) null else texts[Math.floorMod(epochDay * 7 + shift, texts.size.toLong()).toInt()]

    fun score(attempt: String, text: GlossText): GlossResult {
        val marks = SpokenWords.mark(attempt, text.text)
        val key = marks.filter { m -> AnswerNormalizer.tokens(m.text).any { it !in FUNCTION_WORDS && it.length > 1 } }
        return GlossResult(marks, key.count { it.heard }, key.size)
    }
}
