package com.gleaped.italianlearning.domain.writing

import com.gleaped.italianlearning.domain.dictionary.Spelling
import com.gleaped.italianlearning.domain.dictionary.SpellingResult
import com.gleaped.italianlearning.domain.dictionary.WordNormalizer
import com.gleaped.italianlearning.domain.tutor.Reading

/** What kind of thing a note is about. */
enum class NoteKind { SPELLING, PATTERN, REGISTER, STYLE }

/** One thing in a text that is worth a second look. [quote] is the part of the text it is about. */
data class WritingNote(val kind: NoteKind, val message: String, val quote: String? = null, /** The Grammatica page on the rule. */ val topicId: String? = null)

/** The result of checking a text. */
data class WritingReport(
    val words: Int,
    val sentences: Int,
    /** Linking words found, each once, in the order they appear. */
    val connectors: List<String>,
    val notes: List<WritingNote>,
    /** False when the dictionary was not available, so spelling was not checked. */
    val spellingChecked: Boolean,
)

/**
 * An offline "things to look at" check for a written text. It cannot judge whether a text is
 * right; it finds what a rule can find: words the dictionary does not know, missing accents,
 * grammar slips between neighbouring words ([GrammarScan]), other frequent learner errors, mixed formal and informal address, repeated words,
 * very long or very choppy sentences, and few linking words. Pure Kotlin.
 */
object WritingChecker {
    /** At most this many spelling notes, so a text full of names does not bury the rest. */
    const val MAX_SPELLING_NOTES = 8

    /** A repeated word is reported at this many uses or more. */
    const val REPEAT_AT = 4

    private val wordRegex = Regex("\\p{L}+(?:['’]\\p{L}+)*")
    /** A whole-word pattern; `\\b` is not used because it treats accented letters differently on different runtimes. */
    private fun w(inner: String) = "(?<!\\p{L})(?:$inner)(?!\\p{L})"

    private val tokenRegex = Regex("\\p{L}+")
    private val sentenceSplit = Regex("(?<=[.!?…])\\s+")

    // Words that are repeated naturally and are not worth a note.
    private val IGNORE_REPEATS = setOf(
        "essere", "avere", "sono", "della", "delle", "degli", "dello", "nella", "nelle", "negli", "nello", "sulla", "sulle",
        "anche", "molto", "come", "dove", "quando", "questo", "questa", "questi", "queste", "quello", "quella", "perché",
        "ancora", "anche", "sempre", "ogni", "cosa", "cose", "alla", "alle", "agli", "allo", "dalla", "dalle", "degli",
        "stato", "stata", "fatto", "fare", "hanno", "siamo", "siete", "della", "tutto", "tutti", "tutte", "senza", "dopo",
        "prima", "ho", "ha", "ci", "che", "con", "per", "non", "una", "uno", "gli", "nel", "del", "dei", "più", "mio", "mia",
    )

    private val FORMAL_MARKERS = Regex(
        "(?:^|\\n)\\s*(?:gentile|gentilissim[oa])(?!\\p{L})|" + w("(egregio|spettabile|la ringrazio|le scrivo|le chiedo|la prego|distinti saluti|cordiali saluti|in attesa di un suo)"),
        RegexOption.IGNORE_CASE,
    )
    private val INFORMAL_MARKERS = Regex(
        "(?:^|\\n)\\s*(?:car[oaie]|carissim[oa])(?!\\p{L})|" + w("(ciao|ti scrivo|ti ringrazio|ti chiedo|un abbraccio|baci|tvb)"),
        RegexOption.IGNORE_CASE,
    )

    /** Words for friends, each with what a formal text says instead. */
    private val COLLOQUIAL = listOf(
        "un sacco di" to "molti, numerosi or una grande quantità di",
        "casino|casini" to "confusione or un problema",
        "un attimino" to "un momento",
        "roba" to "a precise word, such as materiale, merce or oggetti",
        "beccare|beccato|beccata" to "trovare, incontrare or sorprendere",
        "fregarsene|me ne frego|se ne fregano|chissenefrega" to "non interessarsi di",
        "vabbè|boh|mah" to "leaving it out",
        "figo|figata" to "bello, interessante or riuscito",
        "schifo" to "di pessima qualità",
        "pazzesco|pazzesca" to "sorprendente or straordinario",
    ).map { (words, instead) -> Regex(w(words), RegexOption.IGNORE_CASE) to instead }

