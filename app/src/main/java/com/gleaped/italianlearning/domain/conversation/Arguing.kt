package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/**
 * What holding an opinion takes, whatever it is about: a reason, an example, granting the other a point without giving
 * in, and an idea of what to do. [asks] is what the other person says to get it; for a concession the topic has its own.
 */
enum class ArgueMove(val label: String, val english: String, val phrases: List<String>, val asks: List<String>) {
    REASON(
        "Una ragione", "Say why", listOf("perché…", "visto che…", "il motivo è che…"),
        listOf("E perché, secondo te?", "Dammi almeno una ragione."),
    ),
    EXAMPLE(
        "Un esempio", "Give an example", listOf("Per esempio, io…", "Una volta…", "Conosco una persona che…"),
        listOf("Fammi un esempio.", "Ma a te è mai successo?"),
    ),
    CONCESSION(
        "Sì, però…", "Grant a point, then turn it", listOf("È vero che…, ma…", "Hai ragione, però…", "Capisco, però…"),
        emptyList(),
    ),
    PROPOSAL(
        "Una proposta", "Say what you would do", listOf("Si potrebbe…", "Basterebbe…", "Sarebbe meglio…"),
        listOf("E allora tu che cosa proponi?", "E tu, come faresti?"),
    ),
}

/** Somebody with an opinion, for "Non sono d'accordo". */
data class Opinion(
    val id: String,
    val level: String,
    val partnerIsMan: Boolean,
    val partner: String,
    val thesis: String,
    val english: String,
    val opening: String,
    /** The learner's likely arguments, as beginnings of words, and the answer to each. */
    val rebuttals: List<Pair<List<String>, String>>,
    /** Something true that calls for "è vero, ma…". */
    val bait: String,
    /** The other gives way. */
    val ending: String,
    val models: List<String>,
)

data class ArgueReply(
    val lines: List<String>,
    /** The moves this turn made for the first time. */
    val made: Set<ArgueMove> = emptySet(),
    val over: Boolean = false,
    val slow: Boolean = false,
)

/**
 * "Non sono d'accordo": the other person says what they think and will not let go; the learner holds the opposite.
 * An app cannot judge an argument, but it can hear how one is made, and the other person asks for whatever is still
 * missing: a reason, an example, a "sì, però", a proposal. When all four are there, they give way.
 */
class ArguingEngine(val opinion: Opinion, private val lines: PartnerLines = PartnerLines(), private val random: Random = Random.Default) {
    private val _made = LinkedHashSet<ArgueMove>()
    val made: Set<ArgueMove> get() = _made
    private val used = HashSet<Int>()
    private val asked = HashMap<ArgueMove, Int>()
    private var doubts = DOUBTS.shuffled(random)
    private var turns = 0
    private var last = opinion.opening

    fun respond(alternatives: List<String>): ArgueReply {
        val said = alternatives.firstOrNull { it.isNotBlank() } ?: return ArgueReply(listOf(PARDON))
        val heard = Heard.of(said)
        if (Asides.asksToRepeat(heard)) return ArgueReply(listOf(last), slow = true)
        if (heard.tokens.size <= Asides.SHORT && Asides.says(heard, Asides.WAIT_REQUESTS)) return ArgueReply(listOf(lines.wait.random(random)))
        if (heard.isEnglish) return ArgueReply(listOf(lines.inItalian.random(random)))
        turns++
        val new = moves(said) - _made
        _made += new
        if (_made.size == ArgueMove.entries.size || turns >= MOST_TURNS) return ArgueReply(listOf(opinion.ending), new, over = true)
        val answer = opinion.rebuttals.indices.firstOrNull { it !in used && matches(opinion.rebuttals[it].first, heard.tokens) }
        val reply = ArrayList<String>()
        when {
            answer != null -> {
                used += answer
                reply += opinion.rebuttals[answer].second
            }
            new.isEmpty() && givesIn(heard) -> return said(listOf(TOO_EASY), new)
            new.isEmpty() && heard.tokens.size < FEW_WORDS -> return said(listOf(MORE), new)
            else -> doubts.firstOrNull()?.let {
                doubts = doubts.drop(1)
                reply += it
            }
        }
        reply += push()
        return said(reply, new)
    }

    /** Asks for the move that is missing and was asked for least. */
    private fun push(): String {
        val move = ArgueMove.entries.filter { it !in _made }.minBy { asked[it] ?: 0 }
        val n = asked[move] ?: 0
        asked[move] = n + 1
        return if (move == ArgueMove.CONCESSION) (if (n == 0) opinion.bait else GRANT_ME) else move.asks[n % move.asks.size]
    }

    private fun said(reply: List<String>, new: Set<ArgueMove>): ArgueReply {
        last = reply.joinToString(" ")
        return ArgueReply(reply, new)
    }

    private fun matches(clues: List<String>, tokens: List<String>) = clues.any { clue ->
        val plain = AnswerNormalizer.tokens(clue.removePrefix("=")).joinToString("")
        tokens.any { if (clue.startsWith("=")) it == plain else it.startsWith(plain) }
    }

    /** "Sì, hai ragione", and nothing more. */
    private fun givesIn(heard: Heard) = Asides.says(heard, AGREEING) && !heard.isNegative

