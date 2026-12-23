package com.gleaped.italianlearning.domain.tutor

import com.gleaped.italianlearning.domain.feedback.ErrorKind
import com.gleaped.italianlearning.domain.grading.AnswerChange
import com.gleaped.italianlearning.domain.grading.AnswerDiff
import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.grading.AnswerWord

/** Why one stretch of an answer was wrong. */
data class Correction(
    val kind: ErrorKind,
    /** What the learner wrote and what belongs there, for the notebook; either may be empty. */
    val given: String,
    val expected: String,
    /** Points at the problem without giving the answer away, for the second try. */
    val nudge: String,
    /** The full reason, shown with the answer. */
    val why: String,
    /** The Grammatica page on this rule, when there is one. */
    val topicId: String? = null,
)

/**
 * Explains a wrong Italian answer the way a teacher would: which word, what it is, what was needed
 * and why. It works from the offline dictionary, which knows what every form of every word is
 * ("parlo": indicativo presente, io), so it can explain an answer nobody foresaw.
 *
 * [readings] looks a word up; an empty list means the dictionary does not have it. Without a
 * dictionary the rules that need no word knowledge (articles, joined prepositions) still work.
 * Pure Kotlin.
 */
class MistakeExplainer(private val readings: (String) -> List<Reading> = { emptyList() }) {

    /** The first [MAX] mistakes in [diff], in sentence order; empty when the answers are too far apart to compare. */
    fun explain(diff: AnswerDiff): List<Correction> {
        if (!comparable(diff)) return emptyList()
        val cache = HashMap<String, List<Reading>>()
        val look: (String) -> List<Reading> = { w -> cache.getOrPut(w) { readings(w).ifEmpty { withPronoun(w) } } }
        val sentence = Sentence(diff.expectedWords, look)
        val seen = HashSet<String>()
        reflexivePast(diff, sentence)?.let { return listOf(it) }
        return diff.changes.asSequence()
            // A moved word shows up twice, where it was and where it belongs: explained once.
            .filterNot { it.moved && it.expected.isEmpty() }
            .flatMap { change(it, sentence) }
            .filter { seen.add(it.why) }
            .toList()
            // "sto mi preparando": the pronoun is not one too many, it belongs on the end.
            .let { all -> if (all.any { it.kind == ErrorKind.MISSING && it.topicId == PRONOUN_PLACE }) all.filterNot { it.kind == ErrorKind.EXTRA && it.given.lowercase() in Rules.PRONOUNS } else all }
            .take(MAX)
    }

    /** "ho mi alzato" for "mi sono alzato": one rule, not a word too many and another one missing. */
    private fun reflexivePast(diff: AnswerDiff, s: Sentence): Correction? {
        val have = diff.changes.flatMap { it.given }.singleOrNull() ?: return null
        val be = diff.changes.flatMap { it.expected }.singleOrNull() ?: return null
        // Side by side they are one swap ("mi ho alzato"), which has its own explanation.
        if (diff.changes.size != 2 || s.look(have.key).none { it.isVerb && it.lemma.lemma == "avere" }) return null
        val at = diff.changes.first { it.expected.isNotEmpty() }.expectedIndex
        val who = REFLEXIVE[s.key(at - 1)] ?: return null
        if (s.look(be.key).none { r -> r.isVerb && r.lemma.lemma == "essere" && r.verbForms.any { f -> f.persons.any { it in who } } }) return null
        if (s.readings(at + 1).none { r -> r.verbForms.any { it.mood == "participio" } }) return null
        return Correction(
            ErrorKind.WORD_CHOICE, have.text, be.text, "This verb is reflexive. Which helper verb does it take, and where does the pronoun go?",
            "Reflexive verbs always take essere, with the pronoun in front: ${q(s.chunk(at - 1, at + 1))}.", "passato-prossimo",
        )
    }

    /** "alzarmi", "preoccuparti": an infinitive the dictionary only has without its pronoun. */
    private fun withPronoun(word: String): List<Reading> {
        val pronoun = ATTACHED.firstOrNull { word.endsWith(it) && word.length > it.length + 3 } ?: return emptyList()
        val stem = word.removeSuffix(pronoun)
        if (!stem.endsWith("r")) return emptyList()
        return readings(stem + "e").ifEmpty { readings(stem + "si") }.filter { r -> r.verbForms.any { it.mood == "infinito" } }
            .map { Reading(it.lemma, listOf("infinito + $pronoun")) }
    }

    companion object {
        const val MAX = 2

        /** Beyond this many changes, or this share of the words, a word-by-word comparison only confuses. */
        private const val MAX_CHANGES = 4
        private const val MAX_SHARE = 0.6

        fun comparable(diff: AnswerDiff): Boolean {
            if (diff.givenWords.isEmpty() || diff.expectedWords.isEmpty() || diff.changes.isEmpty()) return false
            // Short answers (a gap, one form) are always worth comparing.
            return diff.changes.size <= MAX_CHANGES && (diff.expectedWords.size <= 3 || diff.changedShare <= MAX_SHARE)
        }
    }

    /** The expected answer, with lookups by position. */
    private class Sentence(val words: List<AnswerWord>, val look: (String) -> List<Reading>) {
        fun key(i: Int): String? = words.getOrNull(i)?.key
        fun readings(i: Int): List<Reading> = key(i)?.let(look).orEmpty()

        /** "alla stazione": a word with the one after it, to be learnt as one piece. */
        fun chunk(from: Int, to: Int): String {
            val end = minOf(to, words.lastIndex)
            return (maxOf(0, from)..end).joinToString("") { i -> words[i].text + if (i == end || words[i].key.endsWith("'")) "" else " " }
        }

        /** The noun an article, adjective or participle at [i] belongs with, looking ahead first. */
        fun nounNear(i: Int, fits: (Agreement) -> Boolean = { true }, back: Boolean = true): Pair<AnswerWord, Agreement>? {
            val order = (i + 1..i + 3) + if (back) (i - 1 downTo i - 4) else IntRange.EMPTY
            for (k in order) {
                val noun = readings(k).firstOrNull()?.takeIf { it.isNoun }
                    ?: readings(k).firstOrNull { r -> r.isNoun && Rules.articleOf(key(k - 1).orEmpty()) != null } ?: continue
                noun.agreements.firstOrNull { it.feminine != null && fits(it) }?.let { return words[k] to it }
            }
            return null
        }
    }

    private fun change(c: AnswerChange, s: Sentence): List<Correction> {
        val g = c.given.map { it.key }
        val e = c.expected.map { it.key }
        val at = c.expectedIndex
        whole(c, g, e, at, s)?.let { return listOf(it) }
        // Otherwise word by word, as they were lined up.
        var next = at
        return c.pairs.mapNotNull { (given, expected) ->
            word(given, expected, if (expected == null) next else next++, s, c.moved)
        }
    }

    private fun q(text: String) = "“$text”"

    // ---- Stretches of more than one word ----