    private class Rule(val pattern: Regex, val message: String)

    private val RULES = listOf(
        // Articles, prepositions and auxiliaries: the commonest trouble spots for English speakers.
        Rule(Regex(w("(?:vado|vivo|abito|sono|sto|lavoro|studio|resto|arrivo|vengo|torno)\\s+in\\s+(?:Roma|Milano|Napoli|Torino|Firenze|Venezia|Bologna|Genova|Palermo|Parigi|Londra|Madrid|Berlino)"), RegexOption.IGNORE_CASE), "Cities take “a”, not “in”: vado a Roma, vivo a Milano."),
        Rule(Regex(w("ho\\s+(?:andato|venuto|stato|uscito|arrivato|partito|tornato|rimasto|nato|caduto|entrato|(?:salito|sceso)(?!\\s+(?:e|le|la|l['’]|il|i|gli|un|una|tutt[aeio]|quest[aeio]|due|tre)(?!\\p{L})))"), RegexOption.IGNORE_CASE), "Verbs of movement and state take “essere” in the passato prossimo: sono andato, sono stato."),
        Rule(Regex(w("i\\s+(?:amici|studenti|zaini|psicologi|studi|uffici|esami|alberi|alunni|ospedali|uomini|zii)"), RegexOption.IGNORE_CASE), "These plurals take “gli”, not “i” (gli amici, gli studenti)."),
        Rule(Regex(w("(?:il|un|la|una)\\s+(?:amici|studenti|ragazzi|libri|giorni|anni|amiche|ragazze|case|persone)"), RegexOption.IGNORE_CASE), "A plural noun needs a plural article (i ragazzi, le persone)."),
        Rule(Regex(w("mi\\s+piace\\s+(?:i|le|gli|quei|queste|questi)"), RegexOption.IGNORE_CASE), "A plural thing liked takes “piacciono”: mi piacciono i film."),
        Rule(Regex(w("qual['’]è"), RegexOption.IGNORE_CASE), "“qual è” is written without an apostrophe."),
        Rule(Regex("(?<!davanti )(?<!dietro )(?<!intorno )(?<!vicino )(?<!accanto )(?<!sopra )(?<!oltre )" + w("(?:a me mi|a te ti|a lui gli|a lei le|a noi ci|a voi vi)"), RegexOption.IGNORE_CASE), "“a me mi” and its kind double the pronoun. Fine in speech, but in a formal text use one of them."),
        Rule(Regex(w("un['’](?:amico|altro|anno|aereo|albergo|appuntamento|ufficio|uomo|albero|esempio|errore|orario|incontro|impiegato|ospedale)"), RegexOption.IGNORE_CASE), "A masculine noun takes “un”, without an apostrophe (un amico, un altro)."),
        Rule(Regex(w("(?:più meglio|più peggio|più migliore|più peggiore)"), RegexOption.IGNORE_CASE), "“meglio”, “peggio”, “migliore” and “peggiore” are already comparatives: no “più”."),
        Rule(Regex(w("pò"), RegexOption.IGNORE_CASE), "“un po’” is written with an apostrophe, not an accent."),
        Rule(Regex(w("(?:penso|credo|ritengo|immagino|dubito|temo|spero|sembra|pare)\\s+che\\s+(?:è|sono|ha|hanno|fa|fanno|va|vanno|può|possono|deve|devono|vuole|vogliono|sa|sanno|viene|vengono|sta|stanno)"), RegexOption.IGNORE_CASE), "After verbs of opinion, doubt, fear or hope, “che” is usually followed by the congiuntivo (sia, abbiano, faccia…)."),
        Rule(Regex("(?:^|[.,;!?]\\s*)se\\s+(?:sarei|avrei|potrei|vorrei|farei|direi|andrei|verrei)\\b", RegexOption.IGNORE_CASE), "After “se” the condizionale is not used. Try the imperfetto or trapassato congiuntivo (se fossi, se avessi avuto)."),
    )