    companion object {
        /** After so many turns the talk ends, whatever is still missing. */
        private const val MOST_TURNS = 8
        private const val FEW_WORDS = 4

        private const val PARDON = "Come, scusa?"
        const val TOO_EASY = "Così è troppo facile! Non c'è proprio niente che diresti contro?"
        const val MORE = "Tutto qui? Spiegati meglio."
        const val GRANT_ME = "Su questo punto, almeno, mi darai ragione."
        private val DOUBTS = listOf("Mah, non mi convinci.", "Può darsi.", "Dici?", "Non la vedo così.")

        /** What any of them may say. */
        val common: List<String> = DOUBTS + listOf(PARDON, TOO_EASY, MORE, GRANT_ME) + ArgueMove.entries.flatMap { it.asks }

        private val AGREEING = listOf("hai ragione", "sono d'accordo", "è vero", "anche secondo me", "certo", "esatto")
        private val BUT = Regex("(?<!\\p{L})(ma|però|tuttavia|eppure|comunque|invece|ciò non toglie|d'altra parte|detto questo)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val GRANT = Regex(
            "(?<!\\p{L})(è vero|hai ragione|avrai ragione|capisco|certo|d'accordo|può darsi|può essere|ammetto|ammetterò|concedo|ammesso|innegabile|" +
                "non nego|non dico|è giusto|giusto|sarà|sì|lo so|va bene|vero)(?!\\p{L})",
            RegexOption.IGNORE_CASE,
        )
        private val ALTHOUGH = Regex("(?<!\\p{L})(anche se|nonostante|sebbene|benché|pur)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val WHY = Regex(
            "(?<!\\p{L})(perché|perchè|siccome|poiché|visto che|dato che|dal momento che|il motivo|la ragione|per questo|grazie a)(?!\\p{L})",
            RegexOption.IGNORE_CASE,
        )
        private val INSTANCE = Regex(
            "(?<!\\p{L})(per esempio|ad esempio|un esempio|una volta|conosco|conoscevo|mi è (successo|capitato)|ci è (successo|capitato)|quando ero|" +
                "(l'anno|il mese|la settimana|l'estate) scors[oa]|ieri|pensa a[li]?|come quando|a casa mia|nel mio paese|da noi|" +
                "(mi[oa]|un mio|una mia|il mio|la mia|i miei|le mie) (amic|sorell|fratell|cugin|figli|padre|madre|nonn|zi[oa]|colleg|vicin|ragazz|marit|mogli|genitor)\\p{L}*)",
            RegexOption.IGNORE_CASE,
        )
        private val IDEA = Regex(
            "(?<!\\p{L})(si potrebbe|si potrebbero|si può|si possono|potremmo|potresti|potrebbe|potrebbero|possiamo|puoi|bisognerebbe|bisogna|basterebbe|basta|" +
                "sarebbe (meglio|bello|giusto|utile)|è meglio|meglio|dovrebbe|dovrebbero|dovremmo|dovresti|propongo|proporrei|facciamo|perché non|io farei|prova a|proviamo)(?!\\p{L})",
            RegexOption.IGNORE_CASE,
        )

        /** How [text] argues. */
        fun moves(text: String): Set<ArgueMove> = buildSet {
            val t = text.replace('’', '\'')
            val question = t.trim().endsWith("?")
            if (WHY.containsMatchIn(t) && !question) add(ArgueMove.REASON)
            if (INSTANCE.containsMatchIn(t)) add(ArgueMove.EXAMPLE)
            val grant = GRANT.find(t)
            if (ALTHOUGH.containsMatchIn(t) || (grant != null && BUT.find(t, grant.range.last) != null)) add(ArgueMove.CONCESSION)
            if (IDEA.containsMatchIn(t)) add(ArgueMove.PROPOSAL)
        }

        fun parse(raw: String): List<Opinion> {
            val out = ArrayList<Opinion>()
            var head = emptyList<String>()
            val body = ArrayList<List<String>>()
            fun close() {
                fun of(tag: String) = body.filter { it[0] == tag }.map { it.drop(1) }
                if (head.size == 6 && of("o").size == 1 && of("c").size == 1 && of("e").size == 1) {
                    out += Opinion(
                        head[0], head[1], head[2] == "man", head[3], head[4], head[5], of("o")[0][0],
                        of("r").filter { it.size == 2 }.map { (clues, answer) -> clues.split(' ') to answer },
                        of("c")[0][0], of("e")[0][0], of("m").map { it[0] },
                    )
                }
                body.clear()
            }
            raw.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
                val f = line.split('|').map { it.trim() }
                if (line.startsWith("=")) {
                    close()
                    head = f.toMutableList().also { it[0] = it[0].drop(1) }
                } else {
                    body += f
                }
            }
            close()
            return out
        }

        /** The opinion to argue with: one due again, or a new one at the learner's level or near it. */
        fun pick(all: List<Opinion>, level: String, memory: Map<String, ItemMemory>, today: Long, random: Random = Random.Default): Opinion? =
            DrillMemory.pick(all.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, 1, random).firstOrNull()
    }
}