    private fun whole(c: AnswerChange, g: List<String>, e: List<String>, at: Int, s: Sentence): Correction? {
        val givenText = c.given.joinToString(" ") { it.text }
        val expectedText = if (c.expected.isEmpty()) "" else s.chunk(at, at + c.expected.lastIndex)
        // "di il" for "del".
        if (e.size == 1 && g.size == 2) {
            val joined = Rules.JOINED[e[0]]
            if (joined != null && Rules.prepositionOf(g[0]) == joined.first && g[1] in Rules.ARTICLES) {
                return Correction(
                    ErrorKind.PREPOSITION, givenText, expectedText,
                    "A preposition and an article here join into one word.",
                    "${joined.first} + ${joined.second} join into one word: ${q(s.chunk(at, at + 1))}.",
                    "preposizioni-articolate",
                )
            }
        }
        val span = { kind: ErrorKind, nudge: String, why: String, topic: String? -> Correction(kind, givenText, expectedText, nudge, why, topic) }
        // "la ragazza che parlo" for "con cui parlo": one rule, not a wrong word and a missing one.
        if (g == listOf("che") && e.size == 2 && e[1] == "cui" && Rules.prepositionOf(e[0]) != null) {
            return span(ErrorKind.WORD_CHOICE, "This verb needs a preposition, and the relative after it is not “che”.",
                "After a preposition the relative is “cui”, and the preposition comes first: ${q(s.chunk(at, at + 2))}.", "pronomi-relativi")
        }
        // "gli lo" for "glielo".
        if (e.size == 1 && g.size == 2 && e[0].startsWith("glie") && g[0] in setOf("gli", "le")) {
            return span(ErrorKind.WORD_ORDER, "These two pronouns join into one word.", "Gli and le join the next pronoun as glie-: ${q(s.chunk(at, at + 1))}.", "pronomi-combinati")
        }
        // "più bene" for "meglio".
        if (e.size == 1 && g.size == 2 && g[0] == "più" && e[0] in setOf("meglio", "peggio", "migliore", "migliori", "peggiore", "peggiori")) {
            return span(ErrorKind.WORD_CHOICE, "${q(givenText)} has a word of its own, like “better” for “more good”.", "${q(givenText)} is one word in Italian: ${q(expectedText)}.", "comparativi-superlativi")
        }
        // "firmilo", "dammi" where the pronoun stands in front: "lo firmi", "mi dia".
        if (g.size == 1 && e.size == 2 && e[0] in Rules.PRONOUNS && g[0].endsWith(e[0])) {
            val formal = s.look(e[1]).any { r -> r.verbForms.any { "Lei" in it.persons || it.mood == "congiuntivo" } }
            return span(ErrorKind.WORD_ORDER, "Does the pronoun go on the end here, or in front?",
                (if (formal) "With the formal Lei the pronoun goes in front, as its own word" else "Here the pronoun goes in front, as its own word") + ": ${q(expectedText)}.", "posizione-pronomi")
        }
        // "tanto che" for "quanto".
        if (e == listOf("quanto") && g == listOf("tanto", "che")) {
            return span(ErrorKind.WORD_CHOICE, "How do you say “as … as”?", "“As … as” is (tanto) … quanto: ${q(s.chunk(at - 1, at + 1))}.", "comparativi-superlativi")
        }
        // "nelle nuvole" for "fra le nuvole".
        if (g.size == 1 && e.size == 2 && Rules.prepositionOf(g[0]) != null && Rules.prepositionOf(e[0]) != null && e[1] in Rules.ARTICLES) {
            return preposition(c.given[0], c.expected[0], Rules.prepositionOf(g[0])!!, Rules.prepositionOf(e[0])!!, at, s, s.chunk(at, at + 2))
                .copy(expected = expectedText)
        }
        // A simple tense for a compound one, or the other way round.
        val given = tenseOf(c.given.map { it.key }, s.look)
        val expected = tenseOf(e, s.look)
        if (given != null && expected != null && given.verb == expected.verb && g.size != e.size && given.tense != expected.tense) {
            return tense(given.tense, expected.tense, givenText, expectedText, at, s)
        }
        // Another verb altogether, "parlerebbe" for "ho temuto": the auxiliary is not what is missing.
        if (given != null && expected != null && g.size != e.size) {
            val need = s.look(e.last()).filter { it.isVerb }
            val wrote = s.look(g.last()).filter { it.isVerb }
            if (wrote.none { w -> need.any { it.lemma.id == w.lemma.id } }) {
                return choice(wrote, need, c.given.first().copy(text = givenText), c.expected.first().copy(text = expectedText)) { kind, nudge, why, topic -> span(kind, nudge, why, topic) }
            }
        }
        return null
    }

    private class Tensed(val verb: Long, val tense: String)

    /** The verb and tense of one form ("mangiavo") or of an auxiliary with its participle ("ho mangiato"). */
    private fun tenseOf(words: List<String>, look: (String) -> List<Reading>): Tensed? {
        if (words.size == 1) return look(words[0]).firstOrNull { it.isVerb }?.let { r -> r.verbForms.firstOrNull { it.finite }?.let { Tensed(r.lemma.id, it.name) } }
        if (words.size != 2) return null
        val gerund = look(words[1]).firstOrNull { r -> r.verbForms.any { it.mood == "gerundio" } }
        val stare = look(words[0]).firstOrNull { it.lemma.lemma == "stare" }?.verbForms?.firstOrNull { it.finite }
        if (gerund != null && stare != null) return Tensed(gerund.lemma.id, "${stare.tense} with stare")
        val participle = look(words[1]).firstOrNull { r -> r.verbForms.any { it.mood == "participio" } } ?: return null
        val name = auxiliaryForms(words[0], look).firstNotNullOfOrNull { Rules.COMPOUND[it.name] } ?: return null
        return Tensed(participle.lemma.id, name)
    }

    private fun auxiliaryForms(word: String, look: (String) -> List<Reading>): List<VerbForm> =
        look(word).filter { it.isVerb && it.lemma.lemma in AUXILIARIES }.flatMap { it.verbForms }

    // ---- One word ----

    private fun word(given: AnswerWord?, expected: AnswerWord?, at: Int, s: Sentence, moved: Boolean): Correction? = when {
        given != null && expected != null -> replaced(given, expected, at, s)
        expected != null && moved -> misplaced(expected, at, s)
        expected != null -> missing(expected, at, s)
        given != null -> extra(given, at, s)
        else -> null
    }

