package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/**
 * A move in a conversation. [task] asks the learner for it, [use] says what the phrases do, and [says] are the usual
 * ones. [more]: words of one's own the move needs beside the phrase, since "non sono d'accordo" alone ends a talk.
 */
enum class MoveKind(val id: String, val italian: String, val task: String, val use: String, val more: Int, says: String) {
    AGREE(
        "agree", "Dai ragione", "Agree, and add something of your own", "to agree", 2,
        "hai ragione/ha ragione/avete ragione/hai proprio ragione/hai perfettamente ragione/darti ragione/sono d'accordo/siamo d'accordo/d'accordissimo/pienamente d'accordo/" +
            "completamente d'accordo/e vero/e proprio vero/e proprio cosi/proprio cosi/esatto/esattamente/anch'io/anche secondo me/la penso come te/la penso cosi anch'io/" +
            "lo penso anch'io/infatti/verissimo/giusto/certo/hai detto bene/anche per me",
    ),
    DISAGREE(
        "disagree", "Non sei d'accordo", "Disagree, politely, and say why", "to disagree", 2,
        "non sono d'accordo/non sono del tutto d'accordo/non sono tanto d'accordo/non sono molto d'accordo/non sono completamente d'accordo/non la penso cosi/non la penso come te/" +
            "non credo/non direi/non penso/dipende/mah/capisco pero/capisco ma/si pero/si ma/hai ragione pero/hai ragione ma/pero/non e vero/non e sempre vero/non sempre/io invece/" +
            "invece secondo me/secondo me invece/secondo me no/secondo me non/un po' esagerato/fino a un certo punto/il tuo punto di vista/io preferisco/per me no/per me non/non mi sembra/non mi pare",
    ),
    TIME(
        "time", "Prendi tempo", "Buy a moment: say something while you think", "to buy time", 0,
        "fammi pensare/mi faccia pensare/fammi riflettere/bella domanda/buona domanda/domanda difficile/ci devo pensare/devo pensarci/che ci penso/ci penso/vediamo/dunque/allora/" +
            "un attimo/un momento/un secondo/aspetta/aspetti/come dire/diciamo/cioe/insomma/mah/beh/boh/cosi su due piedi/su due piedi/non saprei/domanda da un milione/che domanda",
    ),
    CLARIFY(
        "clarify", "Non hai capito", "You didn't get it: ask what they mean", "to ask what somebody means", 0,
        "in che senso/che cosa intendi/cosa intendi/che cosa intende/cosa intende/che cosa vuol dire/cosa vuol dire/che vuol dire/che cosa vuoi dire/cosa vuoi dire/che vuoi dire/che cosa significa/" +
            "cosa significa/che significa/non ho capito/non capisco/non ti seguo/non la seguo/cioe/puoi spiegarmi/puoi spiegarmelo/puo spiegarmi/puo spiegarmelo/mi spieghi/mi puoi spiegare/mi puo spiegare/" +
            "potresti spiegarti/spiegarti meglio/spiegarmi meglio/che cos'e/cos'e/cosa sarebbe/in altre parole/come scusa/come scusi/fammi capire",
    ),
    CHECK(
        "check", "Controlla di aver capito", "Say it back to be sure you got it", "to check that you understood", 2,
        "quindi/allora/dunque/se ho capito bene/se ho ben capito/ho capito bene/cioe/in pratica/in sostanza/in altre parole/vuoi dire che/vuole dire che/mi stai dicendo/mi sta dicendo/" +
            "stai dicendo che/sta dicendo che/ricapitolando/fammi capire/giusto/insomma",
    ),
    DECLINE(
        "decline", "Di' di no", "Say no, kindly, with a reason", "to say no kindly", 2,
        "mi dispiace/mi spiace/purtroppo/mi piacerebbe/mi sarebbe piaciuto/vorrei ma/ti ringrazio/la ringrazio/grazie ma/no grazie/grazie pero/grazie sono a posto/volentieri ma/volentieri pero/preferisco di no/" +
            "preferirei di no/non posso/non riesco/non ce la faccio/non me la sento/ho gia un impegno/un'altra volta/magari un'altra volta/sarebbe bello ma/e una bella idea ma/bella idea ma/peccato/sono onorato/sono onorata/" +
            "mi fa piacere/non e il mio genere/un po' troppo",
    ),
    BREAK(
        "break", "Interrompi", "Break in, politely, before they go on", "to break in", 1,
        "scusa/scusi/scusate/mi scusi/scusami/ti interrompo/la interrompo/vi interrompo/posso dire/posso aggiungere/posso fare/posso farti/posso farle/posso intervenire/se posso/se mi permetti/se mi permette/" +
            "un attimo/un momento/un secondo/aspetta/aspetti/aspettate/fammi dire/mi faccia dire/fammi capire/fermati/si fermi/volevo dire/vorrei dire",
    ),
    CHANGE(
        "change", "Cambia discorso", "Change the subject without being rude", "to change the subject", 2,
        "a proposito/a questo proposito/cambiando argomento/cambiando discorso/cambiando completamente discorso/cambiamo argomento/cambiamo discorso/parliamo d'altro/parlando d'altro/tra l'altro/fra l'altro/senti/senta/" +
            "prima che mi dimentichi/prima che me ne dimentichi/basta parlare/lasciamo perdere/ah gia/mi e venuto in mente/mi viene in mente/ti volevo chiedere/ti volevo dire/volevo chiederti/volevo dirti/" +
            "invece dimmi/a parte questo/comunque",
    ),
    CLOSE(
        "close", "Saluta e vai", "You have to go: wrap up warmly", "to take your leave", 1,
        "devo andare/devo scappare/devo proprio andare/devo proprio scappare/ti devo lasciare/vi devo lasciare/la devo lasciare/ti devo salutare/devo salutarti/devo lasciarti/ti lascio/vi lascio/la lascio/ti saluto/vi saluto/la saluto/" +
            "si e fatto tardi/e tardi/e stato un piacere/e stato bello/ci sentiamo/ci vediamo/ci aggiorniamo/a presto/a domani/alla prossima/un'altra volta/la prossima volta/domani mi racconti/abbiamo finito/buona serata/buona giornata/" +
            "arrivederci/ora vado/adesso vado/io vado/mi aspettano/me ne vado/rimandiamo",
    ),
    KEEP(
        "keep", "Fallo parlare", "Keep them talking: be curious, ask one thing", "to keep somebody talking", 0,
        "davvero/sul serio/ah si/ah no/ma dai/ma va/racconta/raccontami/raccontaci/dimmi/dimmi tutto/come mai/e poi/e allora/e adesso/e com'e andata/com'e andata/com'e stato/com'era/com'e/che cosa e successo/cosa e successo/che e successo/" +
            "cos'e successo/in che senso/perche/chi era/chi e/chi/dove/quando/quanto/che cosa/cosa/oddio/che bello/incredibile/e tu/e lui/e lei",
    ),
    ;

