package com.gleaped.italianlearning.domain.srs

import com.gleaped.italianlearning.domain.speech.ItalianNumbers
import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict

/**
 * What a review card asks. The kind is read from the card id, so no extra column is stored:
 *  - `v:` / `f:` ids are [RECOGNISE] cards: see the Italian, recall the meaning
 *  - `d:<lemmaId>` is a [RECOGNISE] card the learner added from the dictionary
 *  - `r:<id of the recognise card>` is its [PRODUCE] twin: see the meaning, produce the Italian
 *  - `g:<unitId>:<tipId>` is a [GRAMMAR] card: answer the tip's quick challenge
 */
enum class CardKind { RECOGNISE, PRODUCE, GRAMMAR }

object Cards {
    private const val PRODUCE_PREFIX = "r:"
    private const val GRAMMAR_PREFIX = "g:"

    /** A produce card is added once its recognise card has been known this many times in a row. */
    const val PRODUCE_AFTER_REPETITIONS = 2

    fun kindOf(cardId: String): CardKind = when {
        cardId.startsWith(PRODUCE_PREFIX) -> CardKind.PRODUCE
        cardId.startsWith(GRAMMAR_PREFIX) -> CardKind.GRAMMAR
        else -> CardKind.RECOGNISE
    }

    /**
     * A card set aside because another one already asks the same word: its due day is never reached.
     * Nothing is deleted, and the real due day is still the last review plus the interval.
     */
    const val PARKED_DAY = 9_999_999L

    /** What [duplicates] needs to know of a card. */
    data class Known(val id: String, val front: String, val repetitions: Int, val intervalDays: Int, val reviewed: Boolean)

    /**
     * The ids of course cards that ask a word another course card asks already: the texts' and exam units' flashcards
     * are mostly in their unit's vocabulary too. The best practised of each group stays.
     */
    fun duplicates(cards: List<Known>): List<String> =
        cards.filter { isCourseWord(it.id.removePrefix(PRODUCE_PREFIX)) }
            .groupBy { kindOf(it.id) to it.front.trim().lowercase() }
            .values.filter { it.size > 1 }
            .flatMap { group ->
                val best = compareByDescending<Known> { it.reviewed }.thenByDescending { it.repetitions }.thenByDescending { it.intervalDays }
                    .thenByDescending { "v:" in it.id.take(4) }.thenBy { it.id }
                group.sortedWith(best).drop(1).map { it.id }
            }

    private fun isCourseWord(id: String): Boolean = id.startsWith("v:") || id.startsWith("f:")

    /** Words of the reading and listening libraries are for understanding, so they stay one card each. */
    fun wantsTwin(sourceUnitId: String): Boolean = !sourceUnitId.startsWith("lib-")

    fun produceId(recogniseCardId: String): String = PRODUCE_PREFIX + recogniseCardId

    /** Source "unit" of cards added from the dictionary. */
    const val DICTIONARY_UNIT_ID = "~dizionario"

    fun dictionaryId(lemmaId: Long): String = "d:$lemmaId"

    /** The meaning side of a dictionary card: the first few senses, most common first. */
    fun dictionaryBack(glosses: List<String>, limit: Int = 3): String =
        glosses.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(limit).joinToString("; ")

    fun grammarId(unitId: String, tipId: String): String = "$GRAMMAR_PREFIX$unitId:$tipId"

    /** The tip id of a grammar card whose unit is [unitId], or null. */
    fun tipIdOf(cardId: String, unitId: String): String? =
        cardId.removePrefix("$GRAMMAR_PREFIX$unitId:").takeIf { it != cardId && it.isNotBlank() }

    private val BRACKETED = Regex("\\s*\\([^)]*\\)")
    private val ARTICLE_WORDS = setOf("il", "lo", "la", "i", "gli", "le", "un", "uno", "una")
    private val ARTICLE = Regex("^(il|lo|la|i|gli|le|un|uno|una)\\s+|^(l|un)['’]\\s*", RegexOption.IGNORE_CASE)
    const val GAP = "_____"

    /** The Italian of a card without bracketed notes: "l'umido (m.)" -> "l'umido". */
    private fun plain(front: String): String = BRACKETED.replace(front, " ").replace(Regex("\\s+"), " ").trim()

