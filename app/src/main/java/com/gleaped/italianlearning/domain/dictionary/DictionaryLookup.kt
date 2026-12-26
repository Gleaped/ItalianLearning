package com.gleaped.italianlearning.domain.dictionary

/**
 * Read access to dictionary.db. The Android implementation runs [DictionarySql] on a
 * read-only SQLiteDatabase; tests use an in-memory fake.
 */
interface DictionaryStore {
    /** Rows of `form` whose form_norm equals [norm], joined to their lemma. */
    fun formsByNorm(norm: String, limit: Int): List<Pair<FormMatch, LemmaRow>>

    /** Lemmas with `lemma >= lower AND lemma < upper`, by frequency. */
    fun lemmasInRange(lower: String, upper: String, limit: Int): List<LemmaRow>

    fun lemma(id: Long): LemmaRow?

    /** The best rank of each of [norms] that has one. */
    fun ranks(norms: Collection<String>): Map<String, Int> =
        norms.mapNotNull { n -> formsByNorm(n, 5).firstNotNullOfOrNull { it.second.freqRank }?.let { n to it } }.toMap()

    fun meta(): Map<String, String>

    /** Content words ranked after [afterRank] by frequency, nearest first. */
    fun contentWordsAfter(afterRank: Int, limit: Int): List<LemmaRow> = emptyList()

    /** The most frequent verbs, with their forms tables, up to rank [maxRank]. */
    fun verbsUpTo(maxRank: Int, limit: Int): List<LemmaRow> = emptyList()

    /** Lemmas whose English meaning contains [text], most frequent first; set phrases and rare words only when they mean just that. */
    fun byMeaning(text: String, limit: Int): List<LemmaRow> = emptyList()

    /** The `lemma_detail` row of [id]; null when there is none (or the database predates version 3). */
    fun detail(id: Long): LemmaDetail? = null

    /** Idioms and set phrases that contain the word [id], most frequent first. */
    fun phrasesWith(id: Long, limit: Int): List<LemmaRow> = emptyList()
}

/** The SQL behind [DictionaryStore], kept here (pure Kotlin) so it is reviewed and tested with the planner. */
object DictionarySql {
    private const val LEMMA_COLS =
        "l.id, l.lemma, l.pos, l.gender, l.gloss_en, l.gloss_it, l.example_it, l.example_en, l.freq_rank, l.notes, l.forms_json"

    /** Uses form_norm_idx. Args: form_norm, limit. Columns: form, tags, then [LEMMA_COLS]. */
    const val FORMS_BY_NORM =
        "SELECT f.form, f.tags, $LEMMA_COLS FROM form f JOIN lemma l ON l.id = f.lemma_id " +
            "WHERE f.form_norm = ? ORDER BY l.freq_rank IS NULL, l.freq_rank, l.id LIMIT ?"

    /** Range scan on lemma_lemma (a prefix search that can use the index). Args: lower, upper, limit. */
    const val LEMMAS_IN_RANGE =
        "SELECT $LEMMA_COLS FROM lemma l WHERE l.lemma >= ? AND l.lemma < ? " +
            "ORDER BY l.freq_rank IS NULL, l.freq_rank, length(l.lemma), l.lemma LIMIT ?"

    /** Args: after rank, limit. */
    const val CONTENT_WORDS_AFTER =
        "SELECT $LEMMA_COLS FROM lemma l WHERE l.freq_rank > ? AND l.pos IN ('noun','verb','adj','adv') " +
            "ORDER BY l.freq_rank LIMIT ?"

    /** Args: max rank, limit. */
    const val VERBS_UP_TO =
        "SELECT $LEMMA_COLS FROM lemma l WHERE l.pos = 'verb' AND l.freq_rank IS NOT NULL AND l.freq_rank <= ? " +
            "ORDER BY l.freq_rank LIMIT ?"

    /** Args: LIKE pattern, limit. A scan of the whole table, which takes well under a tenth of a second. */
    const val BY_MEANING =
        "SELECT $LEMMA_COLS FROM lemma l WHERE l.freq_rank IS NOT NULL AND l.gloss_en LIKE ? ESCAPE '\\' ORDER BY l.freq_rank LIMIT ?"

    /** How many words [ranksOf] may ask for at once: older phones allow 999 arguments. */
    const val RANKS_AT_ONCE = 500

