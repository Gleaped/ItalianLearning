package com.gleaped.italianlearning.domain.writing

import com.gleaped.italianlearning.domain.tutor.Agreement
import com.gleaped.italianlearning.domain.tutor.Reading
import com.gleaped.italianlearning.domain.tutor.Rules
import com.gleaped.italianlearning.domain.tutor.VerbForm

/**
 * Finds grammar slips in free text with the dictionary's help: articles and adjectives that do not
 * agree, joined prepositions left apart, "io va", "ho andato", "voglio vado", "ho bisogno comprare".
 *
 * There is no right answer to compare with, so every rule looks at neighbouring words only and
 * speaks up only when no reading of them would make the text right. A rule that raises a note on
 * the correct Italian in the course does not belong here (WritingCorpusTest). Pure Kotlin.
 *
 * [look] gives the dictionary's readings of a word; empty when it does not know the word.
 * [spoken] text comes from a recogniser: without commas and in its own spelling, so the rules that
 * need either stay out of it.
 */
internal class GrammarScan(private val text: String, private val look: (String) -> List<Reading>, private val spoken: Boolean = false) {

    private class Word(val text: String, val start: Int, val end: Int, /** Nothing but a space before it. */ val joined: Boolean) {
        val lower = text.lowercase().replace('’', '\'')
        val capital = text.first().isUpperCase()
        val number = text.first().isDigit()
    }

    private val words: List<Word> = buildList {
        var last = -1
        for (m in WORD.findAll(text)) {
            val between = if (last < 0) "." else text.substring(last, m.range.first)
            add(Word(m.value, m.range.first, m.range.last + 1, between.isEmpty() || between == " "))
            last = m.range.last + 1
        }
    }

    private val cache = HashMap<String, List<Reading>>()

    /** Everything a word can be. */
    private fun everything(i: Int): List<Reading> = words.getOrNull(i)?.let { w -> 
        cache.getOrPut(w.lower) { look(w.lower).filterNot { it.lemma.lemma.first().isUpperCase() } }
    }.orEmpty()

    /** What a word is, without the readings nobody means ("gente" as a participle of "gire"). */
    private fun readings(i: Int): List<Reading> {
        val all = everything(i)
        return all.filter { (it.lemma.freqRank ?: Int.MAX_VALUE) <= RARE }.ifEmpty { all }
    }

    private class Found(val from: Int, val to: Int, val note: WritingNote)
    private val found = ArrayList<Found>()

    /** The Grammatica page of the rules now running. */
    private var page: String? = null

    private fun note(from: Int, to: Int, message: String, topic: String? = page) {
        // One note for one stretch of text: the first rule to see it wins.
        if (found.any { (from >= it.from && to <= it.to) || (from <= it.from && to >= it.to) }) return
        val quote = text.substring(words[from].start, words[to].end)
        found += Found(from, to, WritingNote(NoteKind.PATTERN, message, quote, topic))
    }

    private fun lower(i: Int): String = words.getOrNull(i)?.lower.orEmpty()

    /** The word at [i] follows the one before it with only a space between. */
    private fun follows(i: Int): Boolean = words.getOrNull(i)?.joined == true

    private fun startsClause(i: Int): Boolean = !follows(i) || lower(i - 1) in OPENERS

    /** Not after a comma, where a list may be going on. */
    private fun startsSentence(i: Int): Boolean = if (follows(i)) lower(i - 1) in OPENERS else text.substring(0, words[i].start).trimEnd().let { it.isEmpty() || it.last() in ".!?…:\n" }

    private fun isNounOnly(i: Int): Boolean = readings(i).let { r -> r.isNotEmpty() && r.all { it.isNoun } }
    private fun isAdjectiveOnly(i: Int): Boolean = readings(i).let { r -> r.isNotEmpty() && r.all { it.isAdjective } }

    /** A verb and nothing else a reader would think of: "di violino" is no form of "violare". */
    private fun isVerbOnly(i: Int): Boolean = lower(i) == "sono" || everything(i).let { all ->
        val (verbs, others) = all.partition { it.isVerb }
        verbs.isNotEmpty() && (others.isEmpty() || verbs.any { (it.lemma.freqRank ?: Int.MAX_VALUE) <= COMMON } && others.all { (it.lemma.freqRank ?: Int.MAX_VALUE) > OBSCURE })
    }
    private fun forms(i: Int): List<VerbForm> = readings(i).flatMap { it.verbForms }
    private fun hasLemma(i: Int, lemmas: Set<String>): Boolean = readings(i).any { it.isVerb && it.lemma.lemma in lemmas }
    private fun isFinite(i: Int): Boolean = isVerbOnly(i) && forms(i).let { f -> f.isNotEmpty() && f.all { it.finite } }
    private fun isInfinitive(i: Int): Boolean = !words[i].capital && isVerbOnly(i) && forms(i).any { it.mood == "infinito" } && forms(i).none { it.finite }
    private fun isGerund(i: Int): Boolean = lower(i).endsWith("ndo") && isVerbOnly(i) && forms(i).all { it.mood == "gerundio" }

    private fun agreements(i: Int): List<Agreement> = everything(i).flatMap { r ->
        val word = lower(i)
        when {
            // "il pilota", "la pilota"
            r.isNoun && PEOPLE.containsMatchIn(word) -> r.agreements.map { it.copy(feminine = null) }
            // "città", "film": one form for both numbers.
            r.isNoun && ("invariable" in r.lemma.notes.orEmpty() || "plural: ${r.lemma.lemma}" == r.lemma.notes || (r.lemma.freqRank ?: Int.MAX_VALUE) > RARE || word.last() !in "aeio") -> r.agreements.map { it.copy(plural = null) }
            // "le uova", "le dita": feminine in the plural only.
            r.isNoun && r.lemma.gender == "m" && word.endsWith("a") -> r.agreements.map { if (it.plural == true) it.copy(feminine = true) else it }
            else -> r.agreements
        }
    }

    fun run(): List<WritingNote> {
        for (i in words.indices) {
            on("articoli") { articles(i) }
            on("aggettivi") {
                agreement(i)
                quantities(i)
            }
            on("passato-prossimo") { auxiliaries(i) }
            on("presente") { persons(i) }
            on("modi-indefiniti") { verbsInARow(i) }
            on("usi-preposizioni") { prepositions(i) }
            on("congiuntivo-uso") { congiuntivo(i) }
            on(null) {
                habits(i)
                if (!spoken) negation(i)
                nearMisses(i)
                governs(i)
                agreesWithWhatFollows(i)
            }
            on("posizione-pronomi") { pronouns(i) }
        }
        return found.map { it.note }.distinctBy { it.message to it.quote?.lowercase() }
    }

    private inline fun on(topic: String?, rules: () -> Unit) {
        page = topic
        rules()
    }

    // ---- articles

    private fun articles(i: Int) {
        val w = words[i]
        if (!follows(i + 1)) return
        val next = words[i + 1]

        // "di il", "a la": joined into one word.
        // "tira su il morale": su is part of the verb.
        // "mi da il libro": dà, the verb.
        if (w.lower == "da" && next.lower in DEFINITE && follows(i) && lower(i - 1) in GIVEN_TO) {
            if (!spoken) note(i, i, "The verb “dà” (gives) is written with an accent: mi dà.", null)
            return
        }
        val particle = w.lower == "su" && (!follows(i) || readings(i - 1).any { it.isVerb } || i < 2)
        if (w.lower in JOINING && !particle && next.lower in DEFINITE && !next.capital && follows(i + 2)) {
            val article = next.lower
            val joined = Rules.JOINED.entries.firstOrNull { it.value == (w.lower to article) && it.key !in setOf("col", "coi") }?.key
            if (joined != null && readings(i + 2).any { it.isNoun || it.isAdjective }) {
                return note(i, i + 1, "“${w.lower}” and the article become one word: $joined.", "preposizioni-articolate")
            }
        }

        OTHER[w.lower to next.lower]?.let { return note(i, i + 1, "It is written “$it”.") }

        val article = Rules.articleOf(w.lower) ?: return
        // "ne i", "sui" and the like are articles too; "del" can be partitive, which agrees all the same.
        val own = Rules.ARTICLES.getValue(article)
        val r = readings(i + 1)
        if (r.isEmpty() || next.capital || next.number || next.lower in EITHER_GENDER || AGENT.containsMatchIn(next.lower) || text.getOrNull(next.end) == '-') return
        // "nel I secolo"
        if (w.capital && follows(i)) return
        // "dai voce alla tua opinione", "non mi dai fastidio", "dagli tempo"
        if (w.lower == "dai" && (startsClause(i) || lower(i - 1) in SMALL || lower(i - 1) in SUBJECTS || lower(i - 1) in setOf("e", "se", "spesso", "sempre"))) return
        if (w.lower == "dagli" && startsClause(i)) return
        // "gli uni e gli altri"
        if (next.lower == "uni") return
        // "al luna park", "il base jumping": the English word that follows is the one with the article.
        if (follows(i + 2) && words[i + 2].text.length > 3 && !words[i + 2].number && words[i + 2].lower.last() !in "aeiouàèéìòù'" && lower(i + 2) !in COMPASS) return
        val alone = w.lower in Rules.ARTICLES
        // "la aiuto", "gli studio": a pronoun before a verb.
        val subject = !follows(i) && follows(i + 2) && lower(i + 2) in IS
        if (alone && article in ALSO_PRONOUNS && r.any { it.isVerb } && !subject) return
        if (!r.all { it.isNoun || it.isAdjective || subject && it.isVerb } || r.none { it.isNoun || it.isAdjective }) return
        val fits = agreements(i + 1)
        if (fits.isEmpty()) return

        if (fits.none { it.fits(own) }) {
            val plural = fits.all { it.plural == true }
            val feminine = fits.all { it.feminine == true }
            val masculine = fits.all { it.feminine == false }
            if (!feminine && !masculine) {
                if (plural && own.plural == false) note(i, i + 1, "“${next.text}” is plural, so the article is plural too.")
                return
            }
            val right = article(next.lower, feminine, plural, Rules.isIndefinite(article))
            val what = (if (feminine) "feminine" else "masculine") + if (plural) " plural" else ""
            val full = Rules.JOINED[w.lower]?.first?.let { p -> Rules.JOINED.entries.firstOrNull { e -> e.value == (p to right) }?.key } ?: right
            return note(i, i + 1, "“${next.text}” is $what: ${together(full, next.text)}.")
        }

        if (spoken) return
        // The right gender and number, the wrong shape: "il studente", "la amica", "lo libro".
        val start = Rules.startOf(next.lower)
        if (next.lower in LOOSE_START || next.lower.startsWith("h")) return
        val feminine = own.feminine ?: fits.mapNotNull { it.feminine }.distinct().singleOrNull() ?: return
        val right = article(next.lower, feminine, own.plural == true, Rules.isIndefinite(article))
        if (right == article) return
        // "una amica" and "una ora" are heavy, not wrong.
        if (article == "una") return
        // "uno nuovo", "uno estroverso": the pronoun.
        if (article == "uno" && !isNounOnly(i + 1)) return
        val full = Rules.JOINED[w.lower]?.first?.let { p -> Rules.JOINED.entries.firstOrNull { e -> e.value == (p to right) }?.key } ?: right
        val why = when (start) {
            Rules.Start.VOWEL -> "Before a vowel"
            Rules.Start.SPECIAL -> "Before s + consonant, z, gn, ps and the like"
            Rules.Start.PLAIN -> "Before “${next.text}”"
        }
        note(i, i + 1, "$why the article is “$full”: ${together(full, next.text)}.")
    }