    private fun replaced(given: AnswerWord, expected: AnswerWord, at: Int, s: Sentence): Correction? {
        val g = given.key
        val e = expected.key
        if (g == e) return null
        val gr = s.look(g)
        val er = s.look(e)
        val make = { kind: ErrorKind, nudge: String, why: String, topic: String? -> Correction(kind, given.text, expected.text, nudge, why, topic) }

        if (e.last() in "àèéìòù" && g == AnswerNormalizer.stripAccents(e) + "'") {
            return make(ErrorKind.SPELLING, "Use the accent, not an apostrophe, in ${q(given.text)}.", "Written with an accent, not an apostrophe: ${q(expected.text)}.", null)
        }
        if (AnswerNormalizer.stripAccents(g) == AnswerNormalizer.stripAccents(e)) return accent(given, expected, gr, er, make)

        if (g == "$e'" && e in setOf("qual", "un")) {
            return make(ErrorKind.SPELLING, "Check the apostrophe in ${q(given.text)}.",
                if (e == "qual") "Qual never takes an apostrophe: ${q(s.chunk(at, at + 1))}." else "Un takes an apostrophe only before a feminine word: ${q(s.chunk(at, at + 1))}.", if (e == "un") "articoli" else null)
        }
        if (g == "che" && e == "se" && (maxOf(0, at - 3) until at).any { k -> s.readings(k).any { it.lemma.lemma in setOf("chiedere", "domandare") } }) {
            return make(ErrorKind.WORD_CHOICE, "This reports a yes or no question. Which little word starts it?", "A yes or no question is reported with se, like “whether”: ${q(s.chunk(at, at + 1))}.", "discorso-indiretto")
        }
        val before = pronounPlace(at, s)
        if (Rules.BEFORE_LO[g] == e) {
            return make(ErrorKind.SPELLING, "Two pronouns meet here, and the first one changes.", "Before lo, la, li, le and ne, ${q(g)} becomes ${q(e)}: ${q(s.chunk(at, at + 1))}.", "pronomi-combinati")
        }
        if (g == "si" && e == "ci" && s.key(at + 1) == "si") {
            return make(ErrorKind.WORD_CHOICE, "Two “si” never stand side by side.", "“Si si” becomes “ci si”: ${q(s.chunk(at, at + 2))}.", "si-impersonale")
        }
        if (g in Rules.PRONOUNS && e in Rules.PRONOUNS && (before || notAnArticle(e, at, s))) {
            return make(
                ErrorKind.WORD_CHOICE, "${q(given.text)} is not the pronoun this sentence needs. Who or what does it stand for, and is it “to” someone?",
                "${q(given.text)} is ${Rules.PRONOUNS[g]}. Here you need ${q(expected.text)}: ${if (e == "le" && expected.text[0].isUpperCase() && at > 0) "to you, for the formal Lei" else Rules.PRONOUNS[e]}.", "pronomi-diretti-indiretti",
            )
        }
        if (g in Rules.ARTICLES && e in Rules.ARTICLES) return article(given, expected, g, e, at, s)
        val gp = Rules.prepositionOf(g)
        val ep = Rules.prepositionOf(e)
        if (gp != null && ep != null) return preposition(given, expected, gp, ep, at, s)
        if (g == "che" && ep == "di") return than(given, expected, at, s) ?: make(ErrorKind.PREPOSITION, "“che” does not fit here: a preposition does.", "A preposition is needed here: ${q(s.chunk(at, at + 1))}.", "usi-preposizioni")
        if (ep != null && g in Rules.ARTICLES) {
            return make(ErrorKind.PREPOSITION, "${q(given.text)} is only an article: a preposition is needed too.",
                "The article alone is not enough here: ${q(s.chunk(at, at + 1))}, with ${q(ep)}.", "usi-preposizioni")
        }

        attached(given, expected, er)?.let { return it }
        sameEntry(gr, er)?.let { (a, b) ->
            if (a.isVerb) verb(a, b, given, expected, at, s)?.let { return it }
            if (a.isVerb) return@let
            agreement(a.agreements, b.agreements, given, expected, at, s, participle = false)?.let { return it }
        }
        // A participle and the adjective made from it share their forms: "andato" / "andata".
        auxiliary(gr, er, given, expected, at, s)?.let { return it }

        val distance = AnswerDiff.distance(AnswerNormalizer.stripAccents(g), AnswerNormalizer.stripAccents(e))
        // "machina" is in the dictionary, but nobody means it: a rare word this close is a slip.
        if (distance <= 2 && gr.isNotEmpty() && gr.all { it.lemma.isRare } && er.any { !it.lemma.isRare }) return spelling(given, expected, make)
        if (gr.isEmpty()) return unknown(given, expected, distance, er, make)
        if (er.isEmpty()) return if (distance <= 2) spelling(given, expected, make) else null
        if (gr.any { it.lemma.lemma == "venire" } && er.any { it.lemma.lemma == "essere" } && s.readings(at + 1).any { r -> r.verbForms.any { it.mood == "participio" } }) {
            return make(ErrorKind.WORD_CHOICE, "Venire makes a passive only in one-word tenses. What replaces it here?", "Venire makes a passive only in simple tenses (viene firmato). In a compound tense it is essere: ${q(s.chunk(at - 1, at + 1))}.", "forma-passiva")
        }
        return choice(gr, er, given, expected, make)
    }

    /** "alzarsi" for "alzarmi", "preparando" for "preparandomi": the pronoun on the end. */
    private fun attached(given: AnswerWord, expected: AnswerWord, er: List<Reading>): Correction? {
        val pronoun = er.firstNotNullOfOrNull { r -> r.verbForms.firstNotNullOfOrNull { it.attached } } ?: return null
        if (!expected.key.endsWith(pronoun)) return null
        val stem = expected.key.removeSuffix(pronoun)
        val rest = given.key.takeIf { it.startsWith(stem) }?.removePrefix(stem)
        return when {
            rest != null && rest in Rules.PRONOUNS -> Correction(ErrorKind.ENDING, given.text, expected.text,
                "Right verb. Does the pronoun on the end match the person?", "The pronoun on the end must match: ${q(rest)} is ${Rules.PRONOUNS[rest]}, but here it is ${q(pronoun)}: ${q(expected.text)}.", "posizione-pronomi")
            rest != null && rest.length <= 1 -> Correction(ErrorKind.MISSING, given.text, expected.text,
                "The form is right, but a pronoun is missing.", "The pronoun ${q(pronoun)} joins the end: ${q(expected.text)}.", "posizione-pronomi")
            else -> null
        }
    }

    private fun sameEntry(a: List<Reading>, b: List<Reading>): Pair<Reading, Reading>? {
        for (x in a) b.firstOrNull { it.lemma.id == x.lemma.id }?.let { return x to it }
        return null
    }

    /** Whether the word at [i] stands where an object pronoun does: before a verb rather than a noun. */
    private fun pronounPlace(i: Int, s: Sentence): Boolean {
        var k = i + 1
        while (s.key(k) in Rules.PRONOUNS) k++
        // "non te la prendere".
        if (s.key(i - 1) in REFLEXIVE_BEFORE && s.readings(k).any { r -> r.verbForms.any { it.mood == "infinito" } }) return true
        val next = s.readings(k).ifEmpty { return s.key(k) == null && i > 0 }
        if (next.first().isVerb && next.first().verbForms.any { it.finite }) return true
        return next.any { r -> r.isVerb && r.verbForms.any { it.finite } } && next.none { it.isNoun || it.isAdjective }
    }

    /** "gli telefono": a verb that looks like a noun, but no noun this could be the article of. */
    private fun notAnArticle(e: String, at: Int, s: Sentence): Boolean {
        val article = Rules.ARTICLES[e] ?: return false
        val next = s.readings(at + 1)
        return next.any { r -> r.verbForms.any { it.finite } } && next.none { r -> r.agreements.any { it.fits(article) } }
    }

