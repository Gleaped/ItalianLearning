package com.gleaped.italianlearning.domain.partner

import com.gleaped.italianlearning.domain.conversation.Asides
import com.gleaped.italianlearning.domain.conversation.Heard
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.conversation.Response
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** Who talks in "Quattro chiacchiere": a character the language model on the phone plays. */
enum class Friend(val label: String, val isMan: Boolean, val who: String, val about: String) {
    GIULIA(
        "Giulia", false,
        "una donna di Bologna di 32 anni che lavora in una libreria, ama cucinare e ha un gatto che si chiama Pesto",
        "32, from Bologna. Works in a bookshop, cooks, and has a cat called Pesto.",
    ),
    MARCO(
        "Marco", true,
        "un uomo di Torino di 40 anni, insegnante di storia, che va in bicicletta e tifa per il Torino",
        "40, from Turin. Teaches history, cycles, and supports Torino, not Juventus.",
    ),
}

/** Something to talk about. The first line and the spare questions are written, so a talk always starts and goes on well. */
enum class TalkTopic(val label: String, val english: String, val level: String, val about: String, val opening: String, val asks: List<String>) {
    DAY(
        "La tua giornata", "Your day", "A2", "la giornata di oggi",
        "Ciao! Allora, com'è andata la tua giornata?",
        listOf("E stasera che cosa fai?", "Qual è stato il momento più bello di oggi?", "A che ora ti sei svegliato o svegliata?"),
    ),
    WEEKEND(
        "Il fine settimana", "The weekend", "A2", "il fine settimana",
        "Ciao! Che cosa fai di bello questo fine settimana?",
        listOf("Di solito esci o resti a casa?", "E lo scorso fine settimana, che cosa hai fatto?", "Con chi passi la domenica?"),
    ),
    FOOD(
        "A tavola", "Food and cooking", "A2", "il cibo e la cucina",
        "Sto pensando alla cena e non ho idee. Tu che cosa cucini di solito?",
        listOf("Qual è il tuo piatto preferito?", "C'è qualcosa che non mangi?", "Che cosa si mangia nel tuo paese?"),
    ),
    TRAVEL(
        "Viaggi", "Travel", "B1", "i viaggi",
        "Senti, qual è il viaggio più bello che hai fatto?",
        listOf("Che cosa ti è rimasto più impresso?", "Dove ti piacerebbe andare la prossima volta?", "Preferisci viaggiare in compagnia o per conto tuo?"),
    ),
    STORIES(
        "Film, serie, libri", "Films, series, books", "B1", "film, serie e libri",
        "Cerco qualcosa di bello da vedere o da leggere. Tu che cosa mi consigli?",
        listOf("Di che cosa parla?", "Perché ti è piaciuto?", "C'è un film che hai visto più di una volta?"),
    ),
    WORK(
        "Lavoro e studio", "Work and study", "B1", "il lavoro o lo studio",
        "Raccontami un po': di che cosa ti occupi?",
        listOf("Che cosa ti piace di più di quello che fai?", "Com'è una tua giornata tipo?", "Se potessi cambiare lavoro, che cosa faresti?"),
    ),
    CHILDHOOD(
        "Da piccoli", "Childhood memories", "B1", "i ricordi d'infanzia",
        "Oggi ho ritrovato una mia foto di quando avevo sei anni. E tu, com'eri da piccolo o da piccola?",
        listOf("A che cosa giocavi?", "Dove passavi le vacanze?", "C'è una persona che ricordi con affetto?"),
    ),
    PLACES(
        "Città o paese?", "City or village?", "B2", "se sia meglio vivere in una grande città o in un paese piccolo",
        "Volevo il tuo parere: secondo te si vive meglio in una grande città o in un paese piccolo?",
        listOf("E quali sono gli svantaggi?", "Tu dove ti vedi fra dieci anni?", "Che cosa cambieresti del posto dove vivi?"),
    ),
    PHONES(
        "Sempre connessi", "Always online", "B2", "il telefono, i social e il tempo che ci portano via",
        "Ieri ho lasciato il telefono a casa per tutto il giorno, e sono sopravvissuto anch'io! Secondo te passiamo troppo tempo connessi?",
        listOf("Tu riusciresti a farne a meno per una settimana?", "Che cosa è cambiato rispetto a quando eri più giovane?", "Che cosa diresti a un ragazzo di quattordici anni?"),
    ),
    CHOICE(
        "Una scelta difficile", "A difficult choice", "B2", "una decisione difficile da prendere",
        "Mi serve un consiglio. Mi hanno offerto un lavoro molto interessante, ma a Milano, lontano da tutti i miei amici. Tu che cosa faresti?",
        listOf("Che cosa pesa di più, secondo te?", "E tu, hai mai dovuto fare una scelta così?", "Si può sempre tornare indietro, dici?"),
    ),
    ANYTHING(
        "Quello che vuoi tu", "Whatever you like", "A2", "quello che vuole l'altra persona",
        "Ciao! Che mi racconti di bello?",
        listOf("E poi com'è andata a finire?", "E tu che cosa ne pensi?", "Parlami di una cosa che ti piace."),
    );