    private fun article(noun: String, feminine: Boolean, plural: Boolean, indefinite: Boolean): String {
        val start = Rules.startOf(noun)
        return when {
            indefinite && !plural -> if (feminine) (if (start == Rules.Start.VOWEL) "un'" else "una") else if (start == Rules.Start.SPECIAL) "uno" else "un"
            feminine -> if (plural) "le" else if (start == Rules.Start.VOWEL) "l'" else "la"
            plural -> if (start == Rules.Start.PLAIN) "i" else "gli"
            else -> when (start) {
                Rules.Start.VOWEL -> "l'"
                Rules.Start.SPECIAL -> "lo"
                Rules.Start.PLAIN -> "il"
            }
        }
    }

    private fun together(article: String, noun: String) = if (article.endsWith("'")) article.replace('\'', '’') + noun else "$article $noun"

    // ---- nouns with their adjectives

    private fun agreement(i: Int) {
        if (!follows(i + 1)) return
        // "mio madre", "questo casa", "quelle ragazzi"
        POINTING[lower(i)]?.let { own ->
            if (isNounOnly(i + 1) && !words[i + 1].capital && lower(i + 1) !in EITHER_GENDER && lower(i + 1) !in NOT_COUNTED) {
                val noun = agreements(i + 1)
                if (noun.isNotEmpty() && noun.none { it.fits(own) }) note(i, i + 1, "“${lower(i)}” agrees with its noun, and “${words[i + 1].text}” is ${noun.first().english}.")
            }
        }
        // "il mia telefono"
        val owner = POINTING[lower(i + 1)].takeIf { lower(i + 1) in Rules.POSSESSIVES }
        val before = Rules.articleOf(lower(i))?.let { Rules.ARTICLES[it] }
        if (owner != null && before != null && !owner.fits(before)) {
            return note(i, i + 1, "The article and the possessive agree with the same noun: il mio, la mia, i miei, le mie.", "possessivi")
        }
        // "una grossa problema"
        if (before != null && follows(i + 2) && (isAdjectiveOnly(i + 1) || lower(i + 1) in PLAIN_ADJECTIVES) && isNounOnly(i + 2) && !words[i + 2].capital && lower(i + 2) !in EITHER_GENDER && lower(i + 2) !in NOT_COUNTED && lower(i + 1) !in ALSO_ADVERBS && lower(i + 1) !in COLOURS_FIXED && (lower(i + 1) to lower(i + 2)) !in COMPOUNDS) {
            val adjective = readings(i + 1).filter { it.isAdjective }.flatMap { it.agreements }
            val noun = agreements(i + 2)
            if (adjective.any { it.fits(before) } && noun.isNotEmpty() && noun.none { n -> adjective.any { it.fits(n) } }) {
                return note(i, i + 2, "“${words[i + 2].text}” is ${noun.first().english}, and the words before it agree with it.")
            }
        }
        predicate(i)
        val article = Rules.ARTICLES[lower(i)]?.takeIf { lower(i) !in ALSO_PRONOUNS || !readings(i + 1).any { r -> r.isVerb } } ?: return
        if (!isNounOnly(i + 1) || words[i + 1].capital || agreements(i + 1).none { it.fits(article) }) return
        // "una tazza di tè caldo", "il vestito della sposa": the noun must stand on its own.
        if (follows(i) && lower(i - 1) in Rules.SIMPLE_PREPOSITIONS + setOf("e", "o", "né")) return
        val noun = agreements(i + 1).filter { it.fits(article) }.map { Agreement(it.feminine ?: article.feminine, it.plural ?: article.plural) }
        if (noun.any { it.feminine == null }) return

        // "la casa rosso"
        if (follows(i + 2) && isAdjectiveOnly(i + 2) && !words[i + 2].capital && lower(i + 1) !in EITHER_GENDER && lower(i + 2) !in COLOURS_FIXED && lower(i + 2) !in ALSO_ADVERBS && lower(i + 2) !in NEW_PHRASE && !(spoken && lower(i + 2) == "vero") && !(lower(i + 1) in TIMES && follows(i) && lower(i - 1) in setOf("tutti", "tutte")) && !(follows(i + 3) && lower(i + 3) in SHADES) && text.getOrNull(words[i + 2].end) != '-') {
            val adjective = agreements(i + 2)
            if (adjective.isNotEmpty() && adjective.none { a -> noun.any { it.fits(a) } }) {
                return note(i + 1, i + 2, "The adjective agrees with its noun: “${words[i + 1].text}” is ${noun.first().english}.")
            }
        }
    }

    /** "la casa è bello", "i miei amici sono simpatico" */
    private fun predicate(i: Int) {
        val article = Rules.ARTICLES[lower(i)]
        if (article == null && lower(i) !in POINTING || !startsClause(i)) return
        var n = i + 1
        while (follows(n + 1) && lower(n) in Rules.POSSESSIVES) n++
        if (article == null) n = i + 1
        if (article != null && isAdjectiveOnly(n) && follows(n + 1)) n++
        val alone = isNounOnly(n) || !follows(i) && readings(n).any { it.isNoun }
        if (!alone || words[n].capital || lower(n) in EITHER_GENDER || !follows(n + 1) || lower(n + 1) !in IS) return
        val own = article ?: POINTING.getValue(lower(i))
        val noun = agreements(n).filter { it.fits(own) }.map { Agreement(it.feminine ?: own.feminine, it.plural ?: own.plural) }
        if (noun.isEmpty() || noun.any { it.feminine == null }) return
        // "sia il canguro che l'opossum sono marsupiali"
        if (noun.all { it.plural == false } != (lower(n + 1) in setOf("è", "era"))) return
        if (lower(n + 2) in BEEN && follows(n + 2) && lower(n) !in WHEN) {
            val been = Agreement(feminine = lower(n + 2).last() in "ae" && lower(n + 2) != "stato", plural = lower(n + 2).last() in "ie")
            if (noun.none { it.fits(been) }) return note(i, n + 2, "With “essere” the participle agrees with the subject, and “${words[n].text}” is ${noun.first().english}.")
        }
        // "questa volta è diverso", "l'aereo ora è pronto": a time, not the subject.
        if (lower(n) == "volta" || lower(n) in WHEN && lower(i) in setOf("questo", "questa", "quel", "quella", "una", "un") || lower(n) == "ora" && n > i + 1) return
        var a = n + 2
        while (follows(a) && lower(a) in DEGREE + Rules.BETWEEN) a++
        // "la legge è stato approvato", "la mia amica è andato"
        val participle = if (follows(a) && !words[a].capital) everything(a).filter { it.isVerb }.flatMap { it.verbForms }.takeIf { f -> f.isNotEmpty() && f.all { it.mood == "participio" } }?.mapNotNull { it.agreement }.orEmpty() else emptyList()
        if (lower(n) !in WHEN && lower(a) !in setOf("subito", "solito", "successo") && lower(a) !in COLOURS_FIXED && lower(a) !in ALSO_THINGS && participle.isNotEmpty() && participle.none { x -> noun.any { it.fits(x) } }) {
            return note(i, a, "With “essere” the participle agrees with the subject, and “${words[n].text}” is ${noun.first().english}.")
        }
        if (!follows(a) || !isAdjectiveOnly(a) || lower(a) in ALSO_ADVERBS || lower(a) in COLOURS_FIXED || lower(a) in ALSO_THINGS || words[a].capital || follows(a + 1) && lower(a + 1) !in AFTER_ADJECTIVE) return
        val adjective = agreements(a)
        if (adjective.isNotEmpty() && adjective.none { x -> noun.any { it.fits(x) } }) {
            note(i, a, "“${words[a].text}” describes “${words[n].text}”, which is ${noun.first().english}, so it takes that ending.")
        }
    }

    // ---- molto, qualche, ogni, tutti

    private fun quantities(i: Int) {
        if (!follows(i + 1) || words[i + 1].capital || lower(i + 1) in EITHER_GENDER || lower(i + 1) in NOT_COUNTED) return
        val noun = if (isNounOnly(i + 1)) agreements(i + 1) else emptyList()
        if (noun.isEmpty()) return
        val allPlural = noun.none { it.plural == false } && noun.any { it.plural == true }
        val allSingular = noun.all { it.plural == false }
        when (val q = lower(i)) {
            "molto", "tanto", "troppo", "poco" -> {
                if (follows(i) && (lower(i - 1) == "un" || lower(i - 1) == "di")) return
                // "siamo molto amici", but "ci sono molto persone"
                if (follows(i) && hasLemma(i - 1, setOf("essere")) && !(follows(i - 1) && lower(i - 2) in setOf("ci", "c'"))) return
                // "un'idea molto ristretta": what follows describes the noun before.
                if (follows(i) && isNounOnly(i - 1)) return
                // "ti amo molto, mamma", heard without its comma
                if (spoken && lower(i + 1) in CALLED) return
                if (noun.none { it.fits(Agreement(feminine = false, plural = false)) }) {
                    val f = noun.all { it.feminine == true }
                    if (!f && !noun.all { it.feminine == false }) return
                    val stem = if (q == "poco" && (f && allPlural || !f && allPlural)) "poch" else q.dropLast(1)
                    val end = if (f) (if (allPlural) "e" else "a") else "i"
                    note(i, i + 1, "Before a noun “$q” agrees with it: ${stem.let { if (q == "poco" && !allPlural) "poc" else it }}$end ${words[i + 1].text}.")
                }
            }
            "molti", "molte", "tanti", "tante", "troppi", "troppe", "pochi", "poche", "molta", "tanta", "troppa", "poca" -> {
                val own = Agreement(feminine = q.last() in "ea", plural = q.last() in "ei")
                if (noun.none { it.fits(own) }) note(i, i + 1, "“$q” agrees with its noun, and “${words[i + 1].text}” is ${noun.first().english}.")
            }
            "qualche", "ogni" -> if (allPlural) note(i, i + 1, "“$q” is followed by a singular noun, even when the meaning is plural.")
            in SMALL_NUMBERS -> if (allSingular && lower(i + 1) !in NOT_AFTER_NUMBERS && !(follows(i) && (lower(i - 1) in Rules.JOINED || lower(i - 1) in Rules.ARTICLES))) note(i, i + 1, "After “$q” the noun is plural: due libri, tre case.")
            "alcuni", "alcune" -> if (allSingular) note(i, i + 1, "“$q” is followed by a plural noun. With a singular one use “qualche”.")
            "tutti", "tutte" -> if (allPlural && lower(i + 1) in TIMES) note(i, i + 1, "“$q” keeps the article: $q ${if (q == "tutte") "le" else article(lower(i + 1), feminine = false, plural = true, indefinite = false)} ${words[i + 1].text}.")
        }
    }

