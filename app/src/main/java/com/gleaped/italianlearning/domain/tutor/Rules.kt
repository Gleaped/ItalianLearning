package com.gleaped.italianlearning.domain.tutor

/** The small closed sets behind [MistakeExplainer]: articles, joined prepositions, pronouns, verbs with their preposition. */
internal object Rules {
    /** Article → feminine, plural; null where the form serves both genders. */
    val ARTICLES: Map<String, Agreement> = mapOf(
        "il" to Agreement(false, false), "lo" to Agreement(false, false), "la" to Agreement(true, false), "l'" to Agreement(null, false),
        "i" to Agreement(false, true), "gli" to Agreement(false, true), "le" to Agreement(true, true),
        "un" to Agreement(false, false), "uno" to Agreement(false, false), "una" to Agreement(true, false), "un'" to Agreement(true, false),
    )
    private val INDEFINITE = setOf("un", "uno", "una", "un'")
    fun sameSeries(a: String, b: String) = (a in INDEFINITE) == (b in INDEFINITE)
    fun isIndefinite(a: String) = a in INDEFINITE

    val SIMPLE_PREPOSITIONS = setOf("di", "a", "da", "in", "con", "su", "per", "tra", "fra")
    private val JOINED_STEMS = mapOf("di" to "de", "a" to "a", "da" to "da", "in" to "ne", "su" to "su")
    private val JOINED_ENDS = mapOf("il" to "l", "lo" to "llo", "la" to "lla", "l'" to "ll'", "i" to "i", "gli" to "gli", "le" to "lle")

    /** "della" → di + la. */
    val JOINED: Map<String, Pair<String, String>> = buildMap {
        for ((prep, stem) in JOINED_STEMS) for ((article, end) in JOINED_ENDS) put(stem + end, prep to article)
        put("col", "con" to "il")
        put("coi", "con" to "i")
    }

    fun prepositionOf(word: String): String? = when (word) {
        "d'" -> "di"
        "ad" -> "a"
        in SIMPLE_PREPOSITIONS -> word
        else -> JOINED[word]?.first
    }

    fun articleOf(word: String): String? = if (word in ARTICLES) word else JOINED[word]?.second

    private const val VOWELS = "aeiouàèéìòóù"

    enum class Start { VOWEL, SPECIAL, PLAIN }

    /** How a word begins, which decides between il, lo and l'. */
    fun startOf(word: String): Start {
        val w = word.lowercase()
        if (w.isEmpty()) return Start.PLAIN
        val two = w.take(2)
        return when {
            w[0] == 'i' && w.length > 1 && w[1] in VOWELS -> Start.SPECIAL
            w[0] in VOWELS || w[0] == 'h' -> Start.VOWEL
            w[0] == 'z' || w[0] == 'x' || w[0] == 'y' -> Start.SPECIAL
            two == "gn" || two == "ps" || two == "pn" -> Start.SPECIAL
            w[0] == 's' && w.length > 1 && w[1] !in VOWELS -> Start.SPECIAL
            else -> Start.PLAIN
        }
    }

    /** What each object pronoun stands for. */
    val PRONOUNS: Map<String, String> = mapOf(
        "l'" to "him, her or it, before a vowel", "c'" to "there, before a vowel", "m'" to "me, before a vowel", "t'" to "you, before a vowel",
        "mi" to "me, to me", "ti" to "you, to you", "ci" to "us, there, or to it", "vi" to "you (plural), to you",
        "si" to "himself, herself, themselves", "lo" to "him or it, the direct object", "la" to "her or it, the direct object",
        "li" to "them, masculine, the direct object", "le" to "them (feminine, direct) or to her", "gli" to "to him, to them",
        "ne" to "of it, of them, some", "me" to "me (before lo, la, ne)", "te" to "you (before lo, la, ne)",
        "glielo" to "it to him, her or them", "gliela" to "it (feminine) to him, her or them", "gliene" to "some of it to him, her or them",
    )

    /** What a pronoun becomes before lo, la, li, le and ne. */
    val BEFORE_LO = mapOf("mi" to "me", "ti" to "te", "ci" to "ce", "vi" to "ve", "si" to "se")

