package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** Something in the message that has to be passed on, and what is asked while it is missing. */
data class Told(val point: Point, val question: String)

/** A voice message, and somebody who wants to know what it said. */
data class VoiceMessage(
    val id: String,
    val level: String,
    val senderIsMan: Boolean,
    val sender: String,
    val listener: String,
    val situation: String,
    val sentences: List<String>,
    val told: List<Told>,
    /** What they say of themselves, and what the learner has to make of it: "ho perso" is "ha perso". */
    val turned: List<Pair<String, String>>,
    val model: List<String>,
    val bye: String,
)

/** What the listener says next. [aside]: the learner said nothing of the message; [slips]: words taken over as they were. */
data class RetellReply(
    val lines: List<String>,
    val over: Boolean = false,
    val aside: Boolean = false,
    val slow: Boolean = false,
    val slips: List<Correction> = emptyList(),
    /** A sentence of the message to go by, for whoever is stuck. */
    val shown: String? = null,
    val word: String? = null,
    val meaning: Boolean = false,
)

/**
 * "Passaparola": hear a voice message, then tell somebody else what it said. The longest turns of the course, and the
 * learner has to change who is speaking: "ho perso il treno" becomes "ha perso il treno". What is missing is asked for.
 */
class Retelling(val message: VoiceMessage, private val lines: PartnerLines = PartnerLines(), private val random: Random = Random.Default) {
    private val across = HashSet<Int>()
    private val helped = HashSet<Int>()

    val opening: String get() = message.told.first().question

    /** How many things the learner passed on without a look at the message. */
    val alone: Int get() = across.count { it !in helped }

    private val missing: Int? get() = message.told.indices.firstOrNull { it !in across }

    fun respond(alternatives: List<String>): RetellReply {
        val said = alternatives.firstOrNull { it.isNotBlank() } ?: return RetellReply(listOf(PARDON), aside = true)
        val heard = Heard.of(said)
        val found = alternatives.map { Heard.of(it).tokens }.map { tokens -> message.told.indices.filter { message.told[it].point.isIn(tokens) } }.maxBy { it.count { i -> i !in across } }
        val new = found.any { it !in across }
        if (!new) {
            if (Asides.asksToRepeat(heard)) return RetellReply(listOf(question()), slow = true, aside = true)
            Asides.askedAbout(said)?.let { (kind, word) -> return RetellReply(listOf(lines.howToSay.random(random)), aside = true, word = word, meaning = kind == Response.Kind.MEANING) }
            if (heard.tokens.size <= Asides.SHORT && Asides.says(heard, Asides.WAIT_REQUESTS)) return RetellReply(listOf(lines.wait.random(random)), aside = true)
            if (heard.isEnglish) return RetellReply(listOf(lines.inItalian.random(random)), aside = true)
        }
        across += found
        val slips = slips(said)
        if (missing == null) return RetellReply(listOf(message.bye), over = true, slips = slips)
        return RetellReply(listOf(question()), aside = !new, slips = slips)
    }

    /** First a look at what was said about the thing that is asked for; a second time, on to the next. */
    fun help(): RetellReply {
        val i = missing ?: return RetellReply(listOf(message.bye), over = true)
        if (helped.add(i)) return RetellReply(emptyList(), aside = true, shown = sentenceFor(message.told[i].point))
        across += i
        return if (missing == null) RetellReply(listOf(message.bye), over = true) else RetellReply(listOf(question()))
    }

    private fun question() = message.told[missing ?: 0].question

    private fun sentenceFor(point: Point): String = message.sentences.maxBy { sentence ->
        val tokens = Heard.of(sentence).tokens
        point.clues.count { Point("", listOf(it)).isIn(tokens) }
    }

    private fun slips(said: String): List<Correction> {
        val plain = " " + said.lowercase().replace('’', '\'').replace(Regex("[^\\p{L}' ]"), " ").replace(Regex("\\s+"), " ").trim() + " "
        return message.turned.filter { (own, _) -> " $own " in plain }
            .map { (own, theirs) -> Correction("chi-parla", own, theirs, "${message.sender} said it of themselves; you are telling it about them.") }
    }

    companion object {
        const val PARDON = "Come, scusa?"

        fun parse(raw: String): List<VoiceMessage> = raw.split(Regex("(?m)^(?==)")).filter { it.startsWith("=") }.mapNotNull { block ->
            val rows = block.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.map { row -> row.split('|').map { it.trim() } }.toList()
            val head = rows.first()
            fun of(kind: String) = rows.drop(1).filter { it[0] == kind }
            if (head.size != 6 || of("b").isEmpty() || of("p").isEmpty()) return@mapNotNull null
            VoiceMessage(
                id = head[0].drop(1), level = head[1], senderIsMan = head[2] == "man", sender = head[3], listener = head[4], situation = head[5],
                sentences = of("s").map { it[1] },
                told = of("p").map { Told(Point(it[1], it[3].split(' ')), it[2]) },
                turned = of("r").map { it[1].substringBefore(" > ") to it[1].substringAfter(" > ") },
                model = of("m").map { it[1] },
                bye = of("b").first()[1],
            )
        }

        fun pick(all: List<VoiceMessage>, level: String, memory: Map<String, ItemMemory>, today: Long, random: Random = Random.Default): VoiceMessage? =
            DrillMemory.pick(all.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, 1, random).firstOrNull()
    }
}