    // ---- essere or avere, and the participle

    private fun auxiliaries(i: Int) {
        val helper = if (lower(i) == "aver") "avere" else readings(i).firstOrNull { it.isVerb && it.lemma.lemma in setOf("essere", "avere") }?.lemma?.lemma ?: return
        if (!isFinite(i) && lower(i) != "sono" && lower(i) !in setOf("aver", "avere", "avendo")) return
        var p = i + 1
        while (follows(p) && lower(p) in Rules.BETWEEN) p++
        if (!follows(p)) return
        val rs = readings(p).filter { it.isVerb }
        val participles = rs.flatMap { it.verbForms }.filter { it.mood == "participio" }
        if (rs.isEmpty() || participles.isEmpty() || rs.any { r -> r.verbForms.any { it.finite } }) return

        if (helper == "avere") {
            if (rs.all { it.takesEssere == true } && lower(p) !in setOf("entrate", "uscite", "successo") && rs.any { it.lemma.lemma in ALWAYS_ESSERE }) {
                note(i, p, "“${rs.first().lemma.lemma}” takes “essere” in compound tenses: ${ESSERE_FOR[lower(i)] ?: "è"} ${words[p].text.let { t -> if (lower(i) in setOf("abbiamo", "avete", "hanno", "avevamo", "avevano") && t.endsWith("o")) t.dropLast(1) + "i" else t }}.")
            } else if (follows(i) && (lower(i - 1) to lower(i)) in REFLEXIVE_HAVE) {
                note(i - 1, p, "A reflexive verb takes “essere” in compound tenses: mi sono alzato, ti sei divertito.")
            }
        } else if (lower(i) in setOf("sono", "sei", "siamo", "siete") && !(follows(i) && lower(i - 1) in setOf("si", "ci", "vi", "mi", "ti"))) {
            val lemma = rs.first().lemma.lemma
            if (lemma in ALWAYS_AVERE && lower(p).endsWith("o")) {
                return note(i, p, "“$lemma” takes “avere” in compound tenses: ${AVERE_FOR.getValue(lower(i))} ${words[p].text}.")
            }
            val agreements = participles.mapNotNull { it.agreement }
            if (lower(i) in setOf("siamo", "siete") && agreements.isNotEmpty() && agreements.all { it.plural == false } && rs.any { it.lemma.lemma in ALWAYS_ESSERE }) {
                note(i, p, "With “essere” the participle agrees with the subject, which is plural here: siamo andati, siamo andate.")
            }
        }
    }

    // ---- the person of the verb

    private fun persons(i: Int) {
        val w = lower(i)
        val person = when (w) {
            "io", "tu", "noi", "voi", "loro" -> w
            "lui", "lei" -> "lui/lei"
            else -> null
        }
        // "sia Tom che io eravamo": both are the subject.
        val both = (i - 1 downTo maxOf(0, i - 6)).takeWhile { follows(it + 1) }.any { lower(it) == "sia" }
        // "noi si va": everyday Tuscan for "noi andiamo".
        val tuscan = w == "noi" && follows(i + 1) && lower(i + 1) == "si"
        // "io è meglio che vada": the sentence begins again after io.
        val anew = lower(i + 1) == "è" && lower(i + 2) in setOf("meglio", "peggio")
        if (person != null && !both && !tuscan && !anew && startsClause(i)) {
            var v = i + 1
            while (follows(v) && (lower(v) in SMALL || lower(v) in Rules.BETWEEN)) v++
            if (follows(v) && isFinite(v) && !words[v].capital) {
                val all = forms(v)
                // "lui lo stimo molto": lui is whom I respect.
                val about = lower(i + 1) in ABOUT[w].orEmpty() && all.any { "io" in it.persons || "tu" in it.persons || "noi" in it.persons }
                // The three singular persons of the congiuntivo presente are one form, however the dictionary lists it.
                val anyOne = person in ONE_PERSON && all.any { f -> f.mood == "congiuntivo" && f.tense == "presente" && f.persons.any { it in ONE_PERSON } }
                if (!about && !anyOne && all.none { it.persons.isEmpty() || person in it.persons } && !(w == "loro" && v == i + 1 && readings(v).any { !it.isVerb })) {
                    val who = all.flatMap { it.persons }.distinct().joinToString(", ")
                    note(i, v, "“${words[v].text}” goes with $who, not with $w.")
                }
            }
        }
        // "lei sei": the number six keeps the general rule away.
        if (w in setOf("lui", "lei") && !follows(i) && lower(i + 1) == "sei" && follows(i + 2)) note(i, i + 1, "“sei” goes with tu. With $w it is “$w è”.")
        // "chi vogliono"
        if (w == "chi" && !follows(i) && follows(i + 2) && hasLemma(i + 1, MODALS) && isFinite(i + 1) && isInfinitive(i + 2) && '?' !in text.substring(words[i].end).substringBefore('.') && forms(i + 1).let { f -> f.isNotEmpty() && f.all { it.persons == setOf("loro") } }) {
            note(i, i + 1, "“chi” is singular in Italian: chi vuole, chi arriva.")
        }
        // "Marco e Lucia va", "io e Marco vado"
        if (!follows(i) && (words[i].capital || person == "io") && follows(i + 3) && lower(i + 1) == "e" && !words[i + 1].capital && isFinite(i + 3) && !words[i + 3].capital) {
            val withMe = w == "io" || lower(i + 2) == "io"
            if ((withMe || words[i + 2].capital) && !isVerbOnly(i)) {
                val all = forms(i + 3)
                val who = if (withMe) "noi" else "loro"
                if (all.none { it.persons.isEmpty() || who in it.persons } && all.any { "lui/lei" in it.persons || "io" in it.persons } && lower(i + 3) !in IMPERSONAL - "va") {
                    note(i, i + 3, "Two people together take the ${if (withMe) "noi" else "loro"} form of the verb.")
                }
            }
        }
        // "la gente sono", "i miei amici va"
        val article = Rules.ARTICLES[w] ?: return
        if (!startsSentence(i) || !follows(i + 1)) return
        var n = i + 1
        while (follows(n + 1) && lower(n) in Rules.POSSESSIVES) n++
        if (!isNounOnly(n) || words[n].capital || lower(n) in EITHER_GENDER || lower(n) in DAYS || lower(n) in WHEN || !follows(n + 1)) return
        val noun = agreements(n).filter { it.fits(article) }
        if (noun.isEmpty()) return
        var v = n + 1
        if (lower(v) == "non") v++
        if (!follows(v) || !isFinite(v)) return
        val all = forms(v)
        val essere = hasLemma(v, setOf("essere"))
        val plural = noun.all { (it.plural ?: article.plural) == true }
        val singular = noun.all { (it.plural ?: article.plural) == false }
        if (all.any { it.persons.isEmpty() }) return
        if (singular && all.none { "lui/lei" in it.persons } && all.any { "loro" in it.persons } && (!essere || lower(n) in COLLECTIVE)) {
            note(i, v, if (lower(n) in COLLECTIVE) "“${words[n].text}” is singular in Italian, so the verb is too: la gente è, la gente va." else "“${words[n].text}” is singular, so the verb is singular too.")
        } else if (plural && !essere && v == n + 1 && all.none { "loro" in it.persons } && all.any { "lui/lei" in it.persons } && lower(v) !in IMPERSONAL) {
            note(i, v, "“${words[n].text}” is plural, so the verb is plural too.")
        }
    }

    // ---- one verb after another

    private fun verbsInARow(i: Int) {
        if (!follows(i + 1) || !readings(i).any { it.isVerb }) return
        val clause = startsClause(i) || lower(i - 1) in setOf("io", "tu", "noi", "voi", "lui", "lei", "loro", "non")
        if (hasLemma(i, MODALS) && isFinite(i)) {
            if (clause && !openedBySubordinate(i) && isFinite(i + 1) && forms(i + 1).none { it.mood == "congiuntivo" && it.tense == "imperfetto" } && lower(i + 1) !in setOf("sono", "è") && !hasLemma(i + 1, MODALS)) {
                note(i, i + 1, "After volere, potere and dovere the second verb is an infinitive: voglio mangiare, posso venire.")
            }
            if (lower(i + 1) in setOf("a", "di", "per") && follows(i + 2) && isInfinitive(i + 2) && lower(i + 2) != "piacere" && !openedBySubordinate(i) && !(follows(i) && lower(i - 1) in setOf("ci", "c'"))) {
                note(i, i + 2, "volere, potere and dovere go straight to the infinitive, with nothing between: voglio mangiare.")
            }
        }
        // "devo alzarsi"
        if (hasLemma(i, MODALS) && isFinite(i) && lower(i + 1).endsWith("rsi") && isInfinitive(i + 1)) {
            val own = forms(i).flatMap { it.persons }.toSet()
            val pronoun = when (own) { setOf("io") -> "mi"; setOf("tu") -> "ti"; setOf("noi") -> "ci"; setOf("voi") -> "vi"; else -> null }
            if (pronoun != null) note(i, i + 1, "The pronoun goes with the person: ${lower(i)} ${lower(i + 1).removeSuffix("si")}$pronoun.", "verbi-riflessivi")
        }
        if (isGerund(i + 1) && hasLemma(i, setOf("piacere")) && isFinite(i)) note(i, i + 1, "“piacere” is followed by an infinitive: mi piace nuotare.")
        if (isGerund(i + 1) && lower(i) in setOf("sono", "sei", "siamo", "siete", "ero", "eri", "eravamo", "eravate", "erano") && !words[i + 1].capital) {
            note(i, i + 1, "For something in progress Italian uses “stare”, not “essere”: sto mangiando, stavo leggendo.")
        }
        // "ho deciso partire": after avere the participle is not the adjective.
        val verb = isVerbOnly(i) || follows(i) && hasLemma(i - 1, setOf("avere")) && forms(i).any { it.mood == "participio" }
        if (isInfinitive(i + 1) && verb) {
            val lemma = readings(i).first { it.isVerb }.lemma.lemma
            val plain = forms(i).any { it.finite || it.mood == "participio" || it.mood == "infinito" }
            when {
                !plain -> Unit
                lemma == "stare" && isFinite(i) -> note(i, i + 1, "For something in progress “stare” takes a gerundio: sto mangiando. For “about to” it is “sto per mangiare”.")
                // "provo piacere"
                lower(i + 1) == "piacere" -> Unit
                lemma in TAKES_A -> note(i, i + 1, "“$lemma” takes “a” before an infinitive: $lemma a ${words[i + 1].text}.")
                lemma in TAKES_DI -> note(i, i + 1, "“$lemma” takes “di” before an infinitive: $lemma di ${words[i + 1].text}.")
            }
        }
        if (follows(i + 2) && isInfinitive(i + 2) && verb) {
            val lemma = readings(i).first { it.isVerb }.lemma.lemma
            when {
                lower(i + 1) == "di" && lemma in ONLY_A -> note(i, i + 2, "“$lemma” takes “a” before an infinitive, not “di”: $lemma a ${words[i + 2].text}.")
                lower(i + 1) == "a" && lemma in ONLY_DI -> note(i, i + 2, "“$lemma” takes “di” before an infinitive, not “a”: $lemma di ${words[i + 2].text}.")
                lower(i + 1) in setOf("a", "di") && lemma == "piacere" && isFinite(i) -> note(i, i + 2, "“piacere” goes straight to the infinitive: mi piace ${words[i + 2].text}.")
            }
        }
        if (lower(i) in setOf("piacciono", "piacevano") && isInfinitive(i + 1)) {
            note(i, i + 1, "Before an infinitive “piacere” stays singular: mi piace ${words[i + 1].text}.")
        }
    }