    private fun accent(given: AnswerWord, expected: AnswerWord, gr: List<Reading>, er: List<Reading>, make: (ErrorKind, String, String, String?) -> Correction): Correction {
        val nudge = if (given.key.trimEnd('\'') == expected.key.trimEnd('\'')) "Check the apostrophe in ${q(given.text)}." else "Check the accent in ${q(given.text)}."
        val meanings = ACCENT_PAIRS[expected.key] ?: run {
            // "parlo" and "parlò" are different persons and tenses, not a slip of the pen.
            val a = gr.firstNotNullOfOrNull { r -> r.verbForms.firstOrNull { it.finite } }
            val b = er.firstNotNullOfOrNull { r -> r.verbForms.firstOrNull { it.finite } }
            if (a != null && b != null && a != b) "${q(given.text)} is ${describe(a)}; ${q(expected.text)} is ${describe(b)}." else null
        }
        val why = meanings ?: if (nudge.contains("apostrophe")) "It is written ${q(expected.text)}." else "The accent is part of the spelling: ${q(expected.text)}."
        return make(ErrorKind.SPELLING, nudge, why, null)
    }

    // ---- Articles and prepositions ----

    /** Why [article] stands before [next], by how that word begins. */
    private fun soundRule(article: String, next: String): String? {
        val start = Rules.startOf(next)
        return when (article) {
            "lo", "uno" -> if (start == Rules.Start.SPECIAL) "Before s + consonant, z, gn, ps or y, the masculine article is $article" else null
            "gli" -> when (start) {
                Rules.Start.SPECIAL -> "Before s + consonant, z, gn, ps or y, the masculine plural is gli"
                Rules.Start.VOWEL -> "Before a vowel the masculine plural is gli"
                else -> null
            }
            "l'" -> if (start == Rules.Start.VOWEL) "Before a vowel the singular article becomes l'" else null
            "un'" -> if (start == Rules.Start.VOWEL) "Before a feminine word with a vowel, una becomes un'" else null
            "un" -> if (start == Rules.Start.VOWEL) "A masculine word takes un, never with an apostrophe" else "Before most consonants the masculine article is un"
            "il", "i" -> if (start == Rules.Start.PLAIN) "Before most consonants the masculine article is $article" else null
            else -> null
        }
    }

    private fun article(given: AnswerWord, expected: AnswerWord, g: String, e: String, at: Int, s: Sentence, chunkText: String = s.chunk(at, at + 1)): Correction {
        val next = s.words.getOrNull(at + 1)
        if (next != null && next.key in Rules.HOURS && e == "le") {
            return Correction(ErrorKind.ARTICLE, given.text, expected.text, "Think about how clock times are said: which article do the hours take?",
                "The hours are feminine plural (le ore): ${q(chunkText)}.", "articoli")
        }
        val make = { nudge: String, why: String, topic: String -> Correction(ErrorKind.ARTICLE, given.text, expected.text, nudge, why, topic) }
        val ga = Rules.ARTICLES.getValue(g)
        val ea = Rules.ARTICLES.getValue(e)
        if (!Rules.sameSeries(g, e)) {
            val need = if (Rules.isIndefinite(e)) "“a”, not “the”" else "“the”, not “a”"
            return make("Is it “the” or “a” here?", "Here Italian says $need: ${q(chunkText)}.", "articoli")
        }
        val noun = s.nounNear(at, { it.fits(ea) }, back = false)
        if (g.endsWith("'") && next != null && Rules.startOf(next.key) != Rules.Start.VOWEL) {
            return make("${q(given.text)} is only for words that begin with a vowel.", "${q(next.text)} begins with a consonant, so no apostrophe: ${q(chunkText)}.", "articoli")
        }
        if (noun != null && !ga.fits(noun.second)) {
            val (word, is_) = noun
            val what = if (ga.feminine != null && is_.feminine != null && ga.feminine != is_.feminine) {
                if (is_.feminine) "feminine" else "masculine"
            } else {
                if (is_.plural == true) "plural" else "singular"
            }
            return make("Check the gender and number of ${q(word.text)}: the article must agree.", "${q(word.text)} is $what: ${q(chunkText)}.", "articoli")
        }
        val sound = next?.let { soundRule(e, it.key) }
        if (sound != null && ga.fits(ea)) {
            return make("Right gender, but look at how the next word begins.", "$sound: ${q(chunkText)}.", "articoli")
        }
        return make("Check the article: gender, number and how the next word begins.", "The article here is ${q(expected.text)}: ${q(chunkText)}.", "articoli")
    }

    private fun preposition(given: AnswerWord, expected: AnswerWord, gp: String, ep: String, at: Int, s: Sentence, chunk: String = s.chunk(at, at + 1)): Correction {
        val make = { nudge: String, why: String, topic: String -> Correction(ErrorKind.PREPOSITION, given.text, expected.text, nudge, why, topic) }
        val ga = Rules.articleOf(given.key)
        val ea = Rules.articleOf(expected.key)
        if (gp == ep) {
            return when {
                ga == null && ea != null -> make("The noun needs its article too: join it to the preposition.", "The noun takes its article, and $ep + $ea makes ${expected.key}: ${q(chunk)}.", "preposizioni-articolate")
                ga != null && ea == null -> make("Right preposition, but no article here.", "No article here, so just ${q(expected.text)}: ${q(chunk)}.", "usi-preposizioni")
                ga != null && ea != null -> {
                    // The preposition is right; the article inside it is not.
                    val inner = article(given, expected, ga, ea, at, s, chunk)
                    inner.copy(kind = ErrorKind.PREPOSITION, nudge = "Right preposition. " + inner.nudge, topicId = "preposizioni-articolate")
                }
                else -> make("Check the form of the preposition.", "It is written ${q(expected.text)}: ${q(chunk)}.", "usi-preposizioni")
            }
        }
        // The verb before decides: cominciare a, finire di.
        for (k in at - 1 downTo maxOf(0, at - 3)) {
            val verb = s.readings(k).firstOrNull { it.isVerb && ep in Rules.GOVERNMENT[it.lemma.lemma].orEmpty() } ?: continue
            return make("Which preposition does ${verb.lemma.lemma} take?", "${verb.lemma.lemma.replaceFirstChar { it.uppercase() }} takes ${q(ep)}: ${q(s.chunk(k, at + 1))}.", "usi-preposizioni")
        }
        if (ep == "da" && (at + 1..at + 2).any { s.key(it) in TIME_WORDS }) {
            return make("How long has this been going on? One preposition covers “for” and “since”.", "For something still going on, “for” and “since” are ${q("da")}: ${q(s.chunk(at, at + 2))}.", "usi-preposizioni")
        }
        if (ep == "di") than(given, expected, at, s)?.let { return it }
        return make("Another preposition goes here, not ${q(gp)}.", "Italian uses ${q(ep)} here, not ${q(gp)}. Learn it as one piece: ${q(chunk)}.", "usi-preposizioni")
    }

    private fun than(given: AnswerWord, expected: AnswerWord, at: Int, s: Sentence): Correction? =
        if ((at - 3 until at).any { s.key(it) in COMPARATIVES }) {
            Correction(ErrorKind.PREPOSITION, given.text, expected.text, "Think about how Italian says “than”.",
                "“Than” before a noun or pronoun is “di”: ${q(s.chunk(at, at + 1))}.", "comparativi-superlativi")
        } else {
            null
        }