    /**
     * Answers accepted when the learner types the Italian of a card: the whole entry, each
     * alternative of "a / b", and each of those without its article.
     */
    fun acceptedRecall(front: String): List<String> {
        val whole = plain(front)
        val pieces = whole.split('/').map { it.trim() }.filter { it.isNotEmpty() }
        // "il/la collega": the bare articles are not answers, but "il collega" is.
        val noun = pieces.lastOrNull()?.let { ARTICLE.replace(it, "").trim() }.orEmpty()
        val parts = pieces.map { if (it.lowercase() in ARTICLE_WORDS) "$it $noun".trim() else it }
            .filter { it.lowercase() !in ARTICLE_WORDS }
        val base = (listOf(whole) + parts).distinct()
        return (base + base.map { ARTICLE.replace(it, "").trim() }).filter { it.isNotEmpty() }.distinct()
    }

    /** [main] with the [extra] items spread through it, one after every third item, the rest at the end. */
    fun <T> spread(main: List<T>, extra: List<T>): List<T> {
        if (extra.isEmpty()) return main
        val out = ArrayList<T>(main.size + extra.size)
        var next = 0
        main.forEachIndexed { index, item ->
            out += item
            if ((index + 1) % 3 == 0 && next < extra.size) out += extra[next++]
        }
        while (next < extra.size) out += extra[next++]
        return out
    }

    /** Grades a typed recall; accents only off is "almost". */
    fun gradeRecall(typed: String, front: String): Verdict = Grader.gradeTyped(typed, acceptedRecall(front) + otherArticle(front)).verdict

    /** "un cane" for "il cane": the other article of the same gender is as right. An elided "l'" does not tell the gender, so its two are left out. */
    private fun otherArticle(front: String): List<String> = plain(front).split('/').map { it.trim() }.mapNotNull { entry ->
        val article = entry.substringBefore(' ', "").lowercase()
        val noun = entry.substringAfter(' ').trim()
        OTHER_ARTICLE[article]?.takeIf { noun.isNotEmpty() && ' ' !in noun && noun.first().lowercaseChar() !in "aeiouàèéìòù" }?.let { "$it $noun" }
    }

    private val OTHER_ARTICLE = mapOf("il" to "un", "lo" to "uno", "la" to "una", "un" to "il", "uno" to "lo", "una" to "la")

    /**
     * A spoken answer: the best of the recogniser's [alternatives]. Speech often comes with a
     * word around it ("allora, il cane"), so an accepted form said inside a longer phrase counts
     * as right. Accents are the recogniser's spelling, not the learner's, so "almost" counts as right.
     */
    fun gradeSpoken(alternatives: List<String>, front: String): SpokenRecall? {
        val heard = alternatives.filter { it.isNotBlank() }
        if (heard.isEmpty()) return null
        val accepted = acceptedRecall(front).map { AnswerNormalizer.tokens(it) }.filter { it.isNotEmpty() }
        fun verdictOf(alt: String): Verdict {
            // Recognisers write "sette" as "7".
            if (ItalianNumbers.spellOut(alt).any { gradeRecall(it, front) != Verdict.WRONG }) return Verdict.CORRECT
            val words = AnswerNormalizer.tokens(alt)
            return if (accepted.any { containsRun(words, it) }) Verdict.CORRECT else Verdict.WRONG
        }
        val graded = heard.map { SpokenRecall(it, verdictOf(it)) }
        return graded.firstOrNull { it.verdict == Verdict.CORRECT } ?: graded.first()
    }

    private fun containsRun(words: List<String>, run: List<String>): Boolean {
        if (run.size > words.size) return false
        return (0..words.size - run.size).any { start -> run.indices.all { words[start + it] == run[it] } }
    }

    /**
     * [example] with the card's word replaced by a gap, as context for producing it; null when
     * the word does not occur in the example as written (for instance a conjugated verb).
     */
    fun cloze(example: String?, front: String): String? {
        if (example.isNullOrBlank()) return null
        val candidates = acceptedRecall(front).sortedByDescending { it.length }
        for (candidate in candidates) {
            if (AnswerNormalizer.wordCount(candidate) == 0) continue
            val pattern = Regex("(?<![\\p{L}])" + Regex.escape(candidate) + "(?![\\p{L}])", RegexOption.IGNORE_CASE)
            val match = pattern.find(example) ?: continue
            return example.replaceRange(match.range, GAP)
        }
        return null
    }
}

/** What the recogniser heard for a review card, and whether it was the right Italian. */
data class SpokenRecall(val heard: String, val verdict: Verdict)