    /** "Se vuoi vieni", "quando posso vado": the modal closes its own clause. */
    private fun openedBySubordinate(i: Int): Boolean {
        var k = i
        while (k > 0 && follows(k) && i - k < 6) {
            k--
            if (lower(k) in SUBORDINATE) return true
        }
        return false
    }

    // ---- prepositions

    private fun prepositions(i: Int) {
        val w = lower(i)
        if (!follows(i + 1)) return
        val simple = w in setOf("di", "a", "da", "per", "con", "in", "senza", "prima", "dopo")
        if (simple && !words[i + 1].capital) {
            if (isGerund(i + 1) && (w != "prima" || !follows(i))) note(i, i + 1, "A preposition is followed by an infinitive, not a gerundio: senza mangiare, dopo aver mangiato.")
            if (w in setOf("per", "di", "senza") && isFinite(i + 1) && everything(i + 1).let { all -> all.all { it.isVerb } && all.any { (it.lemma.freqRank ?: Int.MAX_VALUE) <= RARE } || all.any { it.isVerb && (it.lemma.freqRank ?: Int.MAX_VALUE) <= EVERYDAY } } && lower(i + 1) !in setOf("è", "sono", "torno") && (lower(i + 1) to lower(i + 2)) !in setOf("fai" to "da", "tira" to "e") && !(lower(i + 1) == "do" && lower(i + 2) in setOf("maggiore", "minore"))) {
                note(i, i + 1, "A preposition is followed by an infinitive: per mangiare, prima di uscire.")
            }
            if (w in setOf("di", "a", "da", "per", "con", "senza") && lower(i + 1) in setOf("io", "tu")) {
                note(i, i + 1, "After a preposition “io” and “tu” become “me” and “te”: $w ${if (lower(i + 1) == "io") "me" else "te"}.")
            }
        }
        // "vivo in Roma", "vado a Italia"
        if (w == "in" && lower(i + 1) in CITIES && follows(i) && (hasLemma(i - 1, PLACE_VERBS) || lower(i - 1) in setOf("casa", "qui"))) {
            note(i, i + 1, "Cities take “a”, not “in”: vado a Roma, vivo a Milano.")
        }
        if (w == "a" && lower(i + 1) in COUNTRIES && follows(i) && hasLemma(i - 1, PLACE_VERBS)) {
            note(i, i + 1, "Countries and regions take “in”, not “a”: vado in Italia, vivo in Toscana.")
        }
        if (w == "a" && follows(i) && words[i + 1].capital && lower(i + 1) !in CITIES && lower(i + 1) !in COUNTRIES && !isNounOnly(i - 1) && hasLemma(i - 1, DIRECT) && lower(i - 1) != "incontro" && !eachOther(i - 1)) {
            note(i - 1, i + 1, "“${words[i - 1].text}” takes the person directly, without “a”: ho chiamato Marco. (Telefonare does take it: ho telefonato a Marco.)")
        }
        if (w == "in" && words[i + 1].text.matches(YEAR)) note(i, i + 1, "A year takes the article: nel ${words[i + 1].text}.")
        if (w in setOf("su", "in") && lower(i + 1) in DAYS) note(i, i + 1, "Days of the week take no preposition: lunedì vado, or il lunedì for every Monday.")
        // "il ragazzo con che parlo"
        if (w in Rules.SIMPLE_PREPOSITIONS && lower(i + 1) == "che" && follows(i) && isNounOnly(i - 1) && follows(i - 1) && Rules.articleOf(lower(i - 2)) != null &&
            follows(i + 2) && (isFinite(i + 2) || lower(i + 2) in SUBJECTS)
        ) {
            note(i, i + 1, "After a preposition the relative is “cui”: la persona con cui parlo.", "pronomi-relativi")
        }
    }

    /** "ci siamo incontrati a Rimini", "si incontrano a Natale" */
    private fun eachOther(v: Int): Boolean = follows(v) && (lower(v - 1) in setOf("si", "ci", "vi") || hasLemma(v - 1, setOf("essere")))

    // ---- congiuntivo

    private fun congiuntivo(i: Int) {
        val afterVerb = lower(i) == "che" && follows(i) && (lower(i - 1) in OPINION || lower(i - 1) in setOf("importante", "possibile", "impossibile", "necessario", "probabile", "giusto", "strano", "meglio") && follows(i - 1) && lower(i - 2) in setOf("è", "era", "sarebbe"))
        val conjunction = lower(i) in setOf("sebbene", "benché", "affinché", "purché", "qualora", "nonostante", "malgrado") ||
            lower(i) == "che" && follows(i) && lower(i - 1) in setOf("prima", "senza", "patto", "condizione", "meno")
        // "gli ho detto prima che la soluzione è": prima belongs to the verb before it.
        if (lower(i) == "che" && lower(i - 1) == "prima" && follows(i - 1) && readings(i - 2).any { it.isVerb }) return
        // "è la prima che ho trovato"
        if (lower(i) == "che" && lower(i - 1) == "prima" && follows(i - 1) && lower(i - 2) == "la") return
        // "nonostante la pioggia", "nonostante tutto": before a noun it is a preposition, and the verb after it is another clause's.
        if (lower(i) in setOf("nonostante", "malgrado") && (lower(i + 1) in Rules.ARTICLES || lower(i + 1) in POINTING || lower(i + 1) in setOf("tutto", "tutta", "tutti", "tutte"))) return
        if (!afterVerb && !conjunction || follows(i) && lower(i - 1) == "ciò") return
        var v = i + 1
        var steps = 0
        while (follows(v) && steps < 7 && !(lower(v) == "se" && lower(v + 1) != "ne") && (lower(v) in SMALL || lower(v) in EVERYBODY || lower(v) in Rules.SIMPLE_PREPOSITIONS || lower(v) in Rules.JOINED || isAdjectiveOnly(v) || lower(v) in PLAIN_ADJECTIVES || lower(v) in SUBJECTS || lower(v) in Rules.ARTICLES || lower(v) in Rules.POSSESSIVES || isNounOnly(v) || words[v].capital)) {
            // A noun with its own "che" or "di" starts something longer than this rule can follow.
            v++
            steps++
        }
        // "prima che parti": straight after the conjunction only a verb can follow, even one that looks like a noun.
        val sure = lower(i) == "che" && conjunction && v == i + 1 && forms(v).any { it.finite }
        if (!follows(v) || !isVerbOnly(v) && !sure) return
        val all = forms(v)
        if (all.isEmpty() || all.any { it.mood != "imperativo" && it.mood != "indicativo" } || all.any { it.mood == "indicativo" && it.tense !in setOf("presente", "imperfetto") } || all.none { it.mood == "indicativo" }) return
        if (afterVerb && all.filter { it.mood == "indicativo" }.all { it.tense == "imperfetto" }) return
        note(if (afterVerb) i - 1 else i, v, if (conjunction) {
            "After “${if (lower(i) == "che") lower(i - 1) + " che" else lower(i)}” the verb is in the congiuntivo."
        } else {
            "After verbs of opinion, doubt, fear or hope, “che” is usually followed by the congiuntivo (sia, abbiano, faccia…)."
        })
    }

    // ---- set phrases English pushes the wrong way