    // ---- Verbs ----

    private fun describe(f: VerbForm): String =
        f.name.removePrefix("indicativo ") + if (f.persons.isEmpty() || f.persons.size > 2) "" else ", " + f.persons.joinToString(" or ")

    /** The same verb in another form: person, tense, mood, agreement. */
    private fun verb(a: Reading, b: Reading, given: AnswerWord, expected: AnswerWord, at: Int, s: Sentence): Correction? {
        val participles = a.verbForms.mapNotNull { it.agreement } to b.verbForms.mapNotNull { it.agreement }
        val afterAuxiliary = (maxOf(0, at - 3) until at).any { auxiliaryForms(s.key(it).orEmpty(), s.look).isNotEmpty() }
        if (participles.first.isNotEmpty() && participles.second.isNotEmpty() && (afterAuxiliary || b.verbForms.none { it.finite && it.mood != "imperativo" })) {
            agreement(participles.first, participles.second, given, expected, at, s, participle = true)?.let { return it }
        }
        // Both forms may be several things ("parli"): the pair with the smallest difference is the likeliest slip.
        val wanted = b.verbForms.filter { it.mood != "imperativo" || b.verbForms.all { f -> f.mood == "imperativo" } }
            .ifEmpty { b.verbForms }
            .let { forms -> if (afterAuxiliary) forms.filter { it.mood == "participio" }.ifEmpty { forms } else forms }
            .let { forms -> if (trigger(at, s) != null) forms.filter { it.mood == "congiuntivo" }.ifEmpty { forms } else forms }
        val pair = a.verbForms.flatMap { x -> wanted.map { y -> x to y } }.minByOrNull { (x, y) -> apart(x, y) } ?: return null
        val (x, y) = pair
        if (x.name == y.name && (x.persons intersect y.persons).isNotEmpty()) return null
        if (x.name == y.name) {
            if (y.persons.isEmpty()) return null
            val third = setOf(setOf("lui/lei"), setOf("loro"))
            if (x.persons in third && y.persons in third) {
                val plural = "loro" in y.persons
                return Correction(
                    ErrorKind.ENDING, given.text, expected.text,
                    "Right verb and tense. Is the subject one or more than one? It may come after the verb.",
                    "${q(given.text)} is ${if (plural) "singular" else "plural"}, but the subject here is ${if (plural) "plural" else "singular"}: ${q(expected.text)}.",
                    Rules.TOPIC[y.name],
                )
            }
            // "sono" before "stati" is not io.
            val fits = if (y.persons == setOf("io", "loro") && s.readings(at + 1).any { r -> r.verbForms.any { it.agreement?.plural == true } }) setOf("loro") else y.persons
            val who = fits.joinToString(" or ")
            val shown = if (y.mood == "imperativo" && "Lei" in y.persons) "the formal Lei" else who
            return Correction(
                ErrorKind.ENDING, given.text, expected.text,
                "Right verb and tense, wrong person: ${q(given.text)} is for ${x.persons.joinToString(" or ")}. Who is doing it?",
                "${q(given.text)} is for ${x.persons.joinToString(" or ")}. With $shown it is ${q(expected.text)}.",
                Rules.TOPIC[y.name],
            )
        }
        var past = at + 1
        while (s.key(past) in Rules.BETWEEN) past++
        val compound = a.lemma.lemma in AUXILIARIES && s.readings(past).any { r -> r.verbForms.any { it.mood == "participio" } }
        val from = if (compound) Rules.COMPOUND[x.name] ?: x.name else x.name
        val to = if (compound) Rules.COMPOUND[y.name] ?: y.name else y.name
        // The helper and its participle are shown together when only the helper is wrong.
        val participle = if (compound) " " + s.chunk(at + 1, past) else ""
        // For the mood only the helper matters: "abbia", not "ha".
        if (y.mood == "congiuntivo" && x.mood != "congiuntivo") return tense(x.name, y.name, given.text, expected.text, at, s)
        return tense(from, to, given.text + participle, expected.text + participle, at, s)
    }

    private fun apart(x: VerbForm, y: VerbForm): Int =
        (if (x.mood != y.mood) 4 else 0) + (if (x.tense != y.tense) 2 else 0) +
            (if (x.persons.isNotEmpty() && y.persons.isNotEmpty() && (x.persons intersect y.persons).isEmpty()) 1 else 0)

    private fun tense(from: String, to: String, given: String, expected: String, at: Int, s: Sentence): Correction {
        val make = { nudge: String, why: String -> Correction(ErrorKind.ENDING, given, expected, nudge, why, Rules.TOPIC[to]) }
        val short = { name: String -> name.removePrefix("indicativo ") }
        val trigger = trigger(at, s)
        if (to.startsWith("congiuntivo") && !from.startsWith("congiuntivo")) {
            return if (trigger == "se") {
                make("${q(given)} is ${short(from)}. What does an imagined “se” take?", "An imagined condition with “se” takes the congiuntivo, not the condizionale or the indicativo: ${q(expected)}.")
                    .copy(topicId = "periodo-ipotetico")
            } else if (trigger != null) {
                make("${q(given)} is ${short(from)}. Which mood does ${q(trigger)} ask for?", "After ${q(trigger)} the verb goes in the congiuntivo: ${q(expected)}, not ${q(given)}.")
                    .copy(topicId = "congiuntivo-uso")
            } else {
                make("${q(given)} is ${short(from)}. This sentence needs another mood.", "${q(given)} is ${short(from)}. Here you need the $to: ${q(expected)}.")
            }
        }
        if (from.startsWith("condizionale") && (at - 3 until at).any { s.key(it) == "se" }) {
            return make("${q(given)} is ${short(from)}. Can that follow “se”?", "The condizionale never follows “se”: ${q(expected)}.").copy(topicId = "periodo-ipotetico")
        }
        if (from.endsWith("with stare")) {
            return make("${q(given)} is for what is going on at that very moment. Is this one of those?", "Stare + gerundio is only for what is going on at that moment. Here it is the plain ${short(to)}: ${q(expected)}.")
        }
        val negative = s.key(at - 1) == "non" && at <= 3
        if (negative && to == "infinito") {
            return make("How do you tell a friend not to do something?", "“Don't” to a friend (tu) is non + infinitive: ${q(s.chunk(at - 1, at))}.").copy(topicId = "imperativo")
        }
        if (negative && from == "infinito" && s.readings(at).any { r -> r.verbForms.any { it.mood == "imperativo" } }) {
            return make("Non + infinitive is for one friend. Who is being told here?", "Non + infinitive is only for tu. Here the command is ${q(s.chunk(at - 1, at))}.").copy(topicId = "imperativo")
        }
        if (to == "infinito") {
            val before = s.words.getOrNull(at - 1)?.text
            return make("${q(given)} is conjugated. Only one verb here should be.",
                "${before?.let { "After ${q(it)}" } ?: "Here"} the verb stays in the infinitive: ${q(expected)}.")
        }
        val use = Rules.USE[to]?.let { ", for $it" }.orEmpty()
        val nudge = if (from == "infinito") "${q(given)} is the infinitive. It needs a person and a tense." else "Right verb, but ${q(given)} is ${short(from)}. Another tense or mood is needed."
        return make(nudge, "${q(given)} is ${if (from == "infinito") "the infinitive" else short(from)}. Here you need the ${short(to)}$use: ${q(expected)}.")
    }