    /** Word-final apostrophes that are right (po', mo', be') and need no note. */
    private val FINAL_APOSTROPHE_OK = setOf("po", "mo", "be", "di", "da", "fa", "va", "sta", "fra", "de", "i", "ca", "to")

    private val ACCENT_APOSTROPHE = Regex("(\\p{L}*[aeiouAEIOU])['’](?=\\s|[.,;:!?)]|$)")

    /** "milleduecento", "quattrocentocinquanta": every number is one word, and no dictionary lists them. */
    private val NUMBER_WORD = Regex("(?:mille|cento|mila|milione|milioni|due|tre|tré|quattro|cinque|sei|sette|otto|nove|dieci|undici|dodici|tredici|quattordici|quindici|sedici|diciassette|diciotto|diciannove|vent[ioe]?|trent[ae]?|quarant[ae]?|cinquant[ae]?|sessant[ae]?|settant[ae]?|ottant[ae]?|novant[ae]?|un|uno|una){2,}")

    private val NUMBER_CLASH = Regex("(?:venti|nta)(?:un|otto)")

    /** Words everyone uses that are too new or too foreign for the dictionary. */
    private val EVERYDAY_WORDS = (
        "coworking pilates spinning fi wi kit deadline whatsapp podcast smartphone selfie streaming online euro trekking kimono wrestling km kg whiskey braille halal cupcake tour " +
            "couscous cous dog fast food pilaf kefir falafel hummus kebab döner doner tacos tortilla burrito burritos enchiladas noodles pudding waffle bagel brioches smoothie mousse papaya granola chips tofu tempeh kimchi matcha camembert daiquiri tonic energy drink " +
            "shirt part time full hard disk floppy personal computer cyber cybersicurezza dataset machine learning deep framework pattern reset form call center meeting team feedback brainstorming workshop showroom badge portfolio partnership commerce business marketing news fake block notes " +
            "beach volley street art fitness bodybuilder jogging running squat ping pong dodgeball judo karate jitsu kung fu shogi surf skateboard touchdown " +
            "open space top model best seller hit happy hour duty free lag jet baby sitter stalker hooligan hippy fan fanpage cosplay book thriller noir rock roll metal heavy " +
            "covid jumbo tapis roulant gilet silhouette pièce chaperon tatami futon bonsai corpus curriculum vitae hoc primis outing " +
            "www http https org com sig dott prof ecc kili kilo youtube tiktok facebook instagram google " +
            "insegnamo compierò compierà compieranno innaffiando rendicontare agorafobico agorafobica dormigliona dormiglione sbronzato sbronzata appisolato appisolata impanicato impanicata infortunato infortunata calendule calcagna risvoltini spremitore monella scolaretta pasticcera romanticone lunghetto pochetto ditino sorpresina autoscoperta multicolore monolingua gemellata antigas antitrust millennium vien affar man"
        ).split(" ").toSet()

    /**
     * Words that are rare or odd Italian without their accent ("perche" are fish, "cosi" are thingies),
     * so that the dictionary knows them and would let them pass. Nobody writing an ordinary text means them.
     */
    private val LOST_ACCENT = listOf(
        "perché", "così", "già", "sarà", "città", "caffè", "però", "andrò", "sarò", "età", "dirò", "dirà", "libertà", "difficoltà", "finché", "felicità", "capacità", "verrò", "starò", "starà",
        "uscì", "abilità", "porterà", "pagherà", "pietà", "passerà", "troverò", "parlerà", "canterà", "gravità", "vanità", "infelicità", "umidità", "utilità", "anziché", "benché", "pulì", "farò",
    ).associateBy { WordNormalizer.normalize(it) }

    private val BEFORE_A_NOUN = Regex("(?:il|un|di|del|al|dal|nel|sul|grande|vecchio|quel|questo|la|una|le)\\s+$", RegexOption.IGNORE_CASE)

