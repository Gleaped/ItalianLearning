package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/**
 * What a piece of news asks for. [job] says it to the learner, [use] when its reactions are said, and [says] are the usual reactions. A phrase may
 * belong to several kinds ("auguri" for a birthday and before an exam).
 */
enum class ReactionKind(val id: String, val use: String, val job: String, says: String) {
    GOOD(
        "good", "for good news",
        "Good news: be glad with them.",
        "che bello/che bella/bellissimo/bellissima/bello/bella notizia/buona notizia/ottima notizia/complimenti/congratulazioni/" +
            "auguri/buon compleanno/bravo/brava/bravi/brave/bravissimo/bravissima/grande/fantastico/stupendo/splendido/meraviglioso/" +
            "magnifico/ottimo/benissimo/evviva/che meraviglia/che gioia/che fortuna/finalmente/te lo meriti/te lo sei meritato/" +
            "sono contento/sono contenta/sono felice/sono felicissimo/sono felicissima/mi fa piacere/beato te/beata te/beati voi/wow",
    ),
    BAD(
        "bad", "for a stroke of bad luck",
        "Bad luck: say you're sorry, or get cross with them.",
        "mi dispiace/mi spiace/peccato/che sfortuna/sfortuna/che rabbia/che disastro/che brutto/che brutta/brutta notizia/che tristezza/" +
            "che noia/che scocciatura/che seccatura/poverino/poverina/povero te/povera te/poveri voi/non ci voleva/coraggio/forza/" +
            "mannaggia/uffa/che ingiustizia/riguardati/riposati/guarisci presto/buona guarigione/non ti abbattere",
    ),
    HARD(
        "hard", "for something that really hurts",
        "Something that really hurts: mi dispiace, and few words. Che peccato would be too light.",
        "mi dispiace/mi spiace/ti abbraccio/un abbraccio/ti sono vicino/ti sono vicina/vi sono vicino/vi sono vicina/ci sono/coraggio/" +
            "forza/brutta notizia/che tristezza/se posso fare qualcosa/se hai bisogno/non ho parole/povero/povera/andra tutto bene",
    ),
    GRIEF(
        "grief", "after a death",
        "A death: mi dispiace tanto to a friend, condoglianze when it is more formal.",
        "mi dispiace/mi spiace/condoglianze/ti abbraccio/un abbraccio/ti sono vicino/ti sono vicina/vi sono vicino/vi sono vicina/" +
            "ci sono/se posso fare qualcosa/se hai bisogno/non ho parole/che tristezza",
    ),
    RELIEF(
        "relief", "when something could have gone badly",
        "It could have gone badly and didn't: meno male.",
        "meno male/menomale/per fortuna/che sollievo/grazie a dio/grazie al cielo/l'importante e che",
    ),
    LUCK(
        "luck", "before something difficult",
        "Something difficult is coming: wish them luck. The answer to in bocca al lupo is crepi! or viva il lupo!",
        "in bocca al lupo/buona fortuna/auguri/coraggio/forza/andra bene/andra tutto bene/andra benissimo/ce la fai/ce la farai/" +
            "vedrai/incrocio le dita/dita incrociate/non ti preoccupare/non preoccuparti/buon lavoro/tifo per te",
    ),
    ENJOY(
        "enjoy", "when something nice is about to start",
        "Something nice is about to start: wish them a good one, with buon or buona, or divertiti.",
        "buon viaggio/buone vacanze/buone ferie/buona vacanza/buon divertimento/divertiti/divertitevi/buona serata/buon appetito/" +
            "buona cena/buonanotte/buona notte/dormi bene/sogni d'oro/riposati/buon riposo/goditi/godetevi/godetevela/goditela",
    ),
    SORRY(
        "sorry", "to an apology",
        "An apology: tell them it doesn't matter. Prego answers grazie, not scusa.",
        "non fa niente/fa niente/non e niente/figurati/si figuri/non ti preoccupare/non preoccuparti/non si preoccupi/tranquillo/" +
            "tranquilla/nessun problema/non c'e problema/capita/puo capitare/succede/niente di grave/nessun disturbo/" +
            "acqua passata/non ci pensare/non importa/tutto a posto/ti perdono",
    ),
    KIND(
        "kind", "to a kindness or a compliment",
        "A kindness or a compliment: say thank you, and take it.",
        "grazie/ti ringrazio/la ringrazio/che gentile/troppo gentile/sei gentile/sei gentilissimo/sei gentilissima/non dovevi/" +
            "bel pensiero/che carino/che carina/sei un tesoro/sei un angelo/troppo buono/troppo buona",
    ),
    THANKS(
        "thanks", "when somebody thanks you",
        "Somebody thanks you: figurati and di niente sound friendlier than prego.",
        "prego/figurati/si figuri/di niente/di nulla/non c'e di che/e stato un piacere/un piacere/ci mancherebbe/quando vuoi/" +
            "nessun problema/non c'e problema/dovere",
    ),
    ODD(
        "odd", "when something surprises you",
        "Something surprising: show it.",
        "ma dai/no dai/davvero/sul serio/non ci credo/non ci posso credere/non e possibile/ma va/ma no/incredibile/pazzesco/ma pensa/" +
            "pensa un po/addirittura/caspita/accidenti/cavolo/mamma mia/oddio/scherzi/stai scherzando/mi prendi in giro/perbacco/" +
            "accipicchia/che storia/che strano/che coraggio/wow",
    ),
    ;

    internal val phrases: List<List<String>> = says.split('/').map(AnswerNormalizer::tokens)

