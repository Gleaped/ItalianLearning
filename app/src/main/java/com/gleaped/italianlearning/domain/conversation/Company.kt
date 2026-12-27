package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** One of the two speaking. */
data class Said(val man: Boolean, val line: String)

/** What the learner knows and the others don't, and a good way to say it. */
data class CutIn(val hint: String, val model: String)

/** The two talk ([lines]), and then it is the learner's turn: to a question, or with [cutIn], unasked. [man] is who answers. */
data class CompanyRound(val lines: List<Said>, val man: Boolean, val answers: List<Pair<List<String>, String>>, val otherwise: String, val cutIn: CutIn? = null)

data class Company(
    val id: String,
    val level: String,
    val woman: String,
    val man: String,
    val lei: Boolean,
    val setting: String,
    val rounds: List<CompanyRound>,
    val bye: Said,
    val notes: List<CallNote>,
) {
    fun name(isMan: Boolean) = if (isMan) man else woman
}

/** What is said after the learner's turn. [aside]: about what was said, so the talk has not moved on. [shown]: how one could have broken in. */
data class CompanyReply(
    val lines: List<Said>,
    val over: Boolean = false,
    val slow: Boolean = false,
    val aside: Boolean = false,
    val shown: String? = null,
    val word: String? = null,
    val meaning: Boolean = false,
    val brokeIn: Boolean = false,
)

/**
 * "In compagnia": two Italians talk to each other at their own pace, and the learner sits with them. Sometimes one
 * turns to the learner; once in every scene nobody does, and the learner has to break in with something they know.
 */
class CompanyEngine(val company: Company, private val lines: PartnerLines = PartnerLines(), private val random: Random = Random.Default) {
    var at = 0
        private set
    private var missed = 0

    val round: CompanyRound? get() = company.rounds.getOrNull(at)
    val opening: List<Said> get() = company.rounds.first().lines

    fun respond(alternatives: List<String>): CompanyReply {
        val round = round ?: return CompanyReply(emptyList(), over = true)
        fun aside(line: String) = listOf(Said(round.man, line))
        val said = alternatives.firstOrNull { it.isNotBlank() } ?: return CompanyReply(aside(pardon()), aside = true)
        val heard = Heard.of(said)
        if (Asides.asksToRepeat(heard)) return CompanyReply(round.lines.takeLast(REPEATED), slow = true, aside = true)
        Asides.askedAbout(said)?.let { (kind, word) -> return CompanyReply(aside(lines.howToSay.random(random)), aside = true, word = word, meaning = kind == Response.Kind.MEANING) }
        if (heard.tokens.size <= Asides.SHORT && Asides.says(heard, Asides.WAIT_REQUESTS)) return CompanyReply(aside(lines.wait.random(random)), aside = true)
        if (heard.isEnglish) return CompanyReply(aside(lines.inItalian.random(random)), aside = true)
        val answer = alternatives.firstNotNullOfOrNull { AnswerFit.find(round.answers, it) }
        if (round.cutIn != null && answer == null) {
            if (missed++ == 0) return CompanyReply(listOf(spoken(round.otherwise, round.man)), aside = true)
            return goOn()
        }
        return next(spoken(answer ?: round.otherwise, round.man)).copy(brokeIn = round.cutIn != null)
    }

    /** The learner lets it pass. Where they should have broken in, they see how, and the talk goes on as if they had. */
    fun goOn(): CompanyReply {
        val cut = round?.cutIn ?: return next(null)
        val round = company.rounds[at]
        return next(spoken(round.answers.first().second, round.man)).copy(shown = cut.model)
    }

    private fun next(answer: Said?): CompanyReply {
        at++
        missed = 0
        return CompanyReply(listOfNotNull(answer) + (round?.lines ?: listOf(company.bye)), over = round == null)
    }

    private fun pardon() = if (company.lei) "Come, scusi?" else "Come, scusa?"

    companion object {
        /** So many of the last lines come again when the learner did not follow. */
        private const val REPEATED = 2

        /** "M: Vero!" is said by the man, whoever asked. */
        fun spoken(text: String, man: Boolean): Said = when {
            text.startsWith("W: ") -> Said(false, text.drop(3))
            text.startsWith("M: ") -> Said(true, text.drop(3))
            else -> Said(man, text)
        }

        fun parse(raw: String): List<Company> = raw.split(Regex("(?m)^(?==)")).filter { it.startsWith("=") }.mapNotNull { block ->
            val rows = block.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.map { row -> row.split('|').map { it.trim() } }.toList()
            val head = rows.first()
            val rounds = ArrayList<CompanyRound>()
            val notes = ArrayList<CallNote>()
            val talk = ArrayList<Said>()
            var cut: List<String>? = null
            var bye: Said? = null
            fun answers(f: List<String>) = AnswerFit.parse(f.dropLast(1))
            fun otherwise(f: List<String>) = f.last().removePrefix(">").trim()
            rows.drop(1).forEach { f ->
                when (f[0]) {
                    "W", "M" -> talk += Said(f[0] == "M", f[1])
                    "q" -> {
                        val man = f[1] == "M"
                        rounds += CompanyRound(talk + Said(man, f[2]), man, answers(f.drop(3)), otherwise(f))
                        talk.clear()
                    }
                    "i" -> cut = f
                    "x" -> cut?.let { c ->
                        rounds += CompanyRound(talk.toList(), f[1] == "M", answers(c.drop(3)), otherwise(c), CutIn(c[1], c[2]))
                        talk.clear()
                        cut = null
                    }
                    "b" -> bye = Said(f[1] == "M", f[2])
                    "n" -> notes += CallNote(f[1], f[2], f.drop(3))
                }
            }
            bye?.takeIf { head.size == 6 && rounds.isNotEmpty() }?.let { Company(head[0].drop(1), head[1], head[2], head[3], head[4] == "lei", head[5], rounds, it, notes) }
        }

        fun pick(all: List<Company>, level: String, memory: Map<String, ItemMemory>, today: Long, random: Random = Random.Default): Company? =
            DrillMemory.pick(all.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, 1, random).firstOrNull()
    }
}