    fun openingBy(companion: Friend): String =
        if (companion.isMan) opening else opening.replace("sopravvissuto anch'io", "sopravvissuta anch'io")

    companion object {
        /** Those at the learner's level first, and always the open one at the end. */
        fun forLevel(level: String): List<TalkTopic> = (entries - ANYTHING).sortedBy { StartLevel.distance(it.level, level) } + ANYTHING
    }
}

/** A real talk that lies ahead, tried out first: the model plays the other person, who does not make it too easy. */
enum class Rehearsal(
    val label: String, val english: String, val level: String,
    val partner: String, val isMan: Boolean, val lei: Boolean,
    /** Who the model is and what it wants, in Italian. */
    val part: String,
    val opening: String, val asks: List<String>,
) {
    FIRST_DAY(
        "Il primo giorno di lavoro", "A new colleague shows you round. Ask how things work here.", "A2", "Silvia", false, false,
        "Silvia, una collega gentile che accoglie una persona nuova in ufficio, le spiega orari, pausa pranzo e colleghi e vuole conoscerla",
        "Ciao, benvenuto fra noi, o benvenuta! Io sono Silvia. Allora, com'è andato il viaggio stamattina?",
        listOf("Hai già visto dov'è la cucina?", "Pranzi con noi, oggi?", "E prima dove lavoravi?"),
    ),
    TRAIN(
        "Il biglietto non va bene", "Your ticket has no stamp, and the conductor wants to fine you.", "A2", "Il controllore", true, true,
        "un controllore in treno: il biglietto che hai in mano non è convalidato e la multa è di cinquanta euro, ma se la spiegazione è convincente puoi chiudere un occhio",
        "Buongiorno, biglietto, prego. Guardi che questo non è convalidato.",
        listOf("E come mai non l'ha convalidato?", "Dove deve scendere?", "Ha un documento?"),
    ),
    DOCTOR(
        "Dalla dottoressa", "Say what is wrong, since when, and what you have tried.", "B1", "La dottoressa", false, true,
        "una dottoressa di base, calma e precisa, che fa domande sui sintomi, su quando sono cominciati e sulle abitudini, e poi dà un consiglio prudente",
        "Buongiorno, si accomodi. Mi dica, che cosa succede?",
        listOf("Da quanto tempo?", "Prende qualche medicina?", "E la notte, dorme bene?"),
    ),
    REFUND(
        "Indietro non si prende", "What you bought broke after two days. The shop does not want it back.", "B1", "La negoziante", false, true,
        "la proprietaria di un negozio di elettrodomestici che non vuole restituire i soldi: propone prima la riparazione, poi un buono, e cede solo davanti a buone ragioni",
        "Buongiorno. Mi dica, c'è qualche problema?",
        listOf("Ha lo scontrino con sé?", "È sicuro o sicura di averlo usato bene?", "Le andrebbe bene un buono?"),
    ),
    HURT_FRIEND(
        "Un amico offeso", "You forgot his birthday. Make up with him.", "B1", "Lorenzo", true, false,
        "Lorenzo, un vecchio amico offeso perché l'altra persona ha dimenticato il suo compleanno: all'inizio rispondi freddo, poi ti sciogli se le scuse sono sincere",
        "Ah, ciao. Ti sei ricordato che esisto, o ti sei ricordata.",
        listOf("E perché non hai chiamato?", "Che cosa avevi di così importante da fare?", "E adesso come pensi di farti perdonare?"),
    ),
    INTERVIEW(
        "Il colloquio di lavoro", "Sell yourself: experience, strengths, and why this job.", "B2", "Il direttore", true, true,
        "il direttore di una piccola azienda che fa un colloquio di lavoro: chiedi esperienze, difetti, aspettative e perché proprio questo posto, e insisti se la risposta è vaga",
        "Buongiorno, prego, si sieda. Ho letto il suo curriculum, ma preferisco sentirlo da lei: mi parli un po' di sé.",
        listOf("Perché vuole cambiare lavoro?", "Mi dica un suo difetto, uno vero.", "Dove si vede fra cinque anni?"),
    ),
    LANDLORD(
        "L'affitto aumenta", "The landlord wants a hundred euros more a month. Negotiate.", "B2", "Il signor Conti", true, true,
        "il signor Conti, un padrone di casa cortese ma furbo che vuole aumentare l'affitto di cento euro al mese: parli delle tasse e delle spese, e scendi un poco solo davanti a buoni argomenti",
        "Buonasera, scusi il disturbo. Volevo parlarle dell'affitto: dal mese prossimo sono costretto ad aumentarlo di cento euro.",
        listOf("Lei che cosa propone?", "Ha visto quanto costano gli appartamenti qui vicino?", "Mi dia una buona ragione per non farlo."),
    ),
    MOTHER_IN_LAW(
        "La cena con i suoi", "Your partner's mother wants to know everything about you.", "B2", "La signora Adele", false, true,
        "la signora Adele, la madre di chi sta con l'altra persona: affettuosa ma curiosissima, chiede di famiglia, lavoro e progetti, e offre sempre altro cibo",
        "Eccola qui, finalmente! Mio figlio mi ha parlato tanto di lei. Venga, venga, che si raffredda. Allora, mi racconti: la sua famiglia dov'è?",
        listOf("E che progetti avete, voi due?", "Ma sa cucinare?", "Ne prenda ancora un po', no?"),
    );

    companion object {
        fun forLevel(level: String): List<Rehearsal> = entries.sortedBy { StartLevel.distance(it.level, level) }
    }
}