    /** What makes the verb at [at] a congiuntivo: "penso che", "prima che", "se" in an unreal condition. */
    private fun trigger(at: Int, s: Sentence): String? {
        val before = s.words.take(at)
        val text = " " + before.joinToString(" ") { it.key }.substringAfterLast(" e ") + " "
        Rules.CONJUNCTIONS.firstOrNull { " $it " in text }?.let { return it }
        val che = before.indexOfLast { it.key == "che" }
        if (che > 0 && at - che <= 5) {
            val verb = before[che - 1]
            val readings = s.look(verb.key)
            // Only verbs of thinking, wishing and feeling: "so che" and "dico che" keep the indicativo.
            if (readings.any { it.lemma.lemma in OPINION }) return s.chunk(che - 1, che)
            if (verb.key in FEELING) return s.chunk(che - 1, che)
            if (che > 1 && before[che - 2].key in setOf("è", "era", "sia", "ho", "abbiamo")) return s.chunk(che - 2, che).takeIf { readings.any { r -> r.isAdjective || r.isNoun } && verb.key !in CERTAIN }
        }
        val se = before.indexOfLast { it.key == "se" }
        if (se >= 0 && at - se <= 4 && s.words.indices.any { k -> s.readings(k).any { r -> r.verbForms.any { it.mood == "condizionale" } } }) return "se"
        return null
    }

    /** Essere for avere, or the other way round, before a participle. */
    private fun auxiliary(gr: List<Reading>, er: List<Reading>, given: AnswerWord, expected: AnswerWord, at: Int, s: Sentence): Correction? {
        val wrote = gr.firstOrNull { it.isVerb && it.lemma.lemma in AUXILIARIES } ?: return null
        val need = er.firstOrNull { it.isVerb && it.lemma.lemma in AUXILIARIES } ?: return null
        if (wrote.lemma.id == need.lemma.id) return null
        if (need.lemma.lemma == "avere" && (at + 1..at + 3).any { s.key(it) in Rules.HAVE }) {
            return Correction(ErrorKind.WORD_CHOICE, given.text, expected.text, "English says “to be” here. Italian uses another verb.",
                "Italian has it rather than is it: ${q(s.chunk(at, at + 1))}.", "avere")
        }
        val verb = (at + 1..at + 3).firstNotNullOfOrNull { k -> s.readings(k).firstOrNull { r -> r.verbForms.any { it.mood == "participio" } } } ?: return null
        val name = need.lemma.lemma
        // "mi sono lavato", but not "mi è piaciuto", where mi is "to me".
        val who = REFLEXIVE[s.key(at - 1)]
        val reflexive = who != null && name == "essere" && need.verbForms.any { f -> f.persons.any { it in who } }
        // "sono potuto venire": after potere, dovere and volere the verb that follows decides.
        val led = if (verb.lemma.lemma in setOf("potere", "dovere", "volere")) {
            (at + 2..at + 3).firstNotNullOfOrNull { k -> s.readings(k).firstOrNull { r -> r.verbForms.any { it.mood == "infinito" } }?.let { k to it } }
        } else {
            null
        }
        val why = if (led != null) {
            "After ${verb.lemma.lemma} the next verb decides, and ${led.second.lemma.lemma} takes $name: ${q(s.chunk(at, led.first))}."
        } else if (reflexive) {
            "Reflexive verbs always take essere: ${q(s.chunk(at - 1, at + 1))}."
        } else {
            "${verb.lemma.lemma.replaceFirstChar { it.uppercase() }} takes $name here: ${q(s.chunk(at, at + 1))}."
        }
        return Correction(ErrorKind.WORD_CHOICE, given.text, expected.text, "Which helper verb goes with ${verb.lemma.lemma}: essere or avere?", why, "passato-prossimo")
    }

    // ---- Agreement ----

    private fun agreement(a: List<Agreement>, b: List<Agreement>, given: AnswerWord, expected: AnswerWord, at: Int, s: Sentence, participle: Boolean): Correction? {
        // "interessante" is masculine and feminine alike: then only its number says anything.
        fun plain(all: List<Agreement>, one: Agreement) = if (all.any { it.plural == one.plural && it.feminine != one.feminine }) one.copy(feminine = null) else one
        if (a.isEmpty() || b.isEmpty()) return null
        val x = plain(a, a.firstOrNull() ?: return null)
        val y = plain(b, b.firstOrNull { need -> a.none { it == need } } ?: return null)
        if (x.english.isEmpty() || y.english.isEmpty() || x == y) return null
        val objectPronoun = participle && (1..2).any { s.key(at - it) in setOf("lo", "la", "l'", "li", "le", "ne", "gliela", "gliele", "glieli", "gliel'") } &&
            (auxiliaryIs("avere", at, s) || s.key(at - 2) == "l'")
        val withEssere = participle && auxiliaryIs("essere", at, s)
        val isNoun = !participle && s.look(expected.key).firstOrNull()?.isNoun == true
        val noun = if (objectPronoun || isNoun) null else s.nounNear(at, { it.fits(y) })
        val reason = when {
            objectPronoun -> "With lo, la, li, le or ne before the verb, the participle agrees with what they stand for"
            withEssere -> "With essere the participle agrees with the subject"
            else -> null
        }
        val target = noun?.let { " to go with ${q(it.first.text)}" }.orEmpty()
        val why = if (reason != null) {
            "$reason: here ${y.english}, so ${q(expected.text)}."
        } else {
            "${q(given.text)} is ${x.english}. Here it must be ${y.english}$target: ${q(expected.text)}."
        }
        if (isNoun) {
            val number = x.plural != null && y.plural != null && x.plural != y.plural
            return Correction(
                ErrorKind.ENDING, given.text, expected.text,
                if (number) "Right word. Is it one or more than one here?" else "Right word, wrong ending: ${q(given.text)} is ${x.english}.",
                if (number) "${q(given.text)} is ${if (x.plural == true) "plural" else "singular"}. Here it is ${if (y.plural == true) "plural" else "singular"}: ${q(expected.text)}." else why,
                "genere-numero",
            )
        }
        return Correction(
            ErrorKind.ENDING, given.text, expected.text,
            "Right word, wrong ending: ${q(given.text)} is ${x.english}. What does it have to agree with?",
            why, if (participle) "passato-prossimo" else "aggettivi",
        )
    }

    private fun auxiliaryIs(name: String, at: Int, s: Sentence): Boolean =
        (maxOf(0, at - 3) until at).any { k -> s.readings(k).any { it.isVerb && it.lemma.lemma == name } }

    // ---- Words ----

