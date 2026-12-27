package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Somebody to get to know in "Fai tu le domande": here the learner asks and the other person answers. */
@Serializable
data class Person(
    val id: String,
    val name: String,
    val level: String,
    /** "woman" or "man". */
    val voice: String,
    /** The unit that teaches what these questions need. */
    val after: String = "",
    /** True when the learner should say Lei. */
    val lei: Boolean = false,
    /** Where you meet, in English. */
    val setting: String,
    val hello: String,
    /** The greeting when the two have talked before. */
    val again: String,
    /** Invites a question after the learner has only told something. */
    val invite: String,
    val bye: String,
    /** What there is to find out. */
    val facts: List<Fact>,
    /** Answers to questions beyond that. */
    val extra: List<Faq> = emptyList(),
) {
    val isMan: Boolean get() = voice != "woman"

    /** Every line the person may say. */
    val lines: List<String>
        get() = listOf(hello, again, invite, bye) + facts.flatMap { f -> f.say + listOfNotNull(f.back) } + extra.flatMap { it.say }
}

/** One thing to find out. */
@Serializable
data class Fact(
    /** What it is, in English: "where she lives". */
    val find: String,
    /** One good question for it. */
    val ask: String,
    /** Words of such a question; a word ending in * stands for all that begin so. */
    val match: List<String>,
    val say: List<String>,
    /** What the person asks the learner in return. */
    val back: String? = null,
)

/** What the person says to one turn of the learner. */
data class AskReply(
    val lines: List<String>,
    val kind: Kind,
    /** The fact this question brought out, the first time it does. */
    val found: Int? = null,
    val corrections: List<Correction> = emptyList(),
    val asked: String? = null,
    val slow: Boolean = false,
    /** The learner said tu to somebody who is Lei, or the other way round. */
    val wrongAddress: Boolean = false,
    val ended: Boolean = false,
) {
    enum class Kind { ANSWER, REACTION, UNKNOWN, REPEAT, WAIT, HOW_TO_SAY, MEANING, NOT_HEARD, GOODBYE }
}

/**
 * A talk in which the learner leads. In the scenes the partner asks and the learner answers; among people one also
 * has to ask, and choosing the question and putting it together is the harder half. Pure Kotlin.
 */
