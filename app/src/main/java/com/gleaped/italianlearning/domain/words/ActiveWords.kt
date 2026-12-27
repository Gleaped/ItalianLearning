package com.gleaped.italianlearning.domain.words

import com.gleaped.italianlearning.domain.phrases.PhraseUse
import com.gleaped.italianlearning.domain.phrases.Repertoire
import com.gleaped.italianlearning.domain.srs.CardKind
import com.gleaped.italianlearning.domain.srs.Cards
import com.gleaped.italianlearning.domain.srs.WordInSentence
import com.gleaped.italianlearning.domain.tutor.Reading

/** A deck word the learner knows and could start to use. [rank] is its place in the frequency list. */
data class WordToUse(val cardId: String, val front: String, val back: String, val example: String?, val rank: Int)

/** What picking a word needs to know of a deck card. */
data class DeckWord(val cardId: String, val unitId: String, val front: String, val back: String, val example: String?, val intervalDays: Int, val repetitions: Int)

/**
 * The words that come out in the learner's own speech and writing, counted once a day each. Everybody
 * understands far more words than they use, and a word crosses over by being used, not by being read once
 * more: so the app keeps the two apart, and picks from the gap between them. Pure Kotlin.
 */
object ActiveWords {
    /** Days of use after which a word is the learner's own. */
    const val OWNED_DAYS = Repertoire.OWNED_DAYS

    /** A card that waits this long is known well enough to be tried out. */
    const val KNOWN_DAYS = 7

    private val WORD = Regex("\\p{L}+")
    private val CONTENT = setOf("noun", "verb", "adj", "adv")

    /** The dictionary words behind the forms of [text], names and small grammar words left out. */
    fun lemmas(text: String, readings: (String) -> List<Reading>): Set<String> {
        val out = LinkedHashSet<String>()
        for (m in WORD.findAll(text)) {
            if (m.value.length < 2 || (m.value.first().isUpperCase() && !opensSentence(text, m.range.first))) continue
            val best = readings(m.value.lowercase()).firstOrNull()?.lemma ?: continue
            if (best.pos in CONTENT) out += best.lemma.lowercase()
        }
        return out
    }

    private fun opensSentence(text: String, at: Int): Boolean {
        val before = text.substring(0, at).trimEnd(' ', '\n', '"', '“', '«', '(', '-', '—', '’', '\'')
        return before.isEmpty() || before.last() in ".!?…:"
    }

    /** On how many days the word of a card was used. */
    fun days(front: String, uses: Map<String, PhraseUse>): Int =
        WordInSentence.headword(front)?.let { head -> WordInSentence.names(head).maxOf { uses[it]?.days ?: 0 } } ?: 0

    /** Words used for the first time in the [last] days up to [today], newest first. */
    fun fresh(uses: Map<String, PhraseUse>, today: Long, last: Int = 7): List<String> =
        uses.entries.filter { it.value.days == 1 && today - it.value.lastDay < last }.sortedWith(compareBy({ -it.value.lastDay }, { it.key })).map { it.key }

    /** Before this many words are on record, nearly every word is a first and says nothing. */
    const val ENOUGH_FOR_FIRSTS = 150

    /** Today's firsts, for the end of the session; none while the record is young. */
    fun firstsToday(uses: Map<String, PhraseUse>, today: Long): List<String> =
        if (uses.size < ENOUGH_FOR_FIRSTS) emptyList() else fresh(uses, today, last = 1)

    /** The commonest sixty are in every sentence; the rarest are for reading. */
    private val ANY_RANK = 60..8000

    /** Which part of the frequency list suits the learner: commoner words are surely used already, rarer ones can wait. */
    fun ranks(level: String): IntRange = when (level) {
        "A1" -> 60..1500
        "A2" -> 300..2500
        "B1" -> 700..4000
        "B2" -> 1200..6000
        else -> 2000..8000
    }

    /**
     * Known words not yet the learner's own, the most useful first. Those outside the learner's part of the frequency
     * list only fill up a round, nearest first, when that part has too few. [ranks] gives the rank of a normalised word, and
     * [resting] says which cards were tried lately.
     */
    fun toUse(
        deck: List<DeckWord>,
        uses: Map<String, PhraseUse>,
        level: String,
        rankOf: (headword: String) -> Int?,
        resting: (cardId: String) -> Boolean,
    ): List<WordToUse> {
        val range = ranks(level)
        val all = deck.asSequence()
            .filter { Cards.kindOf(it.cardId) == CardKind.RECOGNISE && it.intervalDays >= KNOWN_DAYS && it.repetitions > 0 && !resting(it.cardId) }
            .mapNotNull { card ->
                val head = WordInSentence.headword(card.front)?.takeIf { it.length > 2 } ?: return@mapNotNull null
                if (days(card.front, uses) >= OWNED_DAYS) return@mapNotNull null
                val rank = rankOf(head)?.takeIf { it in ANY_RANK } ?: return@mapNotNull null
                WordToUse(card.cardId, card.front, card.back, card.example, rank)
            }
            .distinctBy { WordInSentence.headword(it.front) }
            .toList()
        val (suited, others) = all.partition { it.rank in range }
        // Once used, a word is worth keeping warm before another is started.
        val best = suited.sortedWith(compareByDescending<WordToUse> { days(it.front, uses) }.thenBy { it.rank })
        val missing = (OwnSentence.SIZE - best.size).coerceAtLeast(0)
        return best + others.sortedBy { if (it.rank < range.first) range.first - it.rank else it.rank - range.last }.take(missing)
    }
}

/** The round "Una frase tua": a sentence of one's own for a few known words. Pure Kotlin. */
object OwnSentence {
    const val SIZE = 4

    /** Fewer words than this make no round. */
    const val MIN_WORDS = 3
    private const val MIN_LENGTH = 3

    enum class Fit { GOOD, NO_WORD, TOO_SHORT, SAME }

    /** The first of [answers] that holds the word, and how it fits; the best guess when none does. */
    fun check(answers: List<String>, word: WordToUse, readings: (String) -> List<Reading>): Pair<String, Fit> {
        val said = answers.map { it.trim() }.filter { it.isNotEmpty() }
        val with = said.firstOrNull { WordInSentence.gap(it, word.front, readings = readings) != null }
            ?: return said.firstOrNull().orEmpty() to Fit.NO_WORD
        val fit = when {
            with.split(' ').size < MIN_LENGTH -> Fit.TOO_SHORT
            word.example != null && Repertoire.tokens(with) == Repertoire.tokens(word.example) -> Fit.SAME
            else -> Fit.GOOD
        }
        return with to fit
    }

    private val STARTERS = mapOf(
        "A1" to listOf("Oggi…", "A casa…", "Mi piace…", "Ogni giorno…", "Nella mia città…", "Non…"),
        "A2" to listOf("Ieri…", "Domani…", "La settimana scorsa…", "Non mi piace…", "Quando ho tempo…", "Con i miei amici…"),
        "B1" to listOf("L'ultima volta che…", "Quando avevo dieci anni…", "Mi piacerebbe…", "Secondo me…", "Prima di uscire…", "Tra qualche anno…"),
        "B2" to listOf("Se avessi più tempo…", "Mi dà fastidio che…", "È da anni che…", "Spero che…", "Anche se…", "A pensarci bene…"),
    )

    /** A way to begin, for whoever has no idea: another one for each word. */
    fun starter(level: String, index: Int): String {
        val all = STARTERS[level] ?: STARTERS.getValue("B2")
        return all[Math.floorMod(index, all.size)]
    }
}
