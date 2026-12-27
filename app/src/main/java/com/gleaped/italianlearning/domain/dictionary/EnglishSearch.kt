package com.gleaped.italianlearning.domain.dictionary

import kotlin.math.log10

/**
 * Finds Italian words from English. The dictionary is written Italian to English, so this looks the
 * English word up in the meanings: an entry whose first meaning is exactly that word comes before one
 * that only mentions it, and among equals the more common Italian word wins. "To" in front asks for a
 * verb; a bare word is taken for a noun or an adjective first ("house": casa, not ospitare). The
 * hand-written meaning of a common word says what it means every day, so it counts for more than the
 * dictionary's long list of senses. Pure Kotlin.
 */
object EnglishSearch {
    private val LEAD = Regex("^(?:to|the|a|an)\\s+")
    private val BE = Regex("^be\\s+")
    private val NOTE = Regex("\\([^)]*\\)")
    private const val NO_MATCH = 100.0
    private const val MENTION = 4.0
    private const val SINGULAR = 1.0
    private val IRREGULAR = mapOf("children" to "child", "men" to "man", "women" to "woman", "feet" to "foot", "teeth" to "tooth", "mice" to "mouse", "wives" to "wife", "knives" to "knife", "leaves" to "leaf", "shelves" to "shelf")
    private const val OTHER_KIND = 1.5
    private const val EVERYDAY = 0.7
    private const val NOT_EVERYDAY = 1.0

    /** British spelling, which the hand-written meanings use, and American, which much of the dictionary uses. */
    private val SPELLINGS = listOf(
        "colour" to "color", "favourite" to "favorite", "neighbour" to "neighbor", "favour" to "favor", "behaviour" to "behavior",
        "honour" to "honor", "flavour" to "flavor", "harbour" to "harbor", "humour" to "humor", "labour" to "labor", "rumour" to "rumor",
        "theatre" to "theater", "centre" to "center", "metre" to "meter", "litre" to "liter", "grey" to "gray", "mum" to "mom",
        "realise" to "realize", "organise" to "organize", "recognise" to "recognize", "apologise" to "apologize", "criticise" to "criticize",
        "travelled" to "traveled", "traveller" to "traveler", "jewellery" to "jewelry", "cheque" to "check", "tyre" to "tire",
        "pyjamas" to "pajamas", "programme" to "program", "aeroplane" to "airplane", "licence" to "license", "defence" to "defense",
        "plough" to "plow", "sceptical" to "skeptical", "aluminium" to "aluminum", "moustache" to "mustache", "storey" to "story",
    )

    /** What an Italian says, where the lists of meanings lead somewhere else or a false friend waits. By [term], "to" kept for verbs. */
    private val ANSWERS: Map<String, List<String>> = mapOf(
        "to miss" to listOf("mancare", "perdere"),
        "miss" to listOf("mancare", "perdere"),
        "eventually" to listOf("alla fine", "prima o poi", "finalmente"),
        "actually" to listOf("in realtà", "veramente"),
        "receipt" to listOf("scontrino", "ricevuta"),
        "hungry" to listOf("fame", "affamato"),
        "thirsty" to listOf("sete", "assetato"),
        "sleepy" to listOf("sonno", "assonnato"),
        "goodbye" to listOf("arrivederci", "ciao"),
        "bye" to listOf("ciao", "arrivederci"),
        "weird" to listOf("strano", "bizzarro"),
        "awkward" to listOf("imbarazzante", "goffo"),
        "busy" to listOf("occupato", "impegnato"),
        "excited" to listOf("entusiasta", "emozionato"),
        "to realize" to listOf("rendersi conto", "accorgersi"),
        "to realise" to listOf("rendersi conto", "accorgersi"),
        "cup" to listOf("tazza", "tazzina", "coppa"),
        "bank" to listOf("banca"),
        "library" to listOf("biblioteca"),
        "parents" to listOf("genitore"),
        "relatives" to listOf("parente"),
        "pants" to listOf("pantaloni", "pantalone"),
        "tired" to listOf("stanco"),
        "nice" to listOf("bello", "simpatico", "gentile"),
        "bored" to listOf("annoiato", "annoiarsi"),
        "to enjoy" to listOf("godersi", "divertirsi"),
        "to wait" to listOf("aspettare"),
        "to look" to listOf("guardare", "sembrare"),
        "to get" to listOf("prendere", "ricevere", "ottenere"),
        "to take" to listOf("prendere", "portare"),
        "to leave" to listOf("partire", "lasciare", "andarsene"),
        "to ask" to listOf("chiedere", "domandare"),
        "to meet" to listOf("incontrare", "conoscere"),
    )

