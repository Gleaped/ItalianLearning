package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** One thing that has to come across, named in English, with the beginnings of words that say it. A word after = counts whole. */
data class Point(val label: String, val clues: List<String>) {
    fun isIn(tokens: List<String>): Boolean = clues.any { clue ->
        val plain = AnswerNormalizer.tokens(clue.removePrefix("=")).joinToString("")
        tokens.any { if (clue.startsWith("=")) it == plain else it.startsWith(plain) }
    }
}

/** One step of a scene for "Fai da interprete". */
sealed interface InterpretStep {
    /** The Italian speaks; the learner picks what to tell Sam. */
    data class Heard(val italian: String, val meaning: String, val wrong: List<String>) : InterpretStep

    /** Sam speaks English; the learner says it in Italian, in their own words. */
    data class Say(val english: String, val points: List<Point>, val models: List<String>) : InterpretStep

    /** The last words of the Italian. */
    data class Goodbye(val italian: String) : InterpretStep
}

data class InterpretScene(
    val id: String,
    val level: String,
    val partnerIsMan: Boolean,
    val partner: String,
    val title: String,
    val situation: String,
    val steps: List<InterpretStep>,
) {
    /** How many times the learner speaks. */
    val turns: Int get() = steps.count { it is InterpretStep.Say }
}

/** How far the learner has got with one thing Sam said. */
data class Carried(val missing: List<Point>, val aside: LocalAside? = null) {
    val all: Boolean get() = missing.isEmpty() && aside == null
}

/** Said to the Italian instead of for Sam: a moment, please, or once more. */
enum class LocalAside { REPEAT, WAIT, ENGLISH }

/**
 * "Fai da interprete": a friend speaks only English, and the learner speaks for both. The meaning is given and the
 * words are not, which is the nearest an exercise comes to having something to say in a real talk. What counts is
 * that every point comes across, in whatever words; the points add up over the tries.
 */
class Interpreting(private val say: InterpretStep.Say) {
    private val across = HashSet<Int>()

    fun carried(alternatives: List<String>): Carried {
        val guesses = alternatives.map { Heard.of(it) }.filterNot { it.isEmpty }.take(MAX_GUESSES)
        val first = guesses.firstOrNull() ?: return Carried(missing())
        if (first.isEnglish) return Carried(missing(), LocalAside.ENGLISH)
        val before = across.size
        // One guess of the recogniser counts, the one that says most.
        across += guesses.map { pointsIn(it.tokens) }.maxBy { (it - across).size }
        if (across.size == before) {
            if (Asides.asksToRepeat(first)) return Carried(missing(), LocalAside.REPEAT)
            if (first.tokens.size <= Asides.SHORT && Asides.says(first, Asides.WAIT_REQUESTS)) return Carried(missing(), LocalAside.WAIT)
        }
        return Carried(missing())
    }

    private fun missing() = say.points.filterIndexed { i, _ -> i !in across }

    private fun pointsIn(tokens: List<String>): Set<Int> = say.points.indices.filter { say.points[it].isIn(tokens) }.toSet()

    companion object {
        private const val MAX_GUESSES = 3

        /** What the Italian says when only part has come across, and when nothing has. */
        const val GO_ON = "Sì? E poi?"
        const val PARDON = "Come, scusi?"

        val common = listOf(GO_ON, PARDON)

        fun parse(raw: String): List<InterpretScene> {
            val out = ArrayList<InterpretScene>()
            var head: List<String>? = null
            val steps = ArrayList<InterpretStep>()
            fun close() {
                val h = head ?: return
                if (h.size == 6 && steps.isNotEmpty()) out += InterpretScene(h[0], h[1], h[2] == "man", h[3], h[4], h[5], steps.toList())
                steps.clear()
            }
            raw.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
                val f = line.drop(1).split('|').map { it.trim() }
                when (line.first()) {
                    '=' -> {
                        close()
                        head = f
                    }
                    '<' -> if (f.size == 4) steps += InterpretStep.Heard(f[0], f[1], f.drop(2))
                    '>' -> if (f.size >= 3) steps += InterpretStep.Say(f[0], f[1].split(';').map(::point), f.drop(2))
                    '!' -> steps += InterpretStep.Goodbye(f[0])
                }
            }
            close()
            return out
        }

        private fun point(raw: String): Point =
            Point(raw.substringBefore(':').trim(), raw.substringAfter(':').trim().split(' ').filter { it.isNotEmpty() })

        /** The scene to play: one due again, or a new one at the learner's level or near it. */
        fun pick(scenes: List<InterpretScene>, level: String, memory: Map<String, ItemMemory>, today: Long, random: Random = Random.Default): InterpretScene? {
            val open = scenes.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }
            return DrillMemory.pick(open, { it.id }, memory, today, 1, random).firstOrNull()
        }
    }
}