    private fun habits(i: Int) {
        val w = lower(i)
        if (!follows(i + 1)) return
        val next = lower(i + 1)
        if (w in setOf("è", "era") && follows(i) && lower(i - 1) in setOf("c'", "ci") && next in PLURAL_WORDS && follows(i + 2) && !(follows(i - 1) && lower(i - 2) == "non")) {
            note(i - 1, i + 1, "More than one thing takes “ci sono”: ci sono due persone.", "ci-ne")
        }
        if (w in setOf("piaccio", "piaci") && (next in DEFINITE) && follows(i + 2) && !isFinite(i + 2)) {
            note(i, i + 1, "In Italian the thing pleases you: mi piace la pizza, mi piacciono i film.", "pronomi-diretti-indiretti")
        }
        if (w == "piace" && next in setOf("molto", "tanto", "anche", "tantissimo") && follows(i + 3) && lower(i + 2) in setOf("i", "gli", "le") && isNounOnly(i + 3)) {
            note(i, i + 3, "A plural thing liked takes “piacciono”: mi piacciono molto i film.", "pronomi-diretti-indiretti")
        }
        if (w == "c'" && next == "erano" && lower(i + 2) in setOf("molta", "tanta", "troppa", "poca") || w == "ci" && next == "sono" && lower(i + 2) in setOf("molta", "tanta", "troppa", "poca")) {
            note(i, i + 2, "One thing, or something you do not count, takes “c’è” or “c’era”: c’è molta gente.", "ci-ne")
        }
        if (w == "piace" && next in setOf("i", "gli", "le", "questi", "queste", "quei", "quegli", "quelle") && follows(i) && lower(i - 1) in setOf("mi", "ti", "gli", "le", "ci", "vi", "non") && follows(i + 2) && !isFinite(i + 2)) {
            note(i, i + 1, "A plural thing liked takes “piacciono”: mi piacciono i film.", "pronomi-diretti-indiretti")
        }
        if (hasLemma(i, setOf("essere")) && isFiniteOrSono(i) && !(follows(i) && lower(i - 1) in setOf("c'", "ci"))) {
            var n = i + 1
            while (follows(n) && lower(n) in setOf("molto", "molta", "tanto", "tanta", "così", "un", "po'")) n++
            if (follows(n) && lower(n) in STATES) note(i, n, "Italian has this rather than is it: ho ${lower(n)}.")
        }
        if (next in setOf("anni") && follows(i + 2) && lower(i + 2) in setOf("vecchio", "vecchia", "vecchi", "vecchie") && !(follows(i) && lower(i - 1) in setOf("di", "da"))) {
            note(i, i + 2, "Age is something you have in Italian: ho vent'anni.")
        }
        if (w in setOf("bisogno", "voglia", "paura") && follows(i) && hasLemma(i - 1, setOf("avere")) && (isInfinitive(i + 1) || next in setOf("un", "una", "uno", "un'"))) {
            note(i, i + 1, "“avere $w” needs “di”: ho $w di ${if (isInfinitive(i + 1)) words[i + 1].text else "un consiglio"}.")
        }
        if (w in WEAK_SINGULAR_POSSESSIVE && next in Rules.FAMILY && follows(i) && lower(i - 1) in DEFINITE && !(follows(i + 2) && (isAdjectiveOnly(i + 2) || lower(i + 2) == "più"))) {
            note(i - 1, i + 1, "One family member needs no article with the possessive: $w ${words[i + 1].text}.", "possessivi")
        }
        if (w in WEAK_POSSESSIVE && next in OWNED && (!follows(i) || lower(i - 1) == "è" && lower(i - 2) == "dov'" || lower(i - 1) in setOf("con", "di", "per", "in", "a", "da", "e", "ma")) && !words[i + 1].capital) {
            val fits = agreements(i + 1).firstOrNull { it.fits(POINTING.getValue(w)) } ?: return
            note(i, i + 1, "A possessive keeps the article: ${article(w, fits.feminine == true, fits.plural == true, indefinite = false)} $w ${words[i + 1].text}.", "possessivi")
        }
        if (hasLemma(i, setOf("aspettare", "cercare")) && next == "per" && !(follows(i) && lower(i - 1) in SMALL && lower(i - 1) != "non") && follows(i + 2) && (lower(i + 2) in Rules.ARTICLES || lower(i + 2) in TONIC) && !PRONOUN_END.containsMatchIn(w) && (i + 3..i + 5).none { lower(it) in TIMES || lower(it) in DURATIONS } && (lower(i) != "aspetto" || startsClause(i))) {
            note(i, i + 1, "“aspettare” and “cercare” take their object directly, without “per”: aspetto il treno, cerco una casa.", "usi-preposizioni")
        }
        if (hasLemma(i, setOf("ascoltare")) && next in setOf("a", "al", "alla", "alle", "ai", "allo") && follows(i + 2) && lower(i + 2) in setOf("musica", "canzone", "canzoni", "podcast", "professore", "insegnante", "amici", "me", "lui", "lei")) {
            note(i, i + 2, "“ascoltare” takes its object directly, without “a”: ascolto la musica.", "usi-preposizioni")
        }
        if (hasLemma(i, setOf("giocare")) && next in DEFINITE && follows(i + 2) && lower(i + 2) in setOf("calcio", "tennis", "pallavolo", "pallacanestro", "basket", "carte", "scacchi", "golf", "rugby")) {
            note(i, i + 2, "You play “a” something: gioco a calcio, giochiamo a carte.")
        }
        if (w == "dopo" && isInfinitive(i + 1) && !next.startsWith("aver") && !next.startsWith("esser")) {
            note(i, i + 1, "“dopo” takes the past infinitive: dopo aver mangiato, dopo essere arrivato.", "modi-indefiniti")
        }
        if (w == "se" && !follows(i) && (next !in setOf("ne", "lo", "la", "li", "le", "l'") || isNounOnly(i + 2))) {
            var v = i + 1
            while (follows(v) && v < i + 5 && (lower(v) in SMALL || lower(v) in SUBJECTS || lower(v) in Rules.ARTICLES || isNounOnly(v) || lower(v - 1) in Rules.ARTICLES && readings(v).any { it.isNoun } || words[v].capital)) v++
            if (follows(v) && isVerbOnly(v) && forms(v).let { f -> f.isNotEmpty() && f.all { it.mood == "condizionale" } }) {
                note(i, v, "After “se” the condizionale is not used. Try the imperfetto or trapassato congiuntivo (se fossi, se avessi avuto).", "periodo-ipotetico")
            }
        }
        if (hasLemma(i, setOf("fare")) && next in setOf("una", "la") && lower(i + 2) == "decisione") note(i, i + 2, "You take a decision in Italian: prendere una decisione.")
        if (hasLemma(i, setOf("chiedere")) && next in setOf("una", "delle") && lower(i + 2) in setOf("domanda", "domande")) note(i, i + 2, "Questions are made in Italian: fare una domanda.")
        if (hasLemma(i, setOf("prendere")) && next in setOf("una", "delle") && lower(i + 2) in setOf("foto", "fotografia", "fotografie")) note(i, i + 2, "Photos are made in Italian: fare una foto.")
        if (hasLemma(i, setOf("fare")) && next == "senso") note(i, i + 1, "Something has sense in Italian: ha senso, non ha senso.")
        if (w in setOf("molto", "più", "troppo") && ISSIMO.matches(next)) note(i, i + 1, "“${words[i + 1].text}” already means “very”: no “$w” before it.")
        if (w in setOf("importante", "facile", "difficile", "possibile", "impossibile", "necessario", "bello", "utile", "interessante") && next == "di" && follows(i + 2) && isInfinitive(i + 2) && follows(i) && lower(i - 1) in setOf("è", "era", "sarebbe", "sarà", "molto", "più")) {
            note(i, i + 2, "With “è $w” the infinitive follows directly: è $w ${words[i + 2].text}.")
        }
        if (w in setOf("più", "meno") && follows(i + 2) && next != "che" && isAdjectiveOnly(i + 1) && lower(i + 2) == "che" && follows(i + 3) && lower(i + 3) in setOf("me", "te") && !follows(i + 4)) {
            note(i, i + 3, "Comparing two people or things takes “di”: più alto di me.", "comparativi-superlativi")
        }
        if (w == "alle" && next == "una" && !follows(i + 2)) note(i, i + 1, "One o’clock is singular: all’una.")
        if (w in setOf("è", "era") && next == "le" && follows(i + 2) && lower(i + 2) in Rules.HOURS && (!follows(i + 3) || w == "era" && lower(i + 3) in setOf("e", "di", "del", "in", "quando"))) note(i, i + 2, "From two o’clock on the hours are plural: ${if (w == "era") "erano" else "sono"} le ${lower(i + 2)}.")
    }

    // ---- pronouns: their form and their place

    private fun pronouns(i: Int) {
        val w = lower(i)
        if (!follows(i + 1)) return
        val next = lower(i + 1)
        if (next in setOf("lo", "la", "li", "le", "ne") && follows(i + 2) && (readings(i + 2).any { it.isVerb }) && !words[i + 1].capital) {
            Rules.BEFORE_LO[w]?.let { note(i, i + 1, "Before lo, la, li, le and ne the pronoun changes: $it $next.", "pronomi-combinati") }
            if (w == "gli") note(i, i + 1, "“gli” and “$next” become one word: glie$next.", "pronomi-combinati")
        }
        if (w == "si" && next == "si") note(i, i + 1, "Two “si” in a row become “ci si”: ci si riposa.", "si-impersonale")
        // "voglio la comprare", "sto mi preparando"
        if (next in OBJECTS && follows(i + 2) && isFinite(i) && !words[i + 2].capital) {
            if (hasLemma(i, MODALS) && isInfinitive(i + 2)) note(i, i + 2, "The pronoun goes before the first verb or on the end of the infinitive: la voglio comprare, voglio comprarla.")
            if (hasLemma(i, setOf("stare")) && isGerund(i + 2)) note(i, i + 2, "The pronoun goes before “stare” or on the end of the gerundio: mi sto preparando, sto preparandomi.")
        }
        // "non preoccupati"
        if (w == "non" && !follows(i) && !follows(i + 2) && next in TOLD_TU) {
            note(i, i + 1, "“Don’t” to a tu is non + infinitive: non ${next.dropLast(2)}rti.", "imperativo")
        }
    }

    // ---- niente, mai and nessuno need non

    private fun negation(i: Int) {
        if (follows(i) && !(lower(i - 1) in SUBJECTS && !follows(i - 1))) return
        if (!isFinite(i) && lower(i) != "sono" || lower(i) in setOf("fa", "dici", "spero", "credo", "penso") || forms(i).any { it.mood == "congiuntivo" && it.tense != "presente" } || forms(i).all { it.mood == "congiuntivo" }) return
        var n = i + 1
        if (follows(n) && forms(n).any { it.mood == "participio" } && (isVerbOnly(n) || hasLemma(i, setOf("avere")))) n++
        if (!follows(n) || lower(n) !in setOf("mai", "niente", "nulla", "nessuno")) return
        // "nessuno, che io sappia, ha mai detto"
        if (NOBODY.containsMatchIn(text.substring(0, words[i].start).substringAfterLast('.'))) return
        val rest = text.substring(words[n].end)
        if (rest.firstOrNull { it in ".!?\n" } == '?') return
        note(i, n, "After the verb “${lower(n)}” needs “non” before it: non vado mai, non ho niente.")
    }

    // ---- words and constructions English suggests