    /** Args: [count] form_norms. Columns: form_norm, best rank. Reads no entries, so thousands of words take a moment. */
    fun ranksOf(count: Int): String =
        "SELECT f.form_norm, MIN(l.freq_rank) FROM form f JOIN lemma l ON l.id = f.lemma_id " +
            "WHERE l.freq_rank IS NOT NULL AND f.form_norm IN (${List(count) { "?" }.joinToString(",")}) GROUP BY f.form_norm"

    /** Args: the meaning, LIKE patterns for it at the start of a longer one ("x ;%", "x,%"), limit. Words and phrases without a rank. */
    const val UNRANKED_BY_MEANING =
        "SELECT $LEMMA_COLS FROM lemma l WHERE l.freq_rank IS NULL AND (l.gloss_en = ? OR l.gloss_en LIKE ? ESCAPE '\\' OR l.gloss_en LIKE ? ESCAPE '\\') LIMIT ?"

    /** Uses lemma_lemma. Args: lemma, pos. */
    const val LEMMA_BY_WORD = "SELECT $LEMMA_COLS FROM lemma l WHERE l.lemma = ? AND l.pos = ? LIMIT 1"

    const val LEMMA_BY_ID = "SELECT $LEMMA_COLS FROM lemma l WHERE l.id = ?"

    /** Args: lemma id. Columns: ipa, labels, senses_json, synonyms, antonyms, etymology, examples_json. */
    const val DETAIL =
        "SELECT ipa, labels, senses_json, synonyms, antonyms, etymology, examples_json FROM lemma_detail WHERE lemma_id = ?"

    /** Uses phrase_lemma_idx. Args: lemma id, limit. Columns: [LEMMA_COLS]. */
    const val PHRASES_WITH =
        "SELECT $LEMMA_COLS FROM phrase p JOIN lemma l ON l.id = p.phrase_id WHERE p.lemma_id = ? " +
            "ORDER BY l.freq_rank IS NULL, l.freq_rank, length(l.lemma), l.lemma LIMIT ?"

    const val META = "SELECT key, value FROM meta"

    /** Column index of the first lemma column in [FORMS_BY_NORM]. */
    const val FORMS_LEMMA_OFFSET = 2

    /** Upper bound for a prefix range: every string starting with [prefix] sorts below it. */
    fun prefixUpperBound(prefix: String): String = prefix + '￿'
}

/** What a lookup will run, worked out from the raw query; see [DictionaryLookup.plan]. */
data class LookupPlan(
    val norm: String,
    /** Distinct lowercase prefixes for lemma.lemma (the accented spelling and the normalised one). */
    val prefixes: List<String>,
) {
    val isEmpty: Boolean get() = norm.isEmpty()
}

/**
 * Lookup per the spec: exact matches on form.form_norm first, then prefix matches on
 * lemma.lemma; results grouped by lemma and ordered by freq_rank.
 */
class DictionaryLookup(private val store: DictionaryStore) {

    fun contentWordsAfter(afterRank: Int, limit: Int): List<LemmaRow> = store.contentWordsAfter(afterRank, limit)

    fun verbsUpTo(maxRank: Int, limit: Int): List<LemmaRow> = store.verbsUpTo(maxRank, limit)

    /**
     * The forms spelled [norm]; when there are none, those of a verb that is always reflexive
     * ("accorgo": accorgersi) or of the verb inside a word with its pronouns on the end
     * ("trasferirmi": trasferire), which the dictionary does not list for every verb.
     */
    private fun forms(norm: String, limit: Int): List<Pair<FormMatch, LemmaRow>> {
        val listed = store.formsByNorm(norm, limit)
        if (listed.isNotEmpty() || norm.length < 3 || ' ' in norm) return listed
        // "accorgo" is only listed with its pronoun: mi accorgo.
        val reflexive = listOf("mi", "ti", "si", "ci", "vi").firstNotNullOfOrNull { p -> store.formsByNorm("$p $norm", limit).filter { it.second.pos == "verb" }.takeIf { it.isNotEmpty() } }
        if (reflexive != null) return reflexive.map { (form, row) -> form.copy(form = form.form.substringAfter(' ')) to row }
        return Enclitics.bases(norm).firstNotNullOfOrNull { (base, pronouns) ->
            store.formsByNorm(base, limit)
                .filter { (form, row) -> row.pos == "verb" && Enclitics.canCarry(form.tags) && WordNormalizer.normalize(form.form) == base }
                .map { (form, row) ->
                    val part = form.tags.split(';').map { it.trim() }.first { Enclitics.canCarry(it) }
                    val verb = WordNormalizer.lowerKeepAccents(form.form)
                    val host = if ("infinito" in part) verb.removeSuffix("si").removeSuffix("e").replace(Regex("rr$"), "r") else verb
                    FormMatch(host + pronouns, "$part + $pronouns", form.lemmaId) to row
                }
                .takeIf { it.isNotEmpty() }
        }.orEmpty()
    }

