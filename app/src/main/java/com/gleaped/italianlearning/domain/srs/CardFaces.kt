package com.gleaped.italianlearning.domain.srs

import com.gleaped.italianlearning.domain.dictionary.WordNormalizer
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.tutor.Reading

/** How a word card asks its question. */
enum class CardFace {
    /** The word is shown; what does it mean? */
    READ,

    /** The word is only heard; what does it mean? */
    HEAR,

    /** The meaning and a sentence with a gap are shown; which word is missing, in which form? */
    GAP,
}

/**
 * One card, several ways of asking. A word always met in the same way is known only in that way: by eye and not
 * by ear, on its card and not in a sentence. So a word that holds is asked by ear next, and a common one that has no
 * card for the other direction is asked for in a sentence, all on the turns it has anyway. Forgetting it
 * sends it back to the plain card, because the count of right answers starts again. Pure Kotlin.
 */
object CardFaces {
    /** Right answers in a row before a word is asked in another way. */
    const val PLAIN_TIMES = 2

    /** Up to this frequency rank a common word is worth saying oneself, not only understanding. */
    const val USE_TO_RANK = 3000

    fun of(repetitions: Int, canHear: Boolean, hasGap: Boolean): CardFace {
        if (repetitions < PLAIN_TIMES) return CardFace.READ
        val faces = listOfNotNull(CardFace.HEAR.takeIf { canHear }, CardFace.GAP.takeIf { hasGap }, CardFace.READ)
        return faces[(repetitions - PLAIN_TIMES) % faces.size]
    }
}

/** A sentence with one word taken out: [answer] is the form that belongs in [gapped]. */
data class GapSentence(val sentence: String, val gapped: String, val answer: String)

/** Finds a card's word inside a sentence, in whatever form it stands there. */
object WordInSentence {
    private val WORD = Regex("\\p{L}+")

    /** Another word with the same form is no real doubt when it is this many times further down the frequency list. */
    private const val MUCH_RARER = 5

    /** The bare word of a card: "l'azienda (f.)" is azienda; null when the card holds more than one word. */
    fun headword(front: String): String? =
        Cards.acceptedRecall(front).minByOrNull { it.length }?.takeIf { WORD.matches(it) }?.lowercase()

    /** "svegliarsi" is found under "svegliare" too. */
    private fun names(headword: String): Set<String> =
        if (headword.endsWith("rsi")) setOf(headword, headword.removeSuffix("si") + "e") else setOf(headword)

    /**
     * [sentence] without the word of [front]: as the card writes it, or else in another form ("vanno" for andare),
     * which [readings] recognises. With [sure], a form that is as likely to belong to another word does not count:
     * "sale" is salt and goes up.
     */
    fun gap(sentence: String, front: String, sure: Boolean = false, readings: (String) -> List<Reading> = { emptyList() }): GapSentence? {
        val head = headword(front) ?: return literal(sentence, front)
        if (!sure) literal(sentence, front)?.let { return it }
        val names = names(head)
        fun isIt(word: String): Boolean {
            val read = readings(word)
            val mine = read.filter { it.lemma.lemma.lowercase() in names }
            if (!sure || mine.isEmpty()) return mine.isNotEmpty()
            val rank = mine.mapNotNull { it.lemma.freqRank }.minOrNull() ?: return mine.size == read.size
            return (read - mine.toSet()).all { (it.lemma.freqRank ?: Int.MAX_VALUE) / MUCH_RARER >= rank }
        }
        val words = WORD.findAll(sentence).toList()
        // Forms that begin like the word first; the card's own sentence surely holds it, so there any word is tried.
        val found = words.firstOrNull { couldBe(it.value, head) && isIt(it.value) }
            ?: words.takeIf { !sure }?.firstOrNull { isIt(it.value) }
            ?: return null
        return GapSentence(sentence, sentence.replaceRange(found.range, Cards.GAP), found.value)
    }

    private fun literal(sentence: String, front: String): GapSentence? {
        val gapped = Cards.cloze(sentence, front) ?: return null
        val at = gapped.indexOf(Cards.GAP)
        val after = gapped.length - at - Cards.GAP.length
        return GapSentence(sentence, gapped, sentence.substring(at, sentence.length - after))
    }

    /** Whether [word] begins like a form of [headword], so that the dictionary is worth asking. */
    private fun couldBe(word: String, headword: String): Boolean {
        val w = WordNormalizer.normalize(word)
        val h = WordNormalizer.normalize(headword)
        val same = if (h.length <= 4) 2 else 3
        return w.length >= 2 && w.take(same) == h.take(same)
    }

    /**
     * How a typed or spoken answer for the gap did. The right word in another form is "almost": the word was
     * remembered, only its ending was not.
     */
    fun grade(answer: String, gap: GapSentence, front: String): Verdict {
        val exact = Cards.gradeRecall(answer, gap.answer)
        if (exact != Verdict.WRONG) return exact
        return if (Cards.gradeRecall(answer, front) != Verdict.WRONG) Verdict.ALMOST else Verdict.WRONG
    }

    fun gradeSpoken(alternatives: List<String>, gap: GapSentence, front: String): SpokenRecall? {
        val exact = Cards.gradeSpoken(alternatives, gap.answer) ?: return null
        if (exact.verdict == Verdict.CORRECT) return exact
        val base = Cards.gradeSpoken(alternatives, front)
        return if (base?.verdict == Verdict.CORRECT) base.copy(verdict = Verdict.ALMOST) else exact
    }
}