    private fun nearMisses(i: Int) {
        val w = lower(i)
        if (!follows(i + 1)) return
        val next = lower(i + 1)
        val said = startsClause(i) || lower(i - 1) in SUBJECTS || lower(i - 1) == "non" || follows(i) && hasLemma(i - 1, setOf("avere", "volere", "dovere", "potere"))
        val mine = forms(i).none { "lui/lei" in it.persons || "loro" in it.persons } && (forms(i).none { it.mood == "participio" } || follows(i) && lower(i - 1) in setOf("ho", "hai", "abbiamo", "avete"))
        if (hasLemma(i, setOf("telefonare")) && said && mine && (words[i + 1].capital || next in WEAK_POSSESSIVE) && lower(i + 1) !in EITHER_GENDER) note(i, i + 1, "You telephone “to” someone: telefono a ${words[i + 1].text}.", "usi-preposizioni")
        if (hasLemma(i, setOf("aiutare")) && said && next == "a" && follows(i + 2) && (words[i + 2].capital || lower(i + 2) in WEAK_POSSESSIVE || lower(i + 2) in TONIC)) note(i, i + 2, "“aiutare” takes the person directly: aiuto ${if (lower(i + 2) in WEAK_POSSESSIVE) "mia madre" else words[i + 2].text}.")
        if (hasLemma(i, setOf("andare")) && next in setOf("al", "alla", "allo", "all'") && follows(i + 2) && lower(i + 2) in PEOPLE_VISITED) note(i, i + 2, "Going to a person takes “da”: vado dal medico.", "usi-preposizioni")
        if (hasLemma(i, setOf("andare")) && next == "a" && follows(i + 3) && lower(i + 2) in WEAK_POSSESSIVE && lower(i + 3) in Rules.FAMILY) note(i, i + 3, "Going to a person takes “da”: vado da mia nonna.", "usi-preposizioni")
        if (hasLemma(i, setOf("dipendere")) && isVerbOnly(i) && next in setOf("su", "sul", "sulla", "sui", "sulle", "di", "in", "del", "dello", "della") && !(next == "in" && lower(i + 2) in IN_PART)) note(i, i + 1, "“dipendere” takes “da”: dipende da te, dipende dal tempo.", "usi-preposizioni")
        if (hasLemma(i, setOf("giocare"))) {
            if (next in SPORTS) note(i, i + 1, "You play “a” something: gioco a ${words[i + 1].text}.")
            if (next in DEFINITE && follows(i + 2) && lower(i + 2) in INSTRUMENTS) note(i, i + 2, "An instrument is played with “suonare”: suono la chitarra.")
        }
        if ((w in MEASURES && lower(i + 1) != "mezza" || w == "po'" && next in STAPLES) && follows(i) && isNounOnly(i + 1) && !words[i + 1].capital) note(i, i + 1, "A quantity takes “di” before what it measures: $w di ${words[i + 1].text}.")
        if (w == "più" && next == "bene" && lower(i + 2) == "di" && follows(i + 2)) note(i, i + 1, "“più bene” is one word: meglio.", "comparativi-superlativi")
        if (w in setOf("oggi", "ieri", "fuori", "domani") && next in setOf("è", "era", "sarà") && follows(i + 2)) {
            val state = if (lower(i + 2) == "molto") i + 3 else i + 2
            if (lower(state) in setOf("caldo", "freddo") && !follows(state + 1)) note(i + 1, state, "For the weather Italian uses “fare”: oggi fa ${lower(state)}.")
        }
        if (w in setOf("sono", "sei", "siamo", "siete") && next == "tardi" && startsClause(i)) note(i, i + 1, "A person who is late is “in ritardo”: sono in ritardo.")
        if (w == "sono" && startsClause(i) && follows(i + 2) && lower(i + 2) == "anni" && (words[i + 1].number || next.endsWith("nt'")) && !follows(i + 3)) note(i, i + 2, "For your age use “avere”: ho ${words[i + 1].text}${if (words[i + 1].number) " " else ""}anni.")
        if (hasLemma(i, setOf("pagare")) && next == "attenzione") note(i, i + 1, "You make attention in Italian: fai attenzione.")
        if (hasLemma(i, setOf("spendere")) && (isVerbOnly(i) || follows(i) && hasLemma(i - 1, setOf("avere"))) && next !in setOf("al", "ogni", "questo", "questa", "in", "a", "alla", "per") && follows(i + 2) && lower(i + 2) in SPENT_TIME) note(i, i + 2, "Time is passed, not spent: ho passato una settimana a Roma.")
        if (hasLemma(i, setOf("avere")) && next == "un" && lower(i + 2) == "buon" && lower(i + 3) == "tempo") note(i, i + 3, "To have a good time is “divertirsi”: mi sono divertito, divertitevi.")
        if (w in setOf("usavo", "usavi", "usava", "usavamo", "usavano") && isInfinitive(i + 1)) note(i, i + 1, "“Used to” is the imperfetto by itself: giocavo a tennis.", "imperfetto")
        if (w in setOf("ho", "hai", "abbiamo") && next in setOf("alzato", "svegliato", "addormentato") && lower(i + 2) in setOf("presto", "tardi", "alle")) note(i, i + 2, "To get up and to wake up are reflexive: mi sono alzato presto.", "verbi-riflessivi")
        if (w in setOf("finito", "terminato", "concluso") && !follows(i) && next in setOf("la", "le", "i", "gli") && isNounOnly(i + 2)) {
            val end = when (next) { "la" -> "a"; "le" -> "e"; else -> "i" }
            note(i, i + 2, "Here the participle agrees with what is finished: ${w.dropLast(1)}$end $next ${words[i + 2].text}.")
        }
        if (w == "loro" && !follows(i) && !next.endsWith("'") && next !in NOT_COUNTED && isNounOnly(i + 1) && !words[i + 1].capital && follows(i + 2) && isFinite(i + 2)) note(i, i + 1, "“loro” keeps the article: la loro casa, i loro amici.", "possessivi")
        if (w == "si" && isFinite(i + 1) && follows(i + 2) && !words[i + 2].capital && isNounOnly(i + 2) && lower(i + 1) in SOLD && agreements(i + 2).let { a -> a.isNotEmpty() && a.all { it.plural == true } }) {
            note(i, i + 2, "With “si” the verb agrees with the thing: si vendono biglietti.", "si-impersonale")
        }
    }

    // ---- the word a verb or an adjective calls for

    private fun governs(i: Int) {
        val w = lower(i)
        if (!follows(i + 1)) return
        val next = lower(i + 1)
        val afterHave = follows(i) && hasLemma(i - 1, setOf("avere"))
        val participle = afterHave && forms(i).any { it.mood == "participio" }
        // "ho deciso a cambiare", "ho provato di chiamarti", "ho dimenticato comprare"
        if (participle && next == "a" && follows(i + 2) && isInfinitive(i + 2) && hasLemma(i, setOf("decidere", "dimenticare", "scegliere"))) {
            note(i, i + 2, "“${readings(i).first { it.isVerb }.lemma.lemma}” takes “di” before an infinitive, not “a”: $w di ${words[i + 2].text}.", "usi-preposizioni")
        }
        if (participle && next == "di" && follows(i + 2) && isInfinitive(i + 2) && hasLemma(i, setOf("provare"))) {
            note(i, i + 2, "“provare” takes “a” before an infinitive, not “di”: $w a ${words[i + 2].text}.", "usi-preposizioni")
        }
        if (participle && isInfinitive(i + 1) && hasLemma(i, setOf("dimenticare", "scegliere"))) {
            note(i, i + 1, "“${readings(i).first { it.isVerb }.lemma.lemma}” takes “di” before an infinitive: $w di ${words[i + 1].text}.", "usi-preposizioni")
        }
        // "ho visitato a mia zia", "ho incontrato con un amico", "ho sposato con Anna"
        if (participle && next == "a" && follows(i + 2) && (lower(i + 2) in WEAK_POSSESSIVE && lower(i + 3) in Rules.FAMILY || lower(i + 2) in TONIC) && hasLemma(i, DIRECT + setOf("visitare", "conoscere", "invitare"))) {
            note(i, i + 2, "“$w” takes the person directly, without “a”: ho $w mia zia.", "usi-preposizioni")
        }
        if (participle && !(follows(i - 1) && lower(i - 2) in SMALL && lower(i - 2) != "non") && next == "con" && follows(i + 2) && hasLemma(i, setOf("incontrare", "sposare")) && (words[i + 2].capital || lower(i + 2) in setOf("un", "una", "il", "la") + WEAK_POSSESSIVE)) {
            note(i, i + 1, "“$w” takes the person directly, without “con”: ho $w ${words[i + 2].text}${if (words[i + 2].capital) "" else "…"}.", "usi-preposizioni")
        }
        if (w in setOf("contento", "contenta", "contenti", "contente", "soddisfatto", "soddisfatta") && follows(i) && (isFiniteOrSono(i - 1) || lower(i - 1) in DEGREE) && next == "con" && follows(i + 2) && (lower(i + 2) in DEFINITE || lower(i + 2) in setOf("questo", "questa") + WEAK_POSSESSIVE)) {
            note(i, i + 1, "“$w” takes “di”: contento del risultato.", "usi-preposizioni")
        }
        // "il ragazzo che ho parlato con è simpatico"
        if (w == "con" && follows(i) && next in setOf("è", "era", "ha", "aveva", "sono", "erano")) {
            note(i, i + 1, "A preposition cannot be left at the end: put it before “cui” (il ragazzo con cui ho parlato).", "pronomi-relativi")
        }
        if (w == "a" && next == "stati" && lower(i + 2) == "uniti") note(i, i + 2, "This country is plural and takes its article: negli Stati Uniti.", "usi-preposizioni")
        // "nel 12 marzo", "il uno giugno"
        if (follows(i + 2) && lower(i + 2) in MONTHS && (words[i + 1].number || next in SMALL_NUMBERS + "uno")) {
            if (w in setOf("nel", "in", "sul", "su") && !words[i + 1].text.matches(YEAR)) note(i, i + 2, "A date takes only the article: il ${words[i + 1].text} ${words[i + 2].text}.", "usi-preposizioni")
            if (w == "il" && next == "uno") note(i, i + 2, "The first of the month is “il primo”: il primo ${words[i + 2].text}.")
        }
        if (w == "nessuno" && next == "non" && !follows(i) && follows(i + 2) && (isFinite(i + 2) || lower(i + 2) in SMALL)) {
            note(i, i + 1, "When “nessuno” comes first, the verb needs no “non”: nessuno è venuto.")
        }
        // "se avessi soldi, comprerò", but "se dovesse piovere, resteremo a casa" is good Italian.
        if (w == "se" && !follows(i) && !spoken) {
            var v = i + 1
            while (follows(v) && v < i + 5 && (lower(v) in SMALL || lower(v) in SUBJECTS)) v++
            if (follows(v) && !hasLemma(v, setOf("dovere")) && forms(v).let { f -> f.isNotEmpty() && f.all { it.mood == "congiuntivo" && it.tense == "imperfetto" } }) {
                var c = v + 1
                while (follows(c)) c++
                if (c <= words.lastIndex && text.substring(words[c - 1].end, words[c].start).trim() == ",") {
                    while (follows(c + 1) && (lower(c) in SMALL || lower(c) in SUBJECTS)) c++
                    if (isVerbOnly(c) && forms(c).let { f -> f.isNotEmpty() && f.all { it.mood == "indicativo" && it.tense.startsWith("futuro") } }) {
                        note(c, c, "After “se” with the congiuntivo imperfetto the other verb is in the condizionale: se avessi tempo, verrei.", "periodo-ipotetico")
                    }
                }
            }
        }
    }