    /**
     * Whether [word] is a spelling the dictionary knows: [Spelling.KNOWN] when one of its forms
     * matches exactly, [Spelling.ACCENT] when only the accents differ (with the form that matches),
     * [Spelling.UNKNOWN] when no form matches even without accents.
     */
    fun spelling(word: String): SpellingResult {
        val norm = WordNormalizer.normalize(word)
        if (norm.isEmpty()) return SpellingResult(Spelling.KNOWN)
        val forms = forms(norm, 12).map { it.first.form.let { f -> WordNormalizer.lowerKeepAccents(f) } }
        if (forms.isEmpty()) return SpellingResult(Spelling.UNKNOWN)
        val typed = WordNormalizer.lowerKeepAccents(word)
        return if (typed in forms || typed == "dò" || isPast(typed)) SpellingResult(Spelling.KNOWN) else SpellingResult(Spelling.ACCENT, forms.first())
    }

    /** "si pentì", "inciampò", "sbattè": the past of a verb whose past the dictionary does not list. */
    private fun isPast(typed: String): Boolean {
        val stem = typed.dropLast(1)
        val infinitive = when (typed.last()) {
            'ò' -> "${stem}are"
            'ì' -> "${stem}ire"
            'è', 'é' -> "${stem}ere"
            else -> return false
        }
        return stem.length > 2 && listOf(infinitive, infinitive.dropLast(1) + "si").any { v -> store.formsByNorm(v, 4).any { (_, row) -> row.pos == "verb" && row.lemma == v } }
    }

    fun search(query: String, maxGroups: Int = MAX_GROUPS): List<LookupGroup> {
        val plan = plan(query)
        if (plan.isEmpty) return emptyList()
        val exact = forms(plan.norm, EXACT_LIMIT)
        val prefix = plan.prefixes.flatMap { p ->
            store.lemmasInRange(p, DictionarySql.prefixUpperBound(p), PREFIX_LIMIT)
        }
        return rank(plan, exact, prefix).take(maxGroups)
    }

    /** Italian words for the English [query] ("house", "to go"), best first; see [EnglishSearch]. */
    fun fromEnglish(query: String, limit: Int = MAX_FROM_ENGLISH): List<LemmaRow> {
        val word = EnglishSearch.term(query)
        if (word.length < MIN_PREFIX) return emptyList()
        val rows = EnglishSearch.lookedUp(word).flatMap { store.byMeaning(it, MEANING_LIMIT) }
        val first = EnglishSearch.answers(query).mapNotNull { italian -> entryFor(italian)?.takeIf { it.lemma == italian } }
        return (first + EnglishSearch.rank(word, rows, EnglishSearch.asksForVerb(query))).distinctBy { it.id }.take(limit)
    }

    /** Every entry [word] is a form of, with what the form is, commonest first. */
    fun readings(word: String): List<com.gleaped.italianlearning.domain.tutor.Reading> =
        com.gleaped.italianlearning.domain.tutor.Reading.of(word, forms(WordNormalizer.normalize(word), READINGS_LIMIT))

    fun entry(id: Long): LemmaRow? = store.lemma(id)

    fun detail(id: Long): LemmaDetail? = store.detail(id)

    fun phrasesWith(id: Long, limit: Int = MAX_PHRASES): List<LemmaRow> = store.phrasesWith(id, limit)

    /**
     * The entry a word names (a synonym, a base verb): the lemma spelled exactly like it, else the
     * best exact form match; null when the dictionary does not have it.
     */
    fun entryFor(word: String): LemmaRow? {
        val norm = WordNormalizer.normalize(word)
        if (norm.isEmpty()) return null
        val rows = forms(norm, EXACT_LIMIT).map { it.second }
        val typed = WordNormalizer.lowerKeepAccents(word)
        return rows.firstOrNull { WordNormalizer.lowerKeepAccents(it.lemma) == typed }
            ?: rows.firstOrNull { WordNormalizer.normalize(it.lemma) == norm }
            ?: rows.firstOrNull()
    }

    /** The best (lowest) frequency rank of any lemma that has each of [norms] as a form; words without one are left out. */
    fun bestRanks(norms: Collection<String>): Map<String, Int> = store.ranks(norms)