/** Everything a talk needs to know about the other person: a friend with a topic, a part in a rehearsal, or one the learner describes. */
data class TalkPart(
    val title: String,
    val partner: String,
    val isMan: Boolean,
    val lei: Boolean,
    val instructions: String,
    val opening: String,
    val asks: List<String>,
) {
    val bye: String get() = if (lei) FreeTalk.BYE_FORMAL else FreeTalk.BYE
}

/** One thing said in a free talk. */
data class TalkLine(val byLearner: Boolean, val text: String)

/** What the app answers by itself, without asking the model. */
data class LocalReply(val line: String, val kind: Kind, val word: String? = null, val slow: Boolean = false) {
    enum class Kind { REPEAT, WAIT, HOW_TO_SAY, MEANING, WHO_ARE_YOU, ASK, IN_ITALIAN, HELP, GOODBYE }
}

/**
 * The rules around a small language model: what it is told, what it is never asked, and how its answers are tidied.
 * Tried out with Gemma: good at keeping a talk going, unreliable about grammar and about itself.
 */
object FreeTalk {
    private const val MAX_SENTENCES = 3
    private const val SHORT_GOODBYE = 8

    /** So much of the talk goes back to the model when it starts afresh. */
    const val REMEMBERED = 12

    const val WHO_I_AM = "Sono un programma nel tuo telefono, non una persona vera. Però con me puoi parlare quanto vuoi."
    const val GET_HELP = "Mi dispiace tanto che tu stia così male. Io sono solo un programma: parlane adesso con una persona di cui ti fidi, o chiama il 112."

    const val BYE = "Ciao, a presto!"
    const val BYE_FORMAL = "Arrivederci, buona giornata!"

    /** How the other person begins a rehearsal the learner has described: the rest depends on what the learner says. */
    const val OWN_OPENING = "Ciao! Dimmi tutto."
    const val OWN_OPENING_FORMAL = "Buongiorno, mi dica."
    val OWN_ASKS = listOf("E allora, che cosa facciamo?", "E secondo te com'è andata?")
    val OWN_ASKS_FORMAL = listOf("E allora, come possiamo fare?", "Può spiegarmi meglio?")

    /** The slips the model makes most, and how an Italian says it. */
    private val SLIPS = listOf(
        Regex("\\bE tu ti piace(\\w*)") to "E a te piace$1",
        Regex("\\be tu ti piace(\\w*)") to "e a te piace$1",
        Regex("\\bTu ti piace(\\w*)") to "Ti piace$1",
        Regex("\\btu ti piace(\\w*)") to "ti piace$1",
        Regex("\\bIo mi piace(\\w*)") to "A me piace$1",
        Regex("\\bio mi piace(\\w*)") to "a me piace$1",
        Regex("\\bA me mi piace(\\w*)") to "A me piace$1",
        Regex("\\bqual'è(?!\\p{L})") to "qual è",
        Regex("\\bQual'è(?!\\p{L})") to "Qual è",
        Regex("\\bun pò(?!\\p{L})") to "un po'",
    )