    /** "mi manca i miei amici", "non c'è molti turisti", "ci abbiamo divertito", "tutti le persone". */
    private fun agreesWithWhatFollows(i: Int) {
        val w = lower(i)
        if (!follows(i + 1)) return
        val next = lower(i + 1)
        if (w in setOf("manca", "serve", "mancava", "serviva") && follows(i) && lower(i - 1) in setOf("mi", "ti", "gli", "le", "ci", "vi")) {
            val many = next in setOf("i", "gli", "le") && follows(i + 2) && !isFinite(i + 2) || next in PLURAL_WORDS && follows(i + 2) && isNounOnly(i + 2)
            if (many) note(i - 1, i + 1, "The verb agrees with the thing, and this one is plural: ${lower(i - 1)} ${if (w.endsWith("va")) w + "no" else if (w == "manca") "mancano" else "servono"}.", "pronomi-diretti-indiretti")
        }
        if (w in setOf("è", "era") && lower(i - 1) == "c'" && follows(i - 1) && lower(i - 2) == "non" && next in setOf("molti", "molte", "tanti", "tante") && follows(i + 2) && isNounOnly(i + 2)) {
            note(i - 1, i + 2, "More than one thing takes “ci sono”: non ci sono $next ${words[i + 2].text}.", "ci-ne")
        }
        if (w in setOf("abbiamo", "avete") && follows(i) && lower(i - 1) == (if (w == "abbiamo") "ci" else "vi") && hasLemma(i + 1, REFLEXIVE_ONLY) && forms(i + 1).any { it.mood == "participio" }) {
            note(i - 1, i + 1, "A reflexive verb takes “essere” in compound tenses: ci siamo divertiti.", "verbi-riflessivi")
        }
        // "tutti le persone", "tutte i giorni"
        if (w in setOf("tutti", "tutte") && follows(i + 2) && isNounOnly(i + 2) && !words[i + 2].capital) {
            if (w == "tutti" && next == "le" || w == "tutte" && next in setOf("i", "gli")) {
                note(i, i + 2, "“$w” agrees with the noun too: ${if (next == "le") "tutte" else "tutti"} $next ${words[i + 2].text}.", "aggettivi")
            }
        }
        if (w in setOf("alcuni", "alcune") && (isNounOnly(i + 1) || next == "volte") && !words[i + 1].capital && lower(i + 1) !in EITHER_GENDER) {
            val noun = agreements(i + 1)
            if (noun.isNotEmpty() && noun.filter { next != "volte" || it.feminine != false }.all { it.plural == true && it.feminine != null && it.feminine != (w == "alcune") }) note(i, i + 1, "“$w” agrees with its noun, and “${words[i + 1].text}” is ${noun.first().english}.", "aggettivi")
        }
        // "mia madre e mio padre lavora"
        if (!follows(i) && w in WEAK_SINGULAR_POSSESSIVE && next in Rules.FAMILY && lower(i + 2) == "e" && lower(i + 3) in WEAK_SINGULAR_POSSESSIVE && lower(i + 4) in Rules.FAMILY && (i + 2..i + 5).all(::follows) && isFinite(i + 5)) {
            val all = forms(i + 5)
            if (all.none { it.persons.isEmpty() || "loro" in it.persons } && all.any { "lui/lei" in it.persons }) note(i, i + 5, "Two people together take the loro form of the verb.", "presente")
        }
        // "le mie informazioni è"
        if (startsSentence(i) && w in setOf("i", "gli", "le") && next in Rules.POSSESSIVES && isNounOnly(i + 2) && lower(i + 3) in setOf("è", "era") && follows(i + 2) && follows(i + 3) && agreements(i + 2).let { a -> a.isNotEmpty() && a.all { it.plural == true } }) {
            note(i, i + 3, "“${words[i + 2].text}” is plural, so the verb is plural too: ${if (lower(i + 3) == "è") "sono" else "erano"}.", "presente")
        }
    }

    private fun isFiniteOrSono(i: Int) = lower(i) in setOf("sono", "è", "ero", "era", "sei", "siamo", "siete", "erano", "eravamo")

