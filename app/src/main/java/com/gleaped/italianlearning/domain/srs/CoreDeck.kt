package com.gleaped.italianlearning.domain.srs

import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.dictionary.LemmaRow

/**
 * "Parole di base": the most frequent nouns, verbs, adjectives and adverbs of Italian, fed into the
 * review deck a few a day in order of frequency, skipping words the course already teaches.
 * Function words (articles, prepositions, pronouns) are left to the lessons. Pure Kotlin.
 */
object CoreDeck {
    /** Source "unit" of core-word cards. */
    const val UNIT_ID = "~core"

    /** Words more frequent than this rank are taken as known at B1 and not offered. */
    const val START_RANK = 250

    /** Where the core words begin for a learner who started at [level]: past what that level already knows. */
    fun startRank(level: StartLevel): Int = when (level) {
        StartLevel.A1 -> 0
        StartLevel.A2 -> 120
        StartLevel.B1 -> START_RANK
        StartLevel.B2 -> 1500
    }

    /** Rank after which no more words are offered. */
    const val END_RANK = 6000

    const val DEFAULT_PER_DAY = 5
    const val MAX_PER_DAY = 15

    /** No more words are added while this many new cards are already waiting. */
    const val MAX_WAITING = 60

    /** Parts of speech worth learning one by one. */
    val POS = setOf("noun", "verb", "adj", "adv")

    /** Less common words that are no words for a daily card. */
    private val NOT_OFFERED = setOf(
        "negro", "prostituta", "prostituzione", "prostituirsi", "stronza", "pompa", "sega", "pisciare", "vendersi",
        "vacca", "stupro", "stuprare", "violentare", "venere", "nano", "bastardo", "cretino", "erotico", "fanculo",
        "vaffanculo", "minchia", "porca", "vagina", "cocaina", "drogare", "sfigato", "imbecille", "zingaro",
        "spacciare", "spacciatore", "frocio", "cesso", "incazzarsi", "cazzeggiare", "zoccola", "orgia", "preservativo", "bordello",
        "penetrare", "penetrazione", "suicida", "suicidare", "trombare", "sperma", "violentatore", "pedofilo", "pedofilia",
    )

    /** Rarer words are not checked one by one: a first meaning like these keeps the word in the dictionary and off the cards. */
    private val COARSE = Regex(
        "\\b(?:vulgar|fuck|shit|crap|whore|slut|bitch|bastard|ass\\b|arse\\b|prick\\b|penis|vagina|sex|porn|erotic|orgasm|masturbat|rape|faggot|brothel|semen|suicide)",
        RegexOption.IGNORE_CASE,
    )

    private const val PREFIX = "c:"
    private val BRACKET_LEAD = Regex("^(?:\\([^)]*\\)\\s*)+")
    private val FORM_OF = Regex("^(?:inflection|plural|feminine|masculine|alternative|obsolete|archaic|misspelling|superlative|diminutive|augmentative|past participle|present participle|gerund)\\b.*\\bof\\b", RegexOption.IGNORE_CASE)

    fun cardId(lemmaId: Long): String = PREFIX + lemmaId

    /** The dictionary entry a core card, or its produce twin, was made from. */
    fun lemmaId(cardId: String): Long? =
        cardId.removePrefix(Cards.produceId("")).takeIf(::isCoreCard)?.removePrefix(PREFIX)?.toLongOrNull()

    fun isCoreCard(cardId: String): Boolean = cardId.startsWith(PREFIX)

    /**
     * The meaning side of a card: the hand-written one, else the first two senses with their leading notes removed
     * ("(transitive) to support" becomes "to support"); null when no clear sense is left.
     */
    fun back(row: LemmaRow): String? {
        row.core?.let { return it.meaning }
        val senses = row.glosses
            .map { BRACKET_LEAD.replace(it, "").trim() }
            .filter { it.length >= 2 && !FORM_OF.containsMatchIn(it) }
            .distinct()
            .take(2)
        return senses.joinToString("; ").ifBlank { null }
    }

    /** The Italian side: the headword, with the gender of nouns as the other cards write it ("azienda (f.)"). */
    fun front(row: LemmaRow): String {
        row.core?.front?.takeIf { it.isNotBlank() }?.let { return it }
        val gender = when (row.gender) {
            "m" -> " (m.)"
            "f" -> " (f.)"
            "mf" -> " (m./f.)"
            else -> ""
        }
        return if (row.pos == "noun") row.lemma + gender else row.lemma
    }

    /** The sentence on a card: the hand-written one, else the dictionary's. */
    fun example(row: LemmaRow): String? = (row.core?.example ?: row.exampleIt)?.takeIf { it.isNotBlank() }

    /**
     * True when [row] is a word to offer: a content word with a clear meaning that the course does
     * not already teach. Up to rank [completeTo] only words with a hand-written entry are offered.
     */
    fun usable(row: LemmaRow, known: Set<String>, completeTo: Int = 0): Boolean {
        if (row.pos !in POS || row.lemma.length < 3) return false
        if (row.lemma.lowercase() in known || row.lemma.lowercase() in NOT_OFFERED) return false
        if (row.core == null && row.glosses.take(2).any { COARSE.containsMatchIn(it) }) return false
        if (row.core == null && row.freqRank != null && row.freqRank <= completeTo) return false
        if (row.core == null && onlyAsAName(row.lemma, row.exampleIt)) return false
        // "lamentarsi" on the card of "lamentare" may be taught already.
        if (knownWords(listOf(front(row))).any { it in known }) return false
        if (row.lemma.any { it.isDigit() || it == ' ' }) return false
        return back(row) != null
    }

    /**
     * True when [example] knows [word] only as a name: "Sono di Alice." says nothing about the anchovy, and a word
     * whose frequency comes from a name is not a common one. A capital that opens the sentence proves nothing.
     */
    fun onlyAsAName(word: String, example: String?): Boolean {
        if (example == null || word.first().isUpperCase()) return false
        val found = WORD.findAll(example).filter { it.value.equals(word, ignoreCase = true) }.toList()
        return found.isNotEmpty() && found.all { it.value.first().isUpperCase() } && found.any { m ->
            val before = example.substring(0, m.range.first).trimEnd(' ', '"', '“', '«', '\'', '’', '(', '-', '—')
            before.isNotEmpty() && before.last() !in ".!?…:"
        }
    }

    private val WORD = Regex("\\p{L}+")

    /** Up to [limit] usable rows from [rows] (already in frequency order). */
    fun select(rows: List<LemmaRow>, known: Set<String>, limit: Int, completeTo: Int = 0): List<LemmaRow> =
        rows.filter { usable(it, known, completeTo) }.take(limit)

    private val ARTICLE = Regex("^(?:il|lo|la|i|gli|le|un|uno|una)\\s+|^(?:l|un)['’]\\s*", RegexOption.IGNORE_CASE)
    private val BRACKETED = Regex("\\s*\\([^)]*\\)")

    /** The headwords of course vocabulary, as bare lowercase words (no article, no notes), for [usable]. */
    fun knownWords(courseFronts: Collection<String>): Set<String> = courseFronts.flatMap { front ->
        BRACKETED.replace(front, " ").split('/').map { ARTICLE.replace(it.trim(), "").trim().lowercase() }
    }.filter { it.isNotEmpty() }.toSet()
}