    /** States Italian has rather than is: "ho fame". */
    val HAVE = setOf("fame", "sete", "sonno", "freddo", "caldo", "paura", "fretta", "ragione", "torto", "bisogno", "voglia", "anni", "vergogna", "fortuna")

    val HOURS = setOf("due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove", "dieci", "undici", "dodici", "tredici", "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove", "venti", "ventuno", "ventidue", "ventitré")

    /** Adverbs that stand between the helper and its participle. */
    val BETWEEN = setOf("già", "mai", "ancora", "sempre", "appena", "più", "anche", "proprio", "poi", "quasi", "tutti", "tutto")

    /** Verbs with the preposition they take before an infinitive or a noun, where English gives no clue. */
    val GOVERNMENT: Map<String, Set<String>> = buildMap {
        fun all(prep: String, vararg verbs: String) = verbs.forEach { merge(it, setOf(prep)) { a, b -> a + b } }
        all("a", "cominciare", "iniziare", "continuare", "riuscire", "aiutare", "provare", "imparare", "insegnare", "abituarsi", "costringere", "invitare", "obbligare", "partecipare", "rinunciare", "assistere", "telefonare", "somigliare", "assomigliare", "tenere", "giocare", "convincere")
        all("di", "finire", "smettere", "cercare", "decidere", "sperare", "dimenticare", "dimenticarsi", "ricordarsi", "accorgersi", "fidarsi", "innamorarsi", "trattarsi", "permettere", "promettere", "evitare", "tentare", "rifiutare", "vergognarsi", "pentirsi", "rendersi", "occuparsi", "lamentarsi", "stancarsi")
        all("da", "dipendere", "allontanarsi", "derivare")
        all("su", "contare", "scommettere")
        all("con", "arrabbiarsi", "congratularsi", "litigare")
    }

    /** What a tense is for, in a few words. */
    val USE: Map<String, String> = mapOf(
        "indicativo presente" to "what happens now or usually",
        "indicativo imperfetto" to "how things were or used to be",
        "indicativo passato prossimo" to "a finished event",
        "indicativo passato remoto" to "a finished event in written narration",
        "indicativo futuro semplice" to "what will happen",
        "indicativo futuro anteriore" to "what will already have happened",
        "indicativo trapassato prossimo" to "what had happened before another past event",
        "condizionale presente" to "“would”",
        "condizionale passato" to "“would have”",
        "imperativo" to "telling someone to do something",
    )

    /** The compound tense an auxiliary in each simple tense builds. */
    val COMPOUND: Map<String, String> = mapOf(
        "indicativo presente" to "indicativo passato prossimo",
        "indicativo imperfetto" to "indicativo trapassato prossimo",
        "indicativo futuro semplice" to "indicativo futuro anteriore",
        "indicativo passato remoto" to "indicativo trapassato remoto",
        "congiuntivo presente" to "congiuntivo passato",
        "congiuntivo imperfetto" to "congiuntivo trapassato",
        "condizionale presente" to "condizionale passato",
    )

    /** Grammatica topic for each tense. */
    val TOPIC: Map<String, String> = mapOf(
        "indicativo presente" to "presente", "indicativo imperfetto" to "imperfetto", "indicativo passato prossimo" to "passato-prossimo",
        "indicativo trapassato prossimo" to "trapassato-prossimo", "indicativo passato remoto" to "passato-remoto",
        "indicativo futuro semplice" to "futuro-semplice", "indicativo futuro anteriore" to "futuro-anteriore",
        "condizionale presente" to "condizionale-presente", "condizionale passato" to "condizionale-passato",
        "congiuntivo presente" to "congiuntivo-presente", "congiuntivo passato" to "congiuntivo-passato",
        "congiuntivo imperfetto" to "congiuntivo-imperfetto", "congiuntivo trapassato" to "congiuntivo-trapassato",
        "imperativo" to "imperativo", "infinito" to "modi-indefiniti", "gerundio" to "modi-indefiniti", "participio passato" to "passato-prossimo",
    )

    /** Words that ask for the congiuntivo by themselves. */
    val CONJUNCTIONS = listOf(
        "prima che", "a meno che", "a condizione che", "nel caso che", "senza che", "nonostante", "malgrado", "sebbene", "benché", "affinché", "purché",
        "qualora", "come se", "chiunque", "ovunque", "dovunque", "qualunque", "qualsiasi", "magari",
    )