    internal val phrases: List<List<String>> = says.split('/').map(AnswerNormalizer::tokens)

    companion object {
        fun of(id: String): MoveKind? = entries.firstOrNull { it.id == id }
    }
}

/** Something a person says, and the move the learner is to answer with. */
data class MoveLine(val id: String, val level: String, val kind: MoveKind, val line: String, val english: String, val models: List<String>)

enum class MoveFit {
    /** The move, with something of one's own in it. */
    FITS,

    /** Only the set phrase, where one adds something: "Non sono d'accordo." and nothing more. */
    BARE,

    /** Nothing the app knows for this move: the learner compares and decides. */
    UNSURE,
}

/** [other]: the move the answer made instead, when it is one of the others. */
data class MoveResult(val fit: MoveFit, val other: MoveKind? = null)

/**
 * "La tua mossa": somebody speaks and the learner makes one move back: agrees, breaks in, changes the subject. The
 * small phrases that steer a talk, asked for one at a time and at speed.
 */
object Moves {
    const val ROUND = 7

    fun parse(text: String): List<MoveLine> = text.lineSequence().mapNotNull { row ->
        if (row.isBlank() || row.startsWith("#")) return@mapNotNull null
        val p = row.split('|').map { it.trim() }
        if (p.size != 6) return@mapNotNull null
        val kind = MoveKind.of(p[2]) ?: return@mapNotNull null
        MoveLine(p[0], p[1], kind, p[3], p[4], p[5].split('/').map { it.trim() })
    }.toList()

    /** Lines due again first, then new ones near the learner's [level]; no two of one kind next to each other while there is a choice. */
    fun round(lines: List<MoveLine>, memory: Map<String, ItemMemory>, today: Long, level: String, random: Random = Random.Default): List<MoveLine> {
        // One of each kind before the second of any, so that a round is a mixture.
        val shuffled = lines.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }
        val seen = HashMap<MoveKind, Int>()
        val mixed = shuffled.map { it to seen.merge(it.kind, 1, Int::plus)!! }.sortedBy { it.second }.map { it.first }
        val left = DrillMemory.pick(mixed, { it.id }, memory, today, ROUND, random).toMutableList()
        val out = ArrayList<MoveLine>()
        while (left.isNotEmpty()) out += left.removeAt(left.indexOfFirst { it.kind != out.lastOrNull()?.kind }.coerceAtLeast(0))
        return out
    }

    fun check(said: String, line: MoveLine): MoveResult {
        val heard = AnswerNormalizer.tokens(said)
        val used = line.kind.phrases.filter { holds(heard, it) }.maxByOrNull { it.size }
            ?: return MoveResult(MoveFit.UNSURE, MoveKind.entries.firstOrNull { k -> k != line.kind && k != MoveKind.KEEP && k.phrases.any { it.size > 1 && holds(heard, it) } })
        // "Non sono d'accordo" holds "sono d'accordo", and says the opposite.
        if (line.kind == MoveKind.AGREE && MoveKind.DISAGREE.phrases.any { it.first() == "non" && holds(heard, it) }) return MoveResult(MoveFit.UNSURE, MoveKind.DISAGREE)
        return MoveResult(if (heard.size - used.size >= line.kind.more) MoveFit.FITS else MoveFit.BARE)
    }

    /** The best of what the recogniser may have heard. */
    fun check(heard: List<String>, line: MoveLine): Pair<String, MoveResult> =
        heard.map { it to check(it, line) }.minByOrNull { it.second.fit } ?: ("" to MoveResult(MoveFit.UNSURE))

    /** The words of [phrase] together; "capisco, però" may have a few words between: "capisco il tuo punto, però". */
    private fun holds(heard: List<String>, phrase: List<String>): Boolean {
        if (phrase.isEmpty()) return false
        if (heard.windowed(phrase.size).any { it == phrase }) return true
        val turn = phrase.size > 1 && phrase.last() in TURNS
        return turn && (0..heard.size - phrase.size + 1).any { at ->
            heard.subList(at, at + phrase.size - 1) == phrase.dropLast(1) && phrase.last() in heard.drop(at + phrase.size - 1).take(GAP)
        }
    }

    private val TURNS = setOf("ma", "pero")
    private const val GAP = 8
}