    /** The Italian words to show first for [query], if it is one of those best answered by hand. */
    fun answers(query: String): List<String> = query.trim().lowercase().let { ANSWERS[it] ?: ANSWERS[term(it)] }.orEmpty()

    /** The word to look for: lowercase, without "to" or an article. */
    fun term(query: String): String = LEAD.replace(query.trim().lowercase(), "").trim()

    /** Whether [row] means [english] itself, and not only something longer that mentions it. */
    fun means(english: String, row: LemmaRow): Boolean {
        val wanted = lookedUp(term(english))
        return (row.glosses + listOfNotNull(row.plainMeaning)).any { gloss ->
            NOTE.replace(gloss.lowercase(), "").split(',', ';').any { LEAD.replace(it.trim().trimEnd('.', '!'), "").trim() in wanted }
        }
    }

    /** [term] and, where the two differ, its other English spelling. */
    fun spellings(term: String): List<String> =
        (listOf(term) + SPELLINGS.mapNotNull { (british, american) -> if (term == british) american else if (term == american) british else null }).distinct()

    /** "keys" to "key": the dictionary explains the singular. Null when [term] is not a plural. */
    fun singular(term: String): String? = IRREGULAR[term] ?: when {
        term.length < 4 || !term.endsWith("s") || term.endsWith("ss") || term.endsWith("us") || term.endsWith("is") -> null
        term.endsWith("ies") -> term.dropLast(3) + "y"
        Regex("(?:ch|sh|x|ss)es$").containsMatchIn(term) -> term.dropLast(2)
        else -> term.dropLast(1)
    }

    /** Every word worth looking up for [term]. */
    fun lookedUp(term: String): List<String> = (spellings(term) + singular(term)?.let(::spellings).orEmpty()).distinct()

    /** Whether [query] asks for a verb: "to go". */
    fun asksForVerb(query: String): Boolean = query.trim().lowercase().startsWith("to ")

    fun rank(term: String, rows: List<LemmaRow>, verb: Boolean = false): List<LemmaRow> {
        val exact = spellings(term)
        val terms = lookedUp(term).map { it to Regex("(?<![a-z])" + Regex.escape(it) + "(?![a-z])") }
        return rows.distinctBy { it.id }
            .map { row -> row to terms.minOf { (t, whole) -> distance(t, whole, row, verb) + if (t in exact) 0.0 else SINGULAR } }
            .filter { it.second < NO_MATCH }
            .sortedBy { (row, distance) -> distance * 0.7 + log10(rankOf(row).toDouble()) * 0.8 }
            .map { it.first }
    }

    /** A set phrase ("per favore") has no rank of its own, which does not make it rare. */
    private fun rankOf(row: LemmaRow): Int = (row.freqRank ?: if (' ' in row.lemma) 1_000 else 100_000).coerceAtLeast(1)

    /** 0 when the first meaning is [term] itself; more for later meanings, for mentions inside a longer one and for the wrong kind of word. */
    private fun distance(term: String, whole: Regex, row: LemmaRow, verb: Boolean): Double {
        val everyday = row.plainMeaning?.let { found(term, whole, it.split(';').map(String::trim), verb, row) } ?: NO_MATCH
        val listed = found(term, whole, row.glosses, verb, row)
        return when {
            everyday < NO_MATCH -> minOf(everyday - EVERYDAY, listed)
            row.plainMeaning != null -> listed + NOT_EVERYDAY
            else -> listed
        }
    }

    private fun found(term: String, whole: Regex, glosses: List<String>, verb: Boolean, row: LemmaRow): Double {
        var best = NO_MATCH
        val otherKind = if ((row.pos == "verb") == verb) 0.0 else OTHER_KIND
        glosses.forEachIndexed { sense, gloss ->
            NOTE.replace(gloss.lowercase(), "").split(',').forEachIndexed { i, raw ->
                val meaning = LEAD.replace(raw.trim().trimEnd('.', '!'), "").trim()
                val place = (if (sense > 0) 1.0 else 0.0) + (if (i > 0) 0.5 else 0.0) + (if (sense > 2) 1.0 else 0.0)
                val found = when {
                    meaning == term -> place + otherKind
                    // "Sorry", "hungry": Italian often says it with a verb.
                    !verb && row.pos == "verb" && BE.replace(meaning, "") == term -> place + 0.5
                    whole.containsMatchIn(meaning) -> MENTION + otherKind + (if (sense > 0) 1.0 else 0.0)
                    else -> NO_MATCH
                }
                if (found < best) best = found
            }
        }
        return best
    }
}