    /** Pairs English speakers mix up, by base form. The key is the word that belongs there and the one written instead. */
    private val PAIRS: Map<Set<String>, String> = mapOf(
        setOf("sapere", "conoscere") to "Sapere is to know a fact or how to do something; conoscere is to know a person or a place.",
        setOf("essere", "stare") to "Essere says what something is or where it is; stare is for how you are, staying, and stare + gerundio.",
        setOf("sentire", "ascoltare") to "Sentire is to hear; ascoltare is to listen on purpose.",
        setOf("vedere", "guardare") to "Vedere is to see; guardare is to look at or watch.",
        setOf("portare", "prendere") to "Portare is to bring or take somewhere; prendere is to get or pick up.",
        setOf("tornare", "restituire") to "Tornare is to go back; restituire is to give something back.",
        setOf("bene", "buono") to "Bene goes with a verb (how); buono goes with a noun (what kind).",
        setOf("male", "cattivo") to "Male goes with a verb (how); cattivo goes with a noun (what kind).",
        setOf("meglio", "migliore") to "Meglio is “better” with a verb; migliore is “better” with a noun.",
        setOf("peggio", "peggiore") to "Peggio is “worse” with a verb; peggiore is “worse” with a noun.",
        setOf("suonare", "giocare") to "You suonare an instrument and giocare a sport or a game.",
        setOf("dire", "parlare") to "Dire is to say something; parlare is to speak or talk.",
        setOf("dire", "raccontare") to "Dire is to say; raccontare is to tell a story.",
        setOf("andare", "venire") to "Andare is to go there; venire is to come to where the speaker or listener is.",
        setOf("imparare", "insegnare") to "Imparare is to learn; insegnare is to teach.",
        setOf("sperare", "aspettare") to "Sperare is to hope; aspettare is to wait.",
        setOf("spendere", "passare") to "You spendere money but passare time.",
        setOf("spendere", "trascorrere") to "You spendere money but trascorrere time.",
        setOf("mentre", "durante") to "Mentre comes before a verb; durante comes before a noun.",
        setOf("che", "cui") to "After a preposition the relative is cui; without one it is che.",
        setOf("che", "chi") to "Che is that, which or what; chi is who, or the people who.",
        setOf("potere", "sapere") to "Potere is can as in “be able or allowed to”; sapere is can as in “know how to”.",
        setOf("uscire", "lasciare") to "Uscire is to go out; lasciare is to leave something or someone.",
        setOf("uscire", "partire") to "Uscire is to go out; partire is to set off on a journey.",
        setOf("ancora", "già") to "Ancora is still or yet; già is already.",
        setOf("perché", "come") to "Perché is why; come is how.",
        setOf("cercare", "guardare") to "Cercare is to look for; guardare is to look at.",
        setOf("chiedere", "domandare") to "Both mean to ask, but chiedere is the everyday one and the one for asking for something.",
        setOf("sembrare", "guardare") to "Sembrare is to look or seem; guardare is to look at.",
        setOf("qualche", "alcuni") to "Qualche takes a singular noun; alcuni and alcune take a plural.",
        setOf("libreria", "biblioteca") to "Libreria is a bookshop; biblioteca is a library.",
        setOf("parente", "genitore") to "Parenti are relatives; genitori are parents.",
        setOf("fattoria", "fabbrica") to "Fattoria is a farm; fabbrica is a factory.",
        setOf("attualmente", "in realtà") to "Attualmente is currently; actually is in realtà.",
    )

    fun pair(a: String, b: String): String? = PAIRS[setOf(a, b)]

    /** Family words that drop the article after a singular possessive. */
    val FAMILY = setOf("madre", "padre", "fratello", "sorella", "figlio", "figlia", "zio", "zia", "nonno", "nonna", "marito", "moglie", "cugino", "cugina", "nipote", "cognato", "cognata", "suocero", "suocera")
    val POSSESSIVES = setOf(
        "mio", "mia", "miei", "mie", "tuo", "tua", "tuoi", "tue", "suo", "sua", "suoi", "sue",
        "nostro", "nostra", "nostri", "nostre", "vostro", "vostra", "vostri", "vostre", "loro",
    )
}