    /** The word with its accent when it stands there without, though it is a word that way too. */
    private fun lostAccent(word: String, text: String, at: Int): String? {
        val right = LOST_ACCENT[word.lowercase()] ?: return null
        // "Sara": a name. "il faro", "una passera": the noun.
        if (right == "sarà" && word[0].isUpperCase()) return null
        if (right in setOf("farò", "passerà", "però") && BEFORE_A_NOUN.containsMatchIn(text.substring(maxOf(0, at - 12), at))) return null
        return right
    }

    private val OPENING_QUOTE = Regex("(?:^|[\\s(])['‘](?:\\p{L}|$)")

    /**
     * Checks [text]. [spelling] looks a word up (null when the dictionary is not available);
     * it is only called for words that need it.
     */
    fun check(
        text: String,
        spelling: ((String) -> SpellingResult)?,
        /** What each word can be, from the dictionary; without it only the fixed patterns are checked. */
        readings: ((String) -> List<Reading>)?,
    ): WritingReport {
        val trimmed = text.trim()
        val tokens = wordTokens(trimmed)
        val words = tokens.size
        val sentences = sentences(trimmed)
        val notes = ArrayList<WritingNote>()

        // Grammar, with the dictionary's help, then frequent errors that need no dictionary.
        if (readings != null) notes += GrammarScan(trimmed, readings).run()
        for (rule in RULES) {
            rule.pattern.find(trimmed)?.let { m ->
                // The scan has usually seen the same slip and can say more about it.
                if (notes.none { n -> n.quote != null && (m.value.contains(n.quote, ignoreCase = true) || n.quote.contains(m.value, ignoreCase = true)) }) {
                    notes += WritingNote(NoteKind.PATTERN, rule.message, m.value)
                }
            }
        }
        ACCENT_APOSTROPHE.findAll(trimmed)
            // 'così' in single quotes, or the end of a phrase in them.
            .filterNot { OPENING_QUOTE.containsMatchIn(trimmed.substring(0, it.range.first)) }
            .filter { it.groupValues[1].lowercase() !in FINAL_APOSTROPHE_OK }
            .take(3)
            .forEach {
                notes += WritingNote(
                    NoteKind.PATTERN,
                    "A stressed final vowel is marked with an accent, not an apostrophe (perché, più, così, è).",
                    it.value,
                )
            }

        // Spelling.
        var checked = false
        if (spelling != null) {
            checked = true
            val seen = HashSet<String>()
            var count = 0
            for (match in wordRegex.findAll(trimmed)) {
                if (count >= MAX_SPELLING_NOTES) break
                // Before an apostrophe the part is an elided article or preposition ("dell'", "un'"); only the last part is checked.
                val word = match.value.split('\'', '’').last()
                if (word.length < 2 || !seen.add(word.lowercase())) continue
                // A word followed by a lone apostrophe ("perche'") is reported by the pattern check instead.
                val after = match.range.last + 1
                if (after < trimmed.length && trimmed[after] in "'’" && (after + 1 >= trimmed.length || !trimmed[after + 1].isLetter())) continue
                // A capital letter in the middle of a sentence is most likely a name.
                if (word[0].isUpperCase() && !startsSentence(trimmed, match.range.first)) continue
                if (NUMBER_CLASH.containsMatchIn(word.lowercase()) && NUMBER_WORD.matches(word.lowercase())) {
                    notes += WritingNote(NoteKind.SPELLING, "Before uno and otto the ten loses its last vowel: ventuno, trentotto.", word)
                    count++
                    continue
                }
                if (NUMBER_WORD.matches(word.lowercase()) || word.lowercase() in EVERYDAY_WORDS) continue
                val result = lostAccent(word, trimmed, match.range.first)?.let { SpellingResult(Spelling.ACCENT, it) } ?: spelling(word)
                when (result.kind) {
                    Spelling.KNOWN -> Unit
                    Spelling.ACCENT -> {
                        notes += WritingNote(NoteKind.SPELLING, "Check the accent: “${result.suggestion}”?", word)
                        count++
                    }
                    // "Tom è partito": a capital and a final consonant, so a name rather than an Italian word.
                    Spelling.UNKNOWN -> if (!word[0].isUpperCase() || word.last().lowercaseChar() in "aeiouàèéìòù") {
                        notes += WritingNote(NoteKind.SPELLING, Misshapen.explain(word.lowercase()) { spelling(it).kind == Spelling.KNOWN } ?: "Not in the dictionary. A typo, a name or a word to check?", word)
                        count++
                    }
                }
            }
        }

        // Register.
        val formal = FORMAL_MARKERS.findAll(trimmed).map { it.value.trim().lowercase() }.toList()
        val informal = INFORMAL_MARKERS.findAll(trimmed).map { it.value.trim().lowercase() }.toList()
        if (formal.isNotEmpty() && informal.isNotEmpty()) {
            notes += WritingNote(
                NoteKind.REGISTER,
                "Formal (${formal.first()}) and informal (${informal.first()}) address are mixed. Choose Lei or tu and keep to it.",
            )
        }

        // A word for friends in a letter to a stranger.
        if (formal.isNotEmpty() && informal.isEmpty()) {
            COLLOQUIAL.firstNotNullOfOrNull { (pattern, instead) -> pattern.find(trimmed)?.let { it.value to instead } }?.let { (word, instead) ->
                notes += WritingNote(NoteKind.REGISTER, "“$word” is for talking to friends. In a formal text try $instead.", word)
            }
        }

        // Style.
        val connectors = connectorsIn(trimmed)
        if (words >= 60 && connectors.size < 2) {
            notes += WritingNote(NoteKind.STYLE, "Few linking words (inoltre, tuttavia, quindi, perché…). Linking ideas is marked under coerenza e coesione.")
        }
        val average = if (sentences.isEmpty()) 0.0 else words.toDouble() / sentences.size
        if (sentences.size >= 3 && average > 28) {
            notes += WritingNote(NoteKind.STYLE, "Sentences average ${average.toInt()} words. Some may read better split in two.")
        }
        if (sentences.size >= 5 && average < 7) {
            notes += WritingNote(NoteKind.STYLE, "Sentences are very short (about ${average.toInt()} words). Joining some with a linking word shows more range.")
        }
        repeatedWords(tokens).forEach { (word, n) ->
            notes += WritingNote(NoteKind.STYLE, "“$word” appears $n times. A synonym or a pronoun could vary it.", word)
        }
        return WritingReport(words, sentences.size, connectors, notes, checked)
    }