    private fun unknown(given: AnswerWord, expected: AnswerWord, distance: Int, er: List<Reading>, make: (ErrorKind, String, String, String?) -> Correction): Correction? {
        val verb = er.firstOrNull { it.isVerb && !it.lemma.isRare }
        if (verb != null && invented(given.key, expected.key, verb.lemma.lemma)) {
            val form = verb.verbForms.firstOrNull { it.mood != "imperativo" } ?: verb.verbForms.firstOrNull()
            if (form != null) {
                val what = form.name.removePrefix("indicativo ") + form.persons.singleOrNull()?.let { " for $it" }.orEmpty()
                return make(ErrorKind.ENDING, "${q(given.text)} is not a form of ${verb.lemma.lemma}: look at its $what.",
                    "${q(given.text)} is not a form of ${verb.lemma.lemma}. The $what is ${q(expected.text)}.", Rules.TOPIC[form.name])
            }
        }
        if (distance <= maxOf(1, expected.key.length / 3)) return spelling(given, expected, make)
        // Without a dictionary nothing can be said about the word.
        if (er.isEmpty()) return null
        val gloss = gloss(er)?.let { ": $it" }.orEmpty()
        return make(ErrorKind.WORD_CHOICE, "${q(given.text)} is not in the dictionary. Is there another word for it?", "${q(given.text)} is not an Italian word I know. The word here is ${q(expected.text)}$gloss.", null)
    }

    /** A regular-looking form of an irregular verb: "andarò", "finio", "vorrebbi". */
    private fun invented(given: String, expected: String, infinitive: String): Boolean {
        val stem = infinitive.removeSuffix("si").let { if (it.endsWith("r")) it + "e" else it }.dropLast(3)
        val close = given.commonPrefixWith(stem).length >= minOf(3, stem.length) || given.commonPrefixWith(expected).length >= 3
        // One letter off in the same place is a typing slip, not a guess at the form.
        val slip = given.length == expected.length && given.indices.count { given[it] != expected[it] } == 1 && given.takeLast(2) == expected.takeLast(2)
        val doubling = Math.abs(given.length - expected.length) == 1 && (given.replace(DOUBLE, "$1") == expected.replace(DOUBLE, "$1"))
        return close && !slip && !doubling
    }
    private val DOUBLE = Regex("(\\p{L})\\1")

    private fun spelling(given: AnswerWord, expected: AnswerWord, make: (ErrorKind, String, String, String?) -> Correction): Correction {
        val g = given.key
        val e = expected.key
        val doubled = e.indices.firstOrNull { i -> i > 0 && e[i] == e[i - 1] && e.removeRange(i, i + 1) == g }
        val single = g.indices.firstOrNull { i -> i > 0 && g[i] == g[i - 1] && g.removeRange(i, i + 1) == e }
        return when {
            doubled != null -> make(ErrorKind.SPELLING, "Nearly: one consonant in ${q(given.text)} should be double.", "Double ${e[doubled]}: ${q(expected.text)}. You can hear it held a little longer.", null)
            single != null -> make(ErrorKind.SPELLING, "Nearly: one letter in ${q(given.text)} should be single.", "Only one ${g[single]}: ${q(expected.text)}.", null)
            else -> make(ErrorKind.SPELLING, "Nearly: check the spelling of ${q(given.text)}.", "The spelling is ${q(expected.text)}.", null)
        }
    }

    private fun gloss(readings: List<Reading>): String? {
        val lemma = readings.firstOrNull { !it.lemma.glossesAreItalian && it.lemma.firstGloss.isNotBlank() }?.lemma ?: return null
        val text = BRACKETS.replace(lemma.firstGloss, " ").replace(Regex("\\s+"), " ").replace(" ,", ",").trim().trimEnd(':', ',', '.')
        return text.takeIf { it.isNotBlank() && it.length <= MAX_GLOSS }
    }

    /** Two real words with different meanings. */
    private fun choice(gr: List<Reading>, er: List<Reading>, given: AnswerWord, expected: AnswerWord, make: (ErrorKind, String, String, String?) -> Correction): Correction {
        val a = gr.first()
        val b = er.firstOrNull { it.lemma.pos == a.lemma.pos } ?: er.first()
        gr.firstNotNullOfOrNull { x -> er.firstNotNullOfOrNull { y -> Rules.pair(x.lemma.lemma, y.lemma.lemma) } }?.let { note ->
            return make(ErrorKind.WORD_CHOICE, "${q(given.text)} is close in English, but Italian uses another word here.", "$note Here: ${q(expected.text)}.", null)
        }
        val ga = gloss(listOf(a)).takeIf { a.lemma.pos in CONTENT && !a.lemma.isRare }
        val gb = gloss(listOf(b)).takeIf { b.lemma.pos in CONTENT }
        val why = if (a.isVerb && b.isVerb && ga != null && gb != null && ga != gb) {
            "${q(given.text)} is from ${a.lemma.lemma} (${ga}). Here you need ${b.lemma.lemma} ($gb): ${q(expected.text)}."
        } else if (ga != null && gb != null && ga != gb) {
            "${name(given, a)} means $ga. Here you need ${name(expected, b)}: $gb."
        } else {
            "The word here is ${q(expected.text)}, not ${q(given.text)}."
        }
        val nudge = if (ga != null && a.isVerb) "${q(given.text)} is from ${a.lemma.lemma}: $ga. Is that what the sentence needs?" else if (ga != null) "${q(given.text)} means $ga. Is that what the sentence needs?" else "Another word is needed instead of ${q(given.text)}."
        return make(ErrorKind.WORD_CHOICE, nudge, why, null)
    }

    /** “vado” (andare), or just “casa” for a word in its base form. */
    private fun name(word: AnswerWord, r: Reading): String =
        if (r.lemma.lemma == word.key || !r.isVerb) q(word.text) else "${q(word.text)} (${r.lemma.lemma})"

    // ---- Missing, extra and misplaced words ----

    private fun missing(expected: AnswerWord, at: Int, s: Sentence): Correction {
        val e = expected.key
        val chunk = if (e.length <= 3 || e.endsWith("'")) s.chunk(at, at + 1) else s.chunk(at - 1, at)
        val make = { kind: ErrorKind, nudge: String, why: String, topic: String? -> Correction(kind, "", expected.text, nudge, why, topic) }
        val next = s.words.getOrNull(at + 1)?.key
        val reflexive = REFLEXIVE[e]
        return when {
            reflexive != null && s.readings(at + 1).any { r -> r.verbForms.any { f -> f.finite && f.persons.any { it in reflexive } } } ->
                make(ErrorKind.MISSING, "A small pronoun is missing before the verb.", "The verb is reflexive here, so it needs its pronoun: ${q(chunk)}.", "verbi-riflessivi")
            e in Rules.PRONOUNS && pronounPlace(at, s) ->
                make(ErrorKind.MISSING, "A small pronoun is missing.", "The pronoun ${q(expected.text)} can't be left out: ${q(chunk)}. It is ${Rules.PRONOUNS[e]}.", "pronomi-diretti-indiretti")
            e in Rules.ARTICLES && next in Rules.POSSESSIVES ->
                make(ErrorKind.ARTICLE, "Something is missing before the possessive.", "A possessive takes the article: ${q(s.chunk(at, at + 2))}.", "possessivi")
            e in Rules.ARTICLES ->
                make(ErrorKind.ARTICLE, "An article is missing.", "Italian needs the article here, even where English drops it: ${q(chunk)}.", "articoli")
            Rules.prepositionOf(e) != null -> {
                val ep = Rules.prepositionOf(e)!!
                val verb = (at - 1 downTo maxOf(0, at - 2)).firstNotNullOfOrNull { k -> s.readings(k).firstOrNull { it.isVerb && ep in Rules.GOVERNMENT[it.lemma.lemma].orEmpty() } }
                make(ErrorKind.PREPOSITION, "A preposition is missing.",
                    (verb?.let { "${it.lemma.lemma.replaceFirstChar { c -> c.uppercase() }} takes ${q(ep)}" } ?: "A preposition is needed here") + ": ${q(chunk)}.", "usi-preposizioni")
            }
            e == "che" -> make(ErrorKind.MISSING, "One small word is missing. English often drops it; Italian can't.", "“That” can be dropped in English, but “che” can't: ${q(s.chunk(at - 1, at + 1))}.", null)
            e == "non" -> make(ErrorKind.MISSING, "Something that makes it negative is missing.", "Italian still needs ${q("non")} before the verb: ${q(chunk)}.", null)
            else -> make(ErrorKind.MISSING, "A word is missing.", "${q(expected.text)} is missing${if (at > 0 || e.length <= 3) ": ${q(chunk)}" else ""}.", null)
        }
    }