    private companion object {
        val WORD = Regex("\\p{L}+['’]?|\\d+")
        /** Readings of words rarer than this only count when there is no commoner one. */
        const val RARE = 12_000
        const val EVERYDAY = 300
        const val COMMON = 3_000
        const val OBSCURE = 20_000
        val YEAR = Regex("(?:19|20)\\d\\d")
        val ISSIMO = Regex("\\p{L}{3,}issim[oaie]")
        val PEOPLE = Regex("(?:ista|lota|iatra|cida)$")
        val JOINING = setOf("di", "a", "da", "in", "su")
        val DEFINITE = setOf("il", "lo", "la", "l'", "i", "gli", "le")
        /** Articles that are also object pronouns. */
        val ALSO_PRONOUNS = setOf("lo", "la", "l'", "gli", "le")
        /** Words whose article is unsettled in good Italian. */
        val LOOSE_START = setOf("pneumatico", "pneumatici", "whisky", "yogurt", "suocero", "würstel", "iato", "jolly", "iodio", "chef", "champagne", "chalet", "chic", "champignon", "jodel", "tsunami", "dì", "judo", "tzatziki", "effe", "elle", "emme", "enne", "erre", "esse")
        /** "altro" with its article. */
        val OTHER = mapOf(
            ("un" to "altra") to "un’altra", ("un'" to "altro") to "un altro", ("uno" to "altro") to "un altro", ("il" to "altro") to "l’altro", ("lo" to "altro") to "l’altro",
            ("la" to "altra") to "l’altra", ("i" to "altri") to "gli altri", ("un" to "altre") to "altre", ("un" to "altri") to "altri",
        )
        /** Possessives and demonstratives with what they agree with. */
        val POINTING: Map<String, Agreement> = buildMap {
            fun four(m: String, f: String, mm: String, ff: String) {
                put(m, Agreement(false, false)); put(f, Agreement(true, false)); put(mm, Agreement(false, true)); put(ff, Agreement(true, true))
            }
            four("mio", "mia", "miei", "mie"); four("tuo", "tua", "tuoi", "tue"); four("suo", "sua", "suoi", "sue")
            four("nostro", "nostra", "nostri", "nostre"); four("vostro", "vostra", "vostri", "vostre")
            four("questo", "questa", "questi", "queste"); four("quel", "quella", "quei", "quelle"); put("quegli", Agreement(false, true))
        }
        /** Two nouns in one spelling, or people of either gender. */
        val EITHER_GENDER = setOf(
            "numero", "pro", "via", "fronte", "fine", "capitale", "radio", "metro", "chat", "manager", "leader", "ex", "forte", "forti", "eco", "macro", "micro", "post", "vite", "assi", "asse", "emoticon", "cheesecake", "caricabatterie",
            "boss", "partner", "designer", "influencer", "blogger", "tutor", "coach", "chef", "guida", "specie", "guardia", "spia", "medico", "ministro", "sindaco", "presidente", "soprano", "vigile", "email", "mail", "rosa", "viola", "pirla",
            "media", "meme", "mango", "passatempo", "battistrada", "lavastoviglie", "lavapiatti", "zip", "console", "testimonial", "granata", "fucsia", "martini", "vodka",
            "testimone", "preside", "rock", "serial", "carcere", "carceri", "fronti", "noce", "moto", "tempura", "portafogli", "file", "viscere", "copilota",
        )
        /** "la babysitter", "il partner": people named in English. */
        val AGENT = Regex("(?:er|star)$")
        /** Nouns that are adverbs next to "questo", "mio" or "tanto". */
        val NOT_COUNTED = setOf("ora", "mica", "volta", "cosa")
        /** Nouns that open a sentence as its time, not its subject. */
        val WHEN = setOf("mattina", "sera", "notte", "giorno", "pomeriggio", "settimana", "mese", "anno", "estate", "inverno", "volta", "weekend")
        /** Adjectives that also stand by themselves: "la sera spesso", "la trattoria vicino alla stazione". */
        val ALSO_ADVERBS = setOf("vicino", "lontano", "proprio", "spesso", "solo", "tutto", "molto", "poco", "tanto", "troppo", "piano", "forte", "dritto", "diritto", "certo", "chiaro", "giusto", "secondo", "salvo", "compreso", "escluso", "fisso", "veloce", "sicuro", "lungo", "quanto")
        /** These start something new after a noun: "chiedere a una donna quanti anni ha". */
        val NEW_PHRASE = setOf("quanti", "quante", "quanta", "quale", "quali", "alcuni", "alcune", "molti", "molte", "altri", "altre")
        /** Participles and adjectives that are just as much a noun: "gli alberi sono piante", "queste parole sono sinonimi". */
        val ALSO_THINGS = setOf("morte", "pianta", "piante", "coperta", "coperte", "sinonimo", "sinonimi", "contrario", "contrari")
        /** Two words that name one thing. */
        val COMPOUNDS = setOf(
            "parco" to "divertimenti", "parco" to "giochi", "parco" to "macchine", "buono" to "sconto", "buoni" to "sconto", "buono" to "pasto", "buoni" to "pasto", "buoni" to "regalo", "buoni" to "benzina", "basso" to "tuba", "maschio" to "alfa",
        )
        val COMPASS = setOf("nord", "sud", "est", "ovest")
        /** Whom one talks to, at the end of a sentence. */
        val CALLED = setOf("mamma", "papà", "signora", "signore", "signorina", "ragazzi", "ragazze", "amici", "amore", "nonna", "nonno")
        val GIVEN_TO = setOf("mi", "ti", "ci", "vi", "gli", "le", "si", "me", "te", "ce", "ve", "non")
        val ONE_PERSON = setOf("io", "tu", "lui/lei")
        /** The pronoun that takes up a person named first: "lui lo stimo", "loro li conosco". */
        val ABOUT = mapOf("lui" to setOf("lo", "l'"), "lei" to setOf("la", "l'"), "loro" to setOf("li", "le"))
        /** "cercarle per te", "aspettarmi per il caffè" */
        val PRONOUN_END = Regex("r(?:mi|ti|ci|vi|lo|la|li|le|si)$")
        val NOBODY = Regex("(?<!\\p{L})(?:nessuno|niente|nulla|né|non)(?!\\p{L})", RegexOption.IGNORE_CASE)
        /** "dipende in gran parte dal tempo" */
        val IN_PART = setOf("gran", "grande", "parte", "buona", "larga", "ultima", "tutto", "primo", "modo", "misura", "qualche", "questo", "questi", "molti")
        val OPENERS = setOf("che", "ma", "perché", "quando", "mentre", "invece", "infatti", "però", "poi", "anche", "ieri", "oggi", "domani", "così", "quindi", "allora", "dove", "qui", "qua")
        val COLOURS_FIXED = setOf("rosa", "viola", "blu", "beige", "marrone", "arancione", "bordeaux", "lilla")
        val SHADES = setOf("scuro", "chiaro", "acceso", "vivo", "pallido", "platino", "cenere", "pastello", "bottiglia", "mattone", "fuoco", "elettrico")
        val IS = setOf("è", "era", "sono", "erano")
        val DEGREE = setOf("molto", "troppo", "così", "più", "meno", "tanto", "poco", "sempre", "davvero", "veramente", "abbastanza", "proprio")
        val AFTER_ADJECTIVE = setOf("e", "ma", "perché", "però", "come", "per")
        val TIMES = setOf("giorni", "sere", "mattine", "settimane", "mesi", "anni", "notti", "domeniche", "sabati", "estati", "inverni")
        val DURATIONS = setOf("sacco", "ora", "ore", "minuto", "minuti", "giorno", "anno", "settimana", "mese", "po'", "attimo", "momento", "volta", "mezz'", "mezza", "notte", "mattina", "vita", "secolo", "quarto")
        val SUBJECTS = setOf("io", "tu", "lui", "lei", "noi", "voi", "loro")
        val TONIC = setOf("me", "te", "lui", "lei", "noi", "voi", "loro")
        val SMALL = setOf("non", "mi", "ti", "ci", "vi", "si", "lo", "la", "li", "le", "gli", "ne", "l'", "m'", "t'", "c'", "s'", "v'", "me", "te", "ce", "ve", "se", "glielo", "gliela", "gliene")
        val ALWAYS_ESSERE = setOf(
            "andare", "venire", "stare", "essere", "uscire", "arrivare", "partire", "tornare", "ritornare", "rimanere", "restare", "nascere", "morire", "cadere",
            "entrare", "diventare", "riuscire", "piacere", "sembrare", "succedere", "accadere", "scappare", "fuggire", "giungere", "sparire", "scomparire", "apparire", "costare", "bastare", "esistere",
        )
        val ALWAYS_AVERE = setOf("dormire", "camminare", "viaggiare", "nuotare", "ballare", "lavorare", "telefonare", "ridere", "piangere", "cenare", "pranzare", "passeggiare", "litigare", "parlare", "mangiare", "studiare", "giocare", "guidare")
        val ESSERE_FOR = mapOf(
            "ho" to "sono", "hai" to "sei", "ha" to "è", "abbiamo" to "siamo", "avete" to "siete", "hanno" to "sono",
            "avevo" to "ero", "avevi" to "eri", "aveva" to "era", "avevamo" to "eravamo", "avevano" to "erano",
        )
        val AVERE_FOR = mapOf("sono" to "ho", "sei" to "hai", "siamo" to "abbiamo", "siete" to "avete")
        val REFLEXIVE_HAVE = setOf("mi" to "ho", "ti" to "hai", "mi" to "avevo", "ti" to "avevi")
        val COLLECTIVE = setOf("gente", "famiglia", "polizia", "classe", "squadra")
        val IMPERSONAL = setOf("piace", "sembra", "pare", "basta", "serve", "va", "bisogna", "conviene", "c'è")
        val MODALS = setOf("volere", "potere", "dovere")
        val SUBORDINATE = setOf("se", "quando", "come", "dove", "che", "chi", "quello", "quanto", "appena", "finché", "cui", "mentre", "perché", "quel")
        val TAKES_A = setOf("cominciare", "iniziare", "continuare", "riuscire", "imparare", "andare", "venire", "provare")
        val TAKES_DI = setOf("finire", "smettere", "cercare", "decidere", "sperare", "tentare", "promettere", "rifiutare")
        val ONLY_A = setOf("cominciare", "iniziare", "continuare", "riuscire", "imparare")
        val ONLY_DI = setOf("smettere", "cercare", "sperare", "tentare", "promettere", "evitare")
        val PLACE_VERBS = setOf("andare", "vivere", "abitare", "essere", "stare", "lavorare", "studiare", "restare", "rimanere", "arrivare", "venire", "tornare", "trasferire", "trasferirsi", "nascere", "crescere")
        val CITIES = setOf(
            "roma", "milano", "napoli", "torino", "firenze", "venezia", "bologna", "genova", "palermo", "perugia", "siena", "pisa", "verona", "bari", "catania", "lecce", "trieste", "padova", "parma",
            "parigi", "londra", "madrid", "berlino", "vienna", "dublino", "amsterdam", "barcellona", "lisbona", "atene", "praga", "bruxelles", "monaco", "zurigo", "ginevra", "tokyo", "boston", "chicago", "toronto",
        )
        val COUNTRIES = setOf(
            "italia", "francia", "spagna", "germania", "inghilterra", "irlanda", "scozia", "america", "grecia", "svizzera", "austria", "olanda", "portogallo", "giappone", "cina", "india", "australia", "europa",
            "sicilia", "sardegna", "toscana", "umbria", "puglia", "calabria", "liguria", "lombardia", "piemonte", "veneto",
        )
        /** Common adjectives that can also be nouns. */
        val PLAIN_ADJECTIVES = setOf("nuovo", "nuova", "nuovi", "nuove", "vecchio", "vecchia", "grosso", "grossa", "grossi", "grosse", "piccolo", "piccola", "brutto", "brutta", "bella", "buona", "buono", "vero", "vera", "giovane")
        val BEEN = setOf("stato", "stata", "stati", "state")
        /** Commands to a tu with "ti" on the end, which are not used after "non". */
        val TOLD_TU = setOf("preoccupati", "arrabbiati", "dimenticati", "scordati", "fermati", "alzati", "agitati", "spaventati", "fidati", "lamentati", "avvicinati", "addormentati", "svegliati", "scusati", "innamorati", "stancati", "allontanati")
        val OBJECTS = setOf("mi", "ti", "ci", "vi", "lo", "la", "li", "le", "gli", "ne", "si")
        val PEOPLE_VISITED = setOf("medico", "dottore", "dottoressa", "dentista", "parrucchiere", "parrucchiera", "barbiere", "avvocato", "veterinario", "nonno", "nonna", "zio", "zia")
        val SPORTS = setOf("calcio", "tennis", "pallavolo", "pallacanestro", "basket", "golf", "rugby", "scacchi")
        val INSTRUMENTS = setOf("chitarra", "pianoforte", "piano", "violino", "batteria", "flauto", "sassofono", "tromba", "basso", "violoncello")
        val MEASURES = setOf("chilo", "chili", "etto", "etti", "litro", "litri", "bottiglia", "bottiglie", "paio", "tazza", "pezzo", "fetta")
        val STAPLES = setOf("pane", "acqua", "latte", "zucchero", "sale", "tempo", "vino", "caffè", "formaggio", "frutta", "verdura", "soldi", "olio", "musica", "riposo", "silenzio")
        val SPENT_TIME = setOf("settimana", "giorno", "giornata", "mese", "anno", "serata", "ora", "vacanza", "vacanze", "tempo", "estate", "weekend", "giorni", "mesi", "anni", "ore", "settimane")
        /** Verbs of signs and notices: vendesi, affittasi. */
        val SOLD = setOf("vende", "affitta", "cerca", "parla", "vede", "usa", "mangia", "compra", "accetta", "offre", "organizza", "fa", "trova", "sente", "produce")
        val MONTHS = setOf("gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre")
        /** With ci or vi these can only be reflexive: "ci abbiamo pensato" is something else. */
        val REFLEXIVE_ONLY = setOf("divertire", "alzare", "svegliare", "addormentare", "sposare", "annoiare", "riposare", "arrabbiare", "sedere", "vestire", "innamorare", "incontrare")
        val DAYS = setOf("lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato", "domenica")
        val OPINION = setOf("pensi", "pensiamo", "credi", "crede", "crediamo", "speri", "spera", "speriamo", "temiamo", "dubiti", "aspettavo", "immaginavo", "sembrava", "vorrei", "vorremmo", "pensavo", "credevo", "speravo", "impressione", "penso", "credo", "ritengo", "immagino", "dubito", "temo", "spero", "sembra", "pare", "voglio", "vuole", "preferisco", "bisogna", "desidero")
        val PLURAL_WORDS = setOf("molti", "molte", "tanti", "tante", "troppi", "troppe", "pochi", "poche", "alcuni", "alcune", "diversi", "diverse", "due", "tre", "quattro", "cinque", "dei", "delle", "degli")
        /** Dates and decimals: "due giugno", "due virgola cinque". */
        val NOT_AFTER_NUMBERS = setOf("gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre", "virgola", "punto", "euro", "zero")
        val SMALL_NUMBERS = setOf("due", "tre", "quattro", "cinque", "sette", "otto", "nove", "dieci")
        val EVERYBODY = setOf("tutti", "tutte", "tutto", "nessuno", "qualcuno", "ognuno")
        /** Verbs that take the person directly, where English or Spanish habits put "a". */
        val DIRECT = setOf("chiamare", "incontrare", "ascoltare", "ringraziare", "salutare")
        val STATES = setOf("fame", "sete", "sonno", "paura", "fretta", "voglia")
        val WEAK_SINGULAR_POSSESSIVE = setOf("mio", "mia", "tuo", "tua", "suo", "sua", "nostro", "nostra", "vostro", "vostra")
        val WEAK_POSSESSIVE = Rules.POSSESSIVES - "loro"
        /** Things people own or know, which always keep the article after a preposition or at the start. */
        val OWNED = setOf(
            "amico", "amica", "amici", "amiche", "ragazzo", "ragazza", "ragazzi", "lavoro", "macchina", "casa", "città", "paese", "cane", "gatto", "scuola", "camera", "stanza", "lingua", "compagno", "compagna", "compagni", "colleghi",
            "collega", "capo", "libro", "libri", "famiglia", "telefono", "genitori", "fratelli", "sorelle", "figli", "nonni", "zii", "cugini", "insegnante", "professore", "professoressa", "appartamento", "ufficio", "corso", "giardino", "bicicletta",
        )
    }
}