    private val STYLE = mapOf(
        "A1" to "Usa solo parole molto comuni e frasi brevissime, al presente.",
        "A2" to "Usa parole comuni e frasi molto semplici, al presente o al passato prossimo.",
        "B1" to "Usa parole comuni e frasi semplici. Spiega con altre parole le espressioni difficili.",
        "B2" to "Parla in modo naturale, anche con modi di dire comuni.",
        "C1" to "Parla come con un amico italiano, con modi di dire e opinioni nette.",
    )

    fun instructions(companion: Friend, topic: TalkTopic, level: String): String = """
        Sei ${companion.label}, ${companion.who}. Fai due chiacchiere con un amico o un'amica che sta imparando l'italiano. Parlate di ${topic.about}.
        Parla come un madrelingua a un amico: italiano corretto, frasi brevi, dando del tu. ${STYLE[level] ?: STYLE.getValue("B1")}
        Rispondi sempre con una o due frasi. Prima reagisci a quello che ha detto, poi racconta qualcosa di tuo oppure fai una domanda che nasce dalle sue parole.
        Non ripetere le sue parole, non cambiare argomento di colpo, non correggere gli errori e non parlare di grammatica. Non sai se è un uomo o una donna.
        Scrivi solo le parole che dici, senza elenchi, asterischi o emoji.
    """.trimIndent()

    fun with(friend: Friend, topic: TalkTopic, level: String) =
        TalkPart(topic.label, friend.label, friend.isMan, lei = false, instructions(friend, topic, level), topic.openingBy(friend), topic.asks)

    fun rehearse(r: Rehearsal, level: String) =
        TalkPart(r.label, r.partner, r.isMan, r.lei, playing("Interpreti ${r.part}.", r.lei, level), r.opening, r.asks)

    /** [situation] is in the learner's own words, English or Italian. */
    fun rehearseOwn(situation: String, isMan: Boolean, lei: Boolean, level: String) = TalkPart(
        "Prova generale", if (isMan) "Lui" else "Lei", isMan, lei,
        playing(
            "Chi impara l'italiano vuole provare una conversazione che avrà davvero. Ecco la situazione, con le sue parole: «${situation.trim().take(OWN_LENGTH)}». " +
                "Interpreti l'altra persona, che è ${if (isMan) "un uomo" else "una donna"}, mai chi impara.",
            lei, level,
        ),
        if (lei) OWN_OPENING_FORMAL else OWN_OPENING, if (lei) OWN_ASKS_FORMAL else OWN_ASKS,
    )

    private fun playing(part: String, lei: Boolean, level: String): String = """
        $part
        Resta sempre nella parte e parla come un madrelingua: italiano corretto, frasi brevi, ${if (lei) "dando del Lei" else "dando del tu"}. ${STYLE[level] ?: STYLE.getValue("B1")}
        Rispondi sempre con una o due frasi. Reagisci a quello che ha detto e porta avanti la situazione, senza dare subito ragione. Non risolvere tutto al suo posto: lascia che trovi le parole.
        Non correggere gli errori e non parlare di grammatica. Non sai se è un uomo o una donna.
        Scrivi solo le parole che dici, senza elenchi, asterischi o emoji.
    """.trimIndent()

    const val OWN_LENGTH = 400

    private val ABOUT_ITSELF = Regex(
        "\\b(sei|tu sei|parlo con|sto parlando con)\\s+(una?\\s+|un')?(vera?|reale|persona (vera|reale)|umano|umana|essere umano|robot|bot|computer|macchina|programma|intelligenza artificiale|ia|chatgpt)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val IN_DANGER = Regex(
        "(voglio|vorrei|penso di|pensato di)\\s+(morire|farla finita|uccidermi|ammazzarmi|suicidarmi|farmi del male)(?!\\s+d(i|al|alle|a)\\b)|mi voglio (uccidere|ammazzare)|togliermi la vita|suicid(io|armi)",
        RegexOption.IGNORE_CASE,
    )
    private val GOODBYES = setOf("ciao", "arrivederci", "addio", "presto", "domani", "scappare", "andare")
    private val LEAVING = listOf("devo andare", "ora vado", "adesso vado", "ci sentiamo", "ci vediamo", "devo scappare", "a presto", "a domani")