    private fun extra(given: AnswerWord, at: Int, s: Sentence): Correction? {
        val g = given.key
        val make = { kind: ErrorKind, nudge: String, why: String, topic: String? -> Correction(kind, given.text, "", nudge, why, topic) }
        val here = s.words.getOrNull(at)?.key
        val noun = s.words.getOrNull(at + 1)?.key
        return when {
            g in Rules.ARTICLES && here in Rules.POSSESSIVES && noun in Rules.FAMILY ->
                make(ErrorKind.ARTICLE, "Does this need its article? Think about who it is.", "One close relative takes no article: ${q(s.chunk(at, at + 1))}.", "possessivi")
            g in Rules.ARTICLES -> make(ErrorKind.ARTICLE, "One article too many.", "No article here${s.words.getOrNull(at)?.let { ": just ${q(it.text)}" }.orEmpty()}.", "articoli")
            // An unneeded subject pronoun is style, not a mistake.
            g in SUBJECTS -> null
            Rules.prepositionOf(g) != null && s.readings(at).any { r -> r.verbForms.any { it.mood == "infinito" } } && s.look(s.key(at - 1).orEmpty()).any { it.lemma.lemma in MODALS } ->
                make(ErrorKind.PREPOSITION, "One preposition too many.", "Dovere, potere, volere and sapere go straight to the infinitive: ${q(s.chunk(at - 1, at))}.", "irregolari-modali")
            Rules.prepositionOf(g) != null -> make(ErrorKind.PREPOSITION, "One preposition too many.", "No ${q(given.text)} here${s.words.getOrNull(at)?.let { ": it goes straight on to ${q(it.text)}" }.orEmpty()}.", "usi-preposizioni")
            else -> make(ErrorKind.EXTRA, "There is a word too many: look at ${q(given.text)}.", "${q(given.text)} is not needed here.", null)
        }
    }

    private fun misplaced(expected: AnswerWord, at: Int, s: Sentence): Correction {
        val pronoun = expected.key in Rules.PRONOUNS && pronounPlace(at, s)
        val chunk = s.chunk(if (at == 0 || pronoun) at else at - 1, at + 1)
        return if (expected.key == "non") {
            Correction(ErrorKind.WORD_ORDER, expected.text, expected.text, "Right words. Where does “non” go?", "“Non” goes before the verb: ${q(s.chunk(at, at + 1))}.", null)
        } else if (pronoun) {
            Correction(ErrorKind.WORD_ORDER, expected.text, expected.text, "Right words. Where does ${q(expected.text)} go?", "The pronoun goes before a conjugated verb: ${q(chunk)}.", "posizione-pronomi")
        } else {
            Correction(ErrorKind.WORD_ORDER, expected.text, expected.text, "Right words, but ${q(expected.text)} is in the wrong place.", "${q(expected.text)} goes here: ${q(chunk)}.", null)
        }
    }

    private val BRACKETS = Regex("\\([^)]*\\)")
}

private const val PRONOUN_PLACE = "posizione-pronomi"
private val ATTACHED = listOf("glielo", "gliela", "gliene", "mi", "ti", "si", "ci", "vi", "lo", "la", "li", "le", "gli", "ne")
private val REFLEXIVE_BEFORE = setOf("me", "te", "se", "ce", "ve")
private val FEELING = setOf("impressione", "paura", "speranza", "peccato", "dubbio")
private const val MAX_GLOSS = 40
private val CONTENT = setOf("noun", "verb", "adj", "adv")
private val AUXILIARIES = setOf("essere", "avere")
private val MODALS = setOf("dovere", "potere", "volere", "sapere")
private val COMPARATIVES = setOf("più", "meno", "migliore", "peggiore", "meglio", "peggio", "maggiore", "minore")
private val REFLEXIVE = mapOf("mi" to setOf("io"), "ti" to setOf("tu"), "si" to setOf("lui/lei", "loro"), "ci" to setOf("noi"), "vi" to setOf("voi"))
private val SUBJECTS = setOf("io", "tu", "lui", "lei", "noi", "voi", "loro")
private val TIME_WORDS = setOf("anno", "anni", "mese", "mesi", "giorno", "giorni", "settimana", "settimane", "ora", "ore", "minuto", "minuti", "tempo", "ieri", "lunedì", "sempre")
private val OPINION = setOf(
    "pensare", "credere", "sperare", "volere", "desiderare", "temere", "dubitare", "preferire", "immaginare", "supporre", "ritenere",
    "sembrare", "parere", "aspettare", "aspettarsi", "bisognare", "dispiacere", "piacere", "suggerire", "augurare", "augurarsi", "pretendere",
)
private val CERTAIN = setOf("vero", "certo", "chiaro", "sicuro", "evidente", "ovvio", "detto")

/** Little words an accent tells apart. */
private val ACCENT_PAIRS = mapOf(
    "è" to "With the accent “è” is “is”; without it “e” is “and”.",
    "e" to "Without the accent “e” is “and”; “è” is “is”.",
    "sì" to "With the accent “sì” is “yes”; “si” is the reflexive pronoun.",
    "si" to "Without the accent “si” is the reflexive pronoun; “sì” is “yes”.",
    "là" to "With the accent “là” is “there”; “la” is “the” or “her”.",
    "lì" to "With the accent “lì” is “there”; “li” is “them”.",
    "dà" to "With the accent “dà” is “gives”; “da” is “from” or “by”.",
    "da" to "Without the accent “da” is “from” or “by”; “dà” is “gives”.",
    "né" to "With the accent “né” is “nor”; “ne” is “of it”.",
    "ne" to "Without the accent “ne” is “of it”; “né” is “nor”.",
    "sé" to "With the accent “sé” is “oneself”; “se” is “if”.",
    "se" to "Without the accent “se” is “if”; “sé” is “oneself”.",
    "tè" to "With the accent “tè” is “tea”; “te” is “you”.",
    "perché" to "“Perché” ends in é, with the accent leaning right.",
)