class AskingEngine(
    val person: Person,
    private val random: Random = Random.Default,
    private val lines: PartnerLines = PartnerLines(),
    private val metBefore: Boolean = false,
) {
    /** The facts found, by their place, and whether the learner saw the question first. */
    private val _found = LinkedHashMap<Int, Boolean>()
    val found: Map<Int, Boolean> get() = _found

    /** Questions of the learner's that got an answer. */
    var answered = 0
        private set
    private val shown = HashSet<Int>()
    private var last = ""
    private var askedBack = false
    private val _corrections = LinkedHashMap<String, Correction>()
    val corrections: List<Correction> get() = _corrections.values.toList()
    var ended = false
        private set

    val allFound: Boolean get() = _found.size == person.facts.size

    fun open(): String = (if (metBefore) person.again else person.hello).also { last = it }

    /** The learner looked at the question for fact [index]. */
    fun show(index: Int) {
        shown += index
    }

    fun respond(alternatives: List<String>): AskReply {
        val guesses = alternatives.map { Heard.of(it) }.filterNot { it.isEmpty }.take(MAX_GUESSES)
        if (guesses.isEmpty()) return AskReply(listOf("Come, scusi?".takeIf { person.lei } ?: "Come, scusa?"), AskReply.Kind.NOT_HEARD)
        val first = guesses.first()
        val slips = LearnerErrors.find(first.text)
        slips.forEach { _corrections.putIfAbsent(it.id, it) }
        fun reply(said: List<String>, kind: AskReply.Kind, found: Int? = null, slow: Boolean = false, wrongAddress: Boolean = false): AskReply {
            if (kind != AskReply.Kind.REPEAT) last = said.joinToString(" ")
            return AskReply(said, kind, found, slips, slow = slow, wrongAddress = wrongAddress)
        }
        Asides.askedAbout(alternatives.first())?.let { (kind, word) ->
            val mine = if (kind == Response.Kind.MEANING) AskReply.Kind.MEANING else AskReply.Kind.HOW_TO_SAY
            return AskReply(listOf(lines.howToSay.random(random)), mine, corrections = slips, asked = word)
        }
        if (Asides.asksToRepeat(first)) return AskReply(listOf(last), AskReply.Kind.REPEAT, corrections = slips, slow = true)

        // What the learner tells about themselves is no question, whatever words it shares with one: "abito a Londra".
        val asking = guesses.filterNot { tells(it) }
        answerTo(asking)?.let { (index, say, back) ->
            answered++
            askedBack = false
            val isNew = index != null && index !in _found
            if (isNew) _found[index!!] = index in shown
            // Only the first time: nobody asks "E tu?" twice.
            val more = back?.takeIf { isNew }
            if (more != null) askedBack = true
            return reply(listOfNotNull(say, more), AskReply.Kind.ANSWER, index.takeIf { isNew }, wrongAddress = addressSlip(asking.first()))
        }
        if (leaves(first)) return end(slips)
        if (first.tokens.size <= Asides.SHORT && Asides.says(first, Asides.WAIT_REQUESTS)) return AskReply(listOf(lines.wait.random(random)), AskReply.Kind.WAIT, corrections = slips)
        if (first.isQuestion && !tells(first)) {
            askedBack = false
            return reply(listOf(lines.dontKnow.random(random)), AskReply.Kind.UNKNOWN)
        }
        if (first.isEnglish) return reply(listOf(lines.inItalian.random(random)), AskReply.Kind.UNKNOWN)
        val feeling = if (first.isBadNews) lines.sorry else lines.neutral
        askedBack = false
        return reply(listOf(feeling.random(random), person.invite), AskReply.Kind.REACTION)
    }

    /** The person says goodbye. */
    fun end(slips: List<Correction> = emptyList()): AskReply {
        ended = true
        return AskReply(listOf(person.bye), AskReply.Kind.GOODBYE, corrections = slips, ended = true)
    }

    private fun leaves(heard: Heard): Boolean =
        heard.tokens.size <= SHORT_GOODBYE && heard.tokens.any { it in GOODBYES } && (answered > 0 || heard.tokens.none { it == "ciao" })

    private class Answer(val index: Int?, val say: String, val back: String?) {
        operator fun component1() = index
        operator fun component2() = say
        operator fun component3() = back
    }

    /** The answer whose words fit most of the question; something not yet found goes before the rest. */
    private fun answerTo(guesses: List<Heard>): Answer? {
        for (heard in guesses) {
            val facts = person.facts.mapIndexed { i, f -> Triple(score(heard.tokens, f.match) + (if (i !in _found) 0.1 else 0.0), i, f) }
            val fact = facts.filter { it.first >= 1 }.maxByOrNull { it.first }
            val extra = person.extra.map { score(heard.tokens, it.match) to it }.filter { it.first >= 1 }.maxByOrNull { it.first }
            if (extra != null && extra.first > (fact?.first ?: 0.0)) return Answer(null, extra.second.say.random(random), null)
            if (fact != null) return Answer(fact.second, fact.third.say.random(random), fact.third.back)
        }
        return null
    }

    /** The learner speaks of themselves and asks nothing. */
    private fun tells(heard: Heard): Boolean {
        if ('?' in heard.text) return false
        val start = heard.tokens.dropWhile { it in OPENERS }
        val words = if (start.firstOrNull() == "non") start.drop(1) else start
        if (words.firstOrNull() == "mi" && words.getOrNull(1) in REQUESTS) return false
        return words.firstOrNull() in FIRST_PERSON || (askedBack && !heard.isQuestion && start.none { it in SECOND_PERSON })
    }

    private fun addressSlip(heard: Heard): Boolean {
        val words = heard.tokens
        return if (person.lei) {
            words.any { it in SECOND_PERSON } || "tu" in words
        } else {
            "lei" in words && words.none { it in SECOND_PERSON } && words.any { it in LEI_VERBS }
        }
    }

    companion object {
        private const val MAX_GUESSES = 3
        private const val SHORT_GOODBYE = 8
        private val GOODBYES = setOf("ciao", "arrivederci", "arrivederla", "addio", "domani", "presto", "andare", "scappare")

        /** Said before the real beginning of an answer. */
        private val OPENERS = setOf("si", "no", "ah", "eh", "beh", "mah", "allora", "anche", "ma", "bello", "grazie", "piacere", "oh", "certo", "invece")
        private val FIRST_PERSON = setOf(
            "io", "ho", "sono", "mi", "abito", "vivo", "faccio", "studio", "vengo", "preferisco", "me", "vado", "gioco", "suono", "mio", "mia",
            "purtroppo", "ascolto", "guardo", "leggo", "adoro", "amo", "penso", "credo", "vorrei", "sto", "abbiamo", "siamo",
        )
        private val SECOND_PERSON = AnswerNormalizer.tokens(
            "sei hai ti fai abiti vivi lavori parli vieni mangi bevi prendi suoni giochi studi pensi vuoi puoi preferisci conosci dormi cucini vai stai " +
                "tuo tua tuoi tue avevi eri facevi vivevi andavi lavoravi cominci fumi produci coltivi vendi ascolti leggi guardi corri nuoti paghi",
        ).toSet()
        private val LEI_VERBS = setOf("ha", "abita", "vive", "fa", "lavora", "viene", "si", "le", "suo", "sua", "e", "era", "aveva", "parla", "mangia", "suona")

        /** Words of any question: they say little about which one it is. */
        private val VAGUE = AnswerNormalizer.tokens("cosa dove come quando quanto quanti quante perché fai faceva piace lavoro lavora lavori sei hai avevi pensato anni").toSet()

        /** "Mi racconti…", "mi può dire…": asks, though it starts with *mi*. */
        private val REQUESTS = AnswerNormalizer.tokens("racconti racconta raccontami dici dice dica dici può puoi parli parla spieghi spiega").toSet()

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(raw: String): List<Person> = json.decodeFromString(raw)

        /** Words of the best pattern found in [heard]; a word ending in * needs only its beginning. */
        fun score(heard: List<String>, patterns: List<String>): Double = patterns.maxOfOrNull { pattern ->
            val words = pattern.trim().split(Regex("[\\s']+")).map { w -> AnswerNormalizer.tokens(w.trimEnd('*')).joinToString("") to w.endsWith("*") }.filter { it.first.isNotEmpty() }
            if (words.isNotEmpty() && words.all { (w, open) -> heard.any { matches(it, w, open) } }) words.sumOf { (w, _) -> if (w.length <= 3 || w in VAGUE) 0.6 else 1.5 } + 0.4 else 0.0
        } ?: 0.0

        /** The same word, or for a long one a slip of a letter that is not its ending: "abiti" is not "abito". */
        private fun matches(heard: String, wanted: String, open: Boolean): Boolean = when {
            heard == wanted -> true
            open -> heard.startsWith(wanted)
            wanted.length < 7 -> false
            else -> heard.last() == wanted.last() && IntentMatch.wordMatches(heard, wanted)
        }

        /** Whom to meet next: at the learner's [level] or below, those due or new first, the highest level first among the new. */
        fun next(people: List<Person>, level: String, memory: Map<String, ItemMemory>, today: Long): Person? {
            val order = listOf("A1", "A2", "B1", "B2", "C1")
            val open = people.filter { order.indexOf(it.level) <= order.indexOf(level).coerceAtLeast(0) }
            return open.filter { it.id !in memory }.maxByOrNull { order.indexOf(it.level) }
                ?: open.minByOrNull { memory.getValue(it.id).due }
        }

        fun key(person: Person): String = DrillMemory.key(MemoryDrill.PEOPLE, person.id)
    }
}
