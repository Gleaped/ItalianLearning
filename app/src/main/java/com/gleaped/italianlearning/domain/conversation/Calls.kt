package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.profile.StartLevel
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.random.Random

/** Something the caller says and what they answer to the learner's reply: [answers] by the beginnings of words, else [otherwise]. */
data class CallTurn(val line: String, val answers: List<Pair<List<String>, String>>, val otherwise: String)

/** A question about the call afterwards: a phone call is made to find something out. */
data class CallNote(val question: String, val right: String, val wrong: List<String>)

data class PhoneCall(
    val id: String,
    val level: String,
    val callerIsMan: Boolean,
    val caller: String,
    val who: String,
    val lei: Boolean,
    val turns: List<CallTurn>,
    val bye: String,
    val notes: List<CallNote>,
) {
    /** The caller is after money: hanging up is the right answer. */
    val scam: Boolean get() = id == "banca"
}

/** What the caller says next. [aside]: about the line itself, so the call has not moved on. */
data class CallReply(val lines: List<String>, val over: Boolean = false, val slow: Boolean = false, val aside: Boolean = false, val word: String? = null, val meaning: Boolean = false)

/**
 * "Pronto?": the phone rings. No text, no picture, no hint of what it is about, only a voice that wants something:
 * the hardest talk for a learner, and the one that comes without warning. Any answer moves the call on; what the
 * caller says to it depends on the answer.
 */
class CallEngine(val call: PhoneCall, private val lines: PartnerLines = PartnerLines(), private val random: Random = Random.Default) {
    private var at = 0
    private var last = call.turns.first().line

    val opening: String get() = call.turns.first().line

    fun respond(alternatives: List<String>): CallReply {
        val said = alternatives.firstOrNull { it.isNotBlank() } ?: return CallReply(listOf(pardon()), aside = true)
        val heard = Heard.of(said)
        if (Asides.asksToRepeat(heard)) return CallReply(listOf(last), slow = true, aside = true)
        Asides.askedAbout(said)?.let { (kind, word) -> return CallReply(listOf(lines.howToSay.random(random)), aside = true, word = word, meaning = kind == Response.Kind.MEANING) }
        if (heard.tokens.size <= Asides.SHORT && Asides.says(heard, Asides.WAIT_REQUESTS)) return CallReply(listOf(lines.wait.random(random)), aside = true)
        if (heard.isEnglish) return CallReply(listOf(lines.inItalian.random(random)), aside = true)
        return next(answerTo(call.turns[at], said, heard))
    }

    /** The learner lets the caller talk on. */
    fun goOn(): CallReply = next(null)

    private fun next(answer: String?): CallReply {
        at++
        val over = at >= call.turns.size
        last = if (over) call.bye else call.turns[at].line
        return CallReply(listOfNotNull(answer, last), over)
    }

    private fun answerTo(turn: CallTurn, said: String, heard: Heard): String {
        // "Non c'è problema" is a yes, whatever it sounds like.
        val plain = NO_PROBLEM.replace(said, " ")
        val tokens = AnswerNormalizer.tokens(plain)
        val refuses = tokens.firstOrNull() == "no" || "non" in tokens
        // "Non è un problema" to "È un problema?": the caller has an answer to just that.
        if (plain != said) turn.answers.firstOrNull { (clues, _) -> "problem" in clues }?.let { return it.second }
        val refusal = turn.answers.firstOrNull { (clues, _) -> "=no" in clues }
        // A yes wins over the words that follow it, a refusal too: "sì, non vedo l'ora" and "no, non vengo".
        if (tokens.firstOrNull() in YES) turn.answers.firstOrNull { (clues, _) -> clues.any { it in YES_CLUES } }?.let { return it.second }
        if (refuses && refusal != null) return refusal.second
        return turn.answers.firstOrNull { (clues, _) -> matches(clues, tokens) }?.second
            ?: if (plain != said) turn.answers.firstOrNull { (clues, _) -> clues.any { it in YES_CLUES } }?.second ?: turn.otherwise else turn.otherwise
    }

    private fun matches(clues: List<String>, tokens: List<String>) = clues.any { clue ->
        val plain = AnswerNormalizer.tokens(clue.removePrefix("=")).joinToString("")
        tokens.any { if (clue.startsWith("=")) it == plain else it.startsWith(plain) }
    }

    private fun pardon() = if (call.lei) "Come, scusi?" else "Come, scusa?"

    companion object {
        private val NO_PROBLEM = Regex("(?<!\\p{L})(non (c'è|è un|ci sono) problem\\p{L}*|nessun problema|non vedo l'ora|perché no)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val YES = AnswerNormalizer.tokens("sì certo certamente volentieri").toSet()
        private val YES_CLUES = setOf("=sì", "certo")

        fun parse(raw: String): List<PhoneCall> {
            val out = ArrayList<PhoneCall>()
            var head = emptyList<String>()
            val turns = ArrayList<CallTurn>()
            val notes = ArrayList<CallNote>()
            var bye = ""
            fun close() {
                if (head.size == 6 && turns.isNotEmpty() && bye.isNotEmpty()) {
                    out += PhoneCall(head[0], head[1], head[2] == "man", head[3], head[4], head[5] == "lei", turns.toList(), bye, notes.toList())
                }
                turns.clear()
                notes.clear()
                bye = ""
            }
            raw.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
                val f = line.split('|').map { it.trim() }
                when {
                    line.startsWith("=") -> {
                        close()
                        head = listOf(f[0].drop(1)) + f.drop(1)
                    }
                    f[0] == "t" -> turns += CallTurn(
                        f[1],
                        f.subList(2, f.size - 1).map { it.substringBefore(" > ").split(' ') to it.substringAfter(" > ") },
                        f.last().removePrefix(">").trim(),
                    )
                    f[0] == "b" -> bye = f[1]
                    f[0] == "n" -> notes += CallNote(f[1], f[2], f.drop(3))
                }
            }
            close()
            return out
        }

        fun pick(all: List<PhoneCall>, level: String, memory: Map<String, ItemMemory>, today: Long, random: Random = Random.Default): PhoneCall? =
            DrillMemory.pick(all.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, 1, random).firstOrNull()

        private val FROM = LocalTime.of(10, 0)
        private val UNTIL = LocalTime.of(20, 0)
        private const val SOONEST_MINUTES = 30L

        /** When a call by surprise comes: today if enough of the day is left, else tomorrow, always between ten and eight. */
        fun surprise(now: ZonedDateTime, random: Random = Random.Default): ZonedDateTime {
            val earliest = now.plusMinutes(SOONEST_MINUTES)
            val today = earliest.toLocalDate() == now.toLocalDate() && earliest.toLocalTime() < UNTIL.minusHours(1)
            val day = if (today) now.toLocalDate() else now.toLocalDate().plusDays(1)
            val from = if (today && earliest.toLocalTime() > FROM) earliest.toLocalTime() else FROM
            val minutes = java.time.Duration.between(from, UNTIL).toMinutes()
            return day.atTime(from).plusMinutes(random.nextLong(minutes)).atZone(now.zone)
        }
    }
}