    companion object {
        const val MAX_GROUPS = 30
        const val EXACT_LIMIT = 60
        private const val READINGS_LIMIT = 24
        const val PREFIX_LIMIT = 40
        const val MAX_PHRASES = 40
        const val MAX_FROM_ENGLISH = 12
        private const val MEANING_LIMIT = 400
        /** Prefix matches start at this many letters, so one letter does not list half the dictionary. */
        const val MIN_PREFIX = 2

        fun plan(query: String): LookupPlan {
            val norm = WordNormalizer.normalize(query)
            if (norm.isEmpty()) return LookupPlan("", emptyList())
            val prefixes = if (norm.length < MIN_PREFIX) {
                emptyList()
            } else {
                listOf(WordNormalizer.lowerKeepAccents(query), norm).filter { it.isNotEmpty() }.distinct()
            }
            return LookupPlan(norm, prefixes)
        }

        /**
         * Exact form matches first (the lemma spelled exactly like the query on top, then by
         * freq_rank, unknown frequency last); then prefix hits not already listed, by freq_rank
         * then shorter lemma. Matches of one lemma are merged into one group.
         */
        fun rank(
            plan: LookupPlan,
            exact: List<Pair<FormMatch, LemmaRow>>,
            prefix: List<LemmaRow>,
        ): List<LookupGroup> {
            val exactGroups = exact.groupBy { it.second.id }.map { (_, rows) ->
                LookupGroup(rows.first().second, rows.map { it.first }.distinct())
            }.sortedWith(
                compareBy<LookupGroup>(
                    { if (WordNormalizer.normalize(it.lemma.lemma) == plan.norm) 0 else 1 },
                    { it.lemma.freqRank ?: Int.MAX_VALUE },
                    { it.lemma.lemma.length },
                    { it.lemma.lemma },
                ),
            )
            val seen = exactGroups.map { it.lemma.id }.toMutableSet()
            val prefixGroups = prefix.distinctBy { it.id }
                .filter { seen.add(it.id) }
                .sortedWith(
                    compareBy<LemmaRow>(
                        { if (WordNormalizer.normalize(it.lemma) == plan.norm) 0 else 1 },
                        { it.freqRank ?: Int.MAX_VALUE },
                        { it.lemma.length },
                        { it.lemma },
                    ),
                )
                .map { LookupGroup(it, emptyList()) }
            return exactGroups + prefixGroups
        }
    }
}

/** Most-recent-first list of looked-up lemmas, without duplicates. */
object RecentLookups {
    const val MAX = 12

    fun add(recent: List<String>, lemma: String, max: Int = MAX): List<String> {
        val word = lemma.trim()
        if (word.isEmpty()) return recent
        return (listOf(word) + recent.filterNot { it.equals(word, ignoreCase = true) }).take(max)
    }

    fun encode(list: List<String>): String = list.joinToString("\n")

    fun decode(raw: String?): List<String> = raw.orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() }
}

/** Whether the dictionary must be (re)copied from the APK's assets. */
enum class InstallAction {
    /** The installed copy belongs to this APK: open it. */
    USE_INSTALLED,
    /** Nothing installed yet: copy straight into place. */
    COPY,
    /** The APK changed since the copy: copy to a temp file and swap only if meta.version differs. */
    COPY_AND_COMPARE,
}

object DictionaryInstallPlan {
    /**
     * @param installedVersion meta.version of the installed copy, null when there is none or it is unreadable
     * @param installedStamp the APK stamp recorded at the last copy (null when unknown)
     * @param apkStamp the current APK's stamp (e.g. lastUpdateTime + versionCode)
     */
    fun decide(installedVersion: String?, installedStamp: String?, apkStamp: String): InstallAction = when {
        installedVersion == null -> InstallAction.COPY
        installedStamp != apkStamp -> InstallAction.COPY_AND_COMPARE
        else -> InstallAction.USE_INSTALLED
    }

    /** After COPY_AND_COMPARE: replace the installed copy only when the asset's version differs. */
    fun shouldReplace(installedVersion: String?, assetVersion: String?): Boolean =
        assetVersion != null && assetVersion != installedVersion
}

/** How a written word compares with the dictionary's forms. */
enum class Spelling { KNOWN, ACCENT, UNKNOWN }

/** [suggestion] is the matching form when only the accents differ. */
data class SpellingResult(val kind: Spelling, val suggestion: String? = null)