    /** The other kinds whose phrases do as well for this news. */
    internal val alsoFine: Set<ReactionKind> by lazy {
        when (this) {
            GOOD, BAD, HARD, GRIEF, SORRY, THANKS, ODD -> emptySet()
            RELIEF, LUCK, ENJOY, KIND -> setOf(GOOD)
        }
    }

    /** The kinds whose phrases would sound wrong here. Between the two, the learner is asked. */
    internal val clashes: Set<ReactionKind> by lazy {
        when (this) {
            GOOD -> setOf(BAD, HARD, GRIEF, SORRY, THANKS)
            BAD -> setOf(GOOD, GRIEF, RELIEF, ENJOY, KIND, THANKS)
            HARD, GRIEF -> setOf(GOOD, BAD, GRIEF, RELIEF, ENJOY, KIND, THANKS)
            RELIEF -> setOf(GRIEF, SORRY, THANKS)
            LUCK, ENJOY -> setOf(GRIEF, SORRY, THANKS)
            SORRY -> setOf(GOOD, BAD, GRIEF, THANKS)
            KIND -> setOf(BAD, HARD, GRIEF)
            THANKS -> setOf(GOOD, BAD, GRIEF)
            ODD -> setOf(GRIEF, SORRY, THANKS)
        }
    }

    companion object {
        fun of(id: String): ReactionKind? = entries.firstOrNull { it.id == id }
    }
}

/** Something a person tells you, and two reactions that fit. */
data class NewsLine(
    val id: String,
    val level: String,
    val kind: ReactionKind,
    val line: String,
    val english: String,
    val models: List<String>,
)

enum class ReactionFit {
    /** A reaction people use for this kind of news. */
    FITS,

    /** Surprise alone ("Ma dai!"): right with nearly any news, though it does not say what you feel. */
    OPEN,

    /** A reaction for another kind of news: "Complimenti!" for a stolen bike. */
    CLASHES,

    /** Nothing the app knows: the learner compares and decides. */
    UNSURE,
}

/** [meant]: the kind of news the reaction belongs to, when it clashes. */
data class ReactionResult(val fit: ReactionFit, val meant: ReactionKind? = null)

/**
 * "Reagisci al volo": somebody tells you something and you react at once, the way a listener keeps a
 * conversation alive. The app only looks for the usual phrases, so it never marks a reaction it does not know
 * as wrong.
 */
object Reactions {
    const val ROUND = 8

    fun parse(text: String): List<NewsLine> = text.lineSequence().mapNotNull { row ->
        if (row.isBlank() || row.startsWith("#")) return@mapNotNull null
        val p = row.split('|').map { it.trim() }
        if (p.size != 6) return@mapNotNull null
        val kind = ReactionKind.of(p[2]) ?: return@mapNotNull null
        NewsLine(p[0], p[1], kind, p[3], p[4], p[5].split('/').map { it.trim() })
    }.toList()

    /** A round: lines due again first ([DrillMemory.pick]), then new ones, those near the learner's [level] first. */
    fun round(
        lines: List<NewsLine>,
        random: Random = Random.Default,
        size: Int = ROUND,
        memory: Map<String, ItemMemory> = emptyMap(),
        today: Long = 0,
        level: String = "C1",
    ): List<NewsLine> =
        DrillMemory.pick(lines.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, size, random)

    fun check(said: String, news: NewsLine): ReactionResult {
        val heard = AnswerNormalizer.tokens(said)
        fun uses(kind: ReactionKind) = kind.phrases.any { holds(heard, it) }
        val fine = news.kind.alsoFine + news.kind
        if (fine.any(::uses)) return ReactionResult(ReactionFit.FITS)
        news.kind.clashes.firstOrNull(::uses)?.let { return ReactionResult(ReactionFit.CLASHES, it) }
        val serious = news.kind == ReactionKind.HARD || news.kind == ReactionKind.GRIEF
        if (!serious && uses(ReactionKind.ODD)) return ReactionResult(ReactionFit.OPEN)
        return ReactionResult(ReactionFit.UNSURE)
    }

    /** The best of what the recogniser may have heard: any reading that fits counts. */
    fun check(heard: List<String>, news: NewsLine): Pair<String, ReactionResult> =
        heard.map { it to check(it, news) }.minByOrNull { it.second.fit.rank } ?: ("" to ReactionResult(ReactionFit.UNSURE))

    private val ReactionFit.rank: Int
        get() = when (this) {
            ReactionFit.FITS -> 0
            ReactionFit.OPEN -> 1
            ReactionFit.UNSURE -> 2
            ReactionFit.CLASHES -> 3
        }

    /** Without the microphone: one reaction that fits and two that would sound wrong, in any order. */
    fun choices(news: NewsLine, all: List<NewsLine>, random: Random = Random.Default): List<String> {
        val wrong = all.filter { it.kind != news.kind }.shuffled(random)
            .distinctBy { it.kind }
            .map { it.models.first() }
            .filter { check(it, news).fit == ReactionFit.CLASHES }
            .distinct()
            .take(2)
        return (wrong + news.models.first()).shuffled(random)
    }

    /** [phrase] word for word in [heard], unless "non" stands before it: "non sono contento" is not joy. */
    private fun holds(heard: List<String>, phrase: List<String>): Boolean =
        phrase.isNotEmpty() && (0..heard.size - phrase.size).any { at ->
            heard.subList(at, at + phrase.size) == phrase && (at == 0 || heard[at - 1] != "non")
        }
}