    fun wordTokens(text: String): List<String> = tokenRegex.findAll(text).map { it.value }.toList()

    fun sentences(text: String): List<String> =
        text.split(sentenceSplit).map { it.trim() }.filter { tokenRegex.containsMatchIn(it) }

    private fun startsSentence(text: String, index: Int): Boolean {
        var i = index - 1
        while (i >= 0 && text[i].isWhitespace()) i--
        return i < 0 || text[i] in ".!?…:\"«"
    }

    /** The linking words used, each once, in order of first use. */
    fun connectorsIn(text: String): List<String> {
        val lower = text.lowercase().replace('’', '\'')
        var left = lower
        // Longest first, each taken out once found: "invece di" is not "invece" as well.
        return Growth.CONNECTORS.filter { connector ->
            val whole = Regex("(?<![\\p{L}])" + Regex.escape(connector) + "(?![\\p{L}])")
            whole.containsMatchIn(left).also { if (it) left = whole.replace(left, " · ") }
        }.sortedBy { lower.indexOf(it) }
    }

    private fun repeatedWords(tokens: List<String>): List<Pair<String, Int>> =
        tokens.map { it.lowercase() }
            .filter { it.length >= 5 && it !in IGNORE_REPEATS }
            .groupingBy { it }.eachCount()
            .filter { it.value >= REPEAT_AT }
            .toList()
            .sortedByDescending { it.second }
            .take(2)
}