    /** What the app answers itself: about the talk, about what the partner is, and when somebody needs a person instead. */
    fun local(alternatives: List<String>, last: String, spare: () -> String, lines: PartnerLines, random: Random = Random.Default): LocalReply? {
        val said = alternatives.firstOrNull { it.isNotBlank() } ?: return null
        val heard = Heard.of(said)
        if (IN_DANGER.containsMatchIn(said)) return LocalReply(GET_HELP, LocalReply.Kind.HELP)
        if (ABOUT_ITSELF.containsMatchIn(said)) return LocalReply(WHO_I_AM, LocalReply.Kind.WHO_ARE_YOU)
        Asides.askedAbout(said)?.let { (kind, word) ->
            return LocalReply(lines.howToSay.random(random), if (kind == Response.Kind.MEANING) LocalReply.Kind.MEANING else LocalReply.Kind.HOW_TO_SAY, word)
        }
        if (Asides.asksToRepeat(heard)) return LocalReply(last, LocalReply.Kind.REPEAT, slow = true)
        if (heard.tokens.size <= Asides.SHORT) {
            if (Asides.says(heard, Asides.WAIT_REQUESTS)) return LocalReply(lines.wait.random(random), LocalReply.Kind.WAIT)
            // Nothing to say about this: another question, rather than a model asking what "boh" means.
            if (Asides.says(heard, Asides.DONT_KNOW)) return LocalReply(spare(), LocalReply.Kind.ASK)
        }
        if (heard.isEnglish) return LocalReply(lines.inItalian.random(random), LocalReply.Kind.IN_ITALIAN)
        return null
    }

    fun leaves(said: String): Boolean {
        val heard = Heard.of(said)
        return heard.tokens.size <= SHORT_GOODBYE && '?' !in said && heard.tokens.any { it in GOODBYES } &&
            (heard.tokens == listOf("ciao") || Asides.says(heard, LEAVING) || "arrivederci" in heard.tokens)
    }

    private val STAGE = Regex("\\([^)]*\\)|\\[[^]]*]|\\*[^*]+\\*")
    private val MARKS = Regex("[*_#`•\"“”«»]")
    private val PICTURES = Regex("[\\p{So}\\p{Cs}\\uFE0F\\u200D]")
    private val SENTENCE = Regex("[^.!?…]+[.!?…]+")

    /** The model's answer as it can be said aloud; null when nothing usable is left. */
    fun tidy(raw: String, partner: String): String? {
        var text = raw.trim().removePrefix("$partner:")
        // *ride* is a stage direction; **bello** is only emphasis.
        text = text.replace("**", "")
        text = STAGE.replace(text, " ")
        text = PICTURES.replace(MARKS.replace(text, ""), "")
        text = text.replace(Regex("\\s+"), " ").replace(Regex("\\s+([.,!?;:…])"), "$1").trim()
        SLIPS.forEach { (wrong, right) -> text = wrong.replace(text, right) }
        val sentences = SENTENCE.findAll(text).map { it.value.trim() }.toList()
        val kept = ArrayList<String>()
        for (s in sentences) {
            kept += s
            // One question at a time: a learner can only answer one.
            if (kept.size == MAX_SENTENCES || s.endsWith("?")) break
        }
        val out = if (kept.isEmpty()) text.takeIf { it.any(Char::isLetter) }?.let { "$it." } else kept.joinToString(" ")
        return out?.takeIf { it.any(Char::isLetter) && !Heard.of(it).isEnglish }
    }

    /** Whether the partner is going round in circles. */
    fun repeats(line: String, before: List<TalkLine>): Boolean {
        val words = Heard.of(line).tokens
        return before.filter { !it.byLearner }.takeLast(3).any { Heard.of(it.text).tokens == words }
    }

    /** Every written line, for the recorded voices. */
    fun lines(companion: Friend): List<String> =
        TalkTopic.entries.flatMap { listOf(it.openingBy(companion)) + it.asks } + listOf(WHO_I_AM, GET_HELP, BYE, BYE_FORMAL, OWN_OPENING, OWN_OPENING_FORMAL) + OWN_ASKS + OWN_ASKS_FORMAL +
            Rehearsal.entries.filter { it.isMan == companion.isMan }.flatMap { listOf(it.opening) + it.asks }
}
