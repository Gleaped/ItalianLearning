package com.gleaped.italianlearning.domain.srs

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/** One card that came back after [elapsed] days with [stability] days of memory expected, and whether it was still [known]. */
data class Recall(val day: Long, val elapsed: Int, val stability: Double, val known: Boolean)

/** What the app has learned about the learner's own memory. [pace] is how fast it grows beside the usual (1.0). */
data class MemoryLog(
    val pace: Double = MemoryCurve.USUAL,
    /** Day of the last change of [pace]; the recalls since then show how it does. */
    val tunedOn: Long = 0,
    val recalls: List<Recall> = emptyList(),
)

/**
 * The learner's own memory, from what really happened when cards came back. The scheduler starts from figures
 * that fit most people; whoever forgets faster gets their cards sooner, and whoever forgets more slowly is
 * spared the reviews that would teach nothing. Pure Kotlin.
 */
object MemoryCurve {
    const val USUAL = 1.0
    const val SLOWEST = 0.5
    const val FASTEST = 1.8

    /** Recalls and days needed before the pace moves again, so that it follows the learner and not one bad evening. */
    const val TUNE_AFTER = 120
    const val TUNE_DAYS = 14

    /** Kept in the file: some months of practice. */
    const val KEPT = 1500

    /** Below this there is nothing honest to say yet. */
    const val ENOUGH = 40

    /** "A month ago or more", for the figure on what lasts. */
    const val LONG_DAYS = 30

    /** Memory younger than this says more about the day than about the learner. */
    private const val MIN_STABILITY = 2.0
    private const val SPREAD = 0.4

    /** What a review of [state] on [day] says about memory; null for new cards, for those just missed and for a second look on the same day. */
    fun recall(state: SrsState, rating: Rating, day: Long, retention: Double = Fsrs.desiredRetention): Recall? {
        if (state.repetitions == 0 || state.intervalDays == 0) return null
        val elapsed = (day - (state.dueEpochDay - state.intervalDays)).toInt()
        if (elapsed < 1) return null
        return Recall(day, elapsed, state.intervalDays / Fsrs.intervalScale(retention), rating != Rating.AGAIN)
    }

    fun expected(r: Recall): Double = Fsrs.retrievability(r.elapsed.toDouble(), r.stability)

    /**
     * How long memories really last beside what was expected: 1.0 as expected, 2.0 twice as long. Few answers say
     * little, so the figure starts near 1 and leaves it only as they add up.
     */
    fun lasting(recalls: List<Recall>): Double {
        val telling = recalls.filter { it.stability >= MIN_STABILITY }
        if (telling.isEmpty()) return 1.0
        return (-GRID..GRID).map { exp(it * STEP) }.maxBy { factor ->
            val prior = -(ln(factor) / SPREAD).pow(2) / 2
            prior + telling.sumOf { r ->
                val chance = Fsrs.retrievability(r.elapsed.toDouble(), r.stability * factor).coerceIn(0.001, 0.999)
                ln(if (r.known) chance else 1 - chance)
            }
        }
    }

    /** [log] with one more [recall], and the pace set anew when enough has come in; never while [tune] is off, when nothing follows it. */
    fun add(log: MemoryLog, recall: Recall, tune: Boolean = true): MemoryLog {
        val all = (log.recalls + recall).takeLast(KEPT)
        val start = if (log.tunedOn == 0L) all.first().day else log.tunedOn
        val since = all.filter { it.day > log.tunedOn }
        val next = log.copy(recalls = all, tunedOn = if (tune) log.tunedOn else recall.day)
        if (!tune || since.size < TUNE_AFTER || recall.day - start < TUNE_DAYS) return next
        // Half the way each time: the cards out there were still planned at the old pace.
        val pace = (log.pace * lasting(since).pow(0.5)).coerceIn(SLOWEST, FASTEST)
        return next.copy(pace = (pace * 100).toInt() / 100.0, tunedOn = recall.day)
    }

    /** Takes back the last recall, when the learner takes back the answer. A change of pace stays: one answer hardly moved it. */
    fun undo(log: MemoryLog): MemoryLog = log.copy(recalls = log.recalls.dropLast(1))

    /** Percent still known among [recalls]; null when they are too few. */
    fun percent(recalls: List<Recall>, enough: Int = ENOUGH): Int? =
        if (recalls.size < enough) null else recalls.count { it.known } * 100 / recalls.size

    /** How many of [cards] are probably known [ahead] days after [today], when none is reviewed until then. */
    fun knownIn(cards: List<SrsState>, today: Long, ahead: Int): Int = cards.sumOf { Fsrs.recallOn(it, today + ahead) }.toInt()

    private const val GRID = 40
    private const val STEP = 0.04

    fun serialize(log: MemoryLog): String = buildString {
        append("pace|${log.pace}|${log.tunedOn}\n")
        log.recalls.forEach { append("${it.day}|${it.elapsed}|${(it.stability * 10).toInt() / 10.0}|${if (it.known) 1 else 0}\n") }
    }

    /** Lines that cannot be read are left out. */
    fun deserialize(text: String): MemoryLog {
        var log = MemoryLog()
        val recalls = ArrayList<Recall>()
        for (line in text.lineSequence()) {
            val p = line.trim().split('|')
            if (p[0] == "pace") {
                log = MemoryLog(p.getOrNull(1)?.toDoubleOrNull()?.coerceIn(SLOWEST, FASTEST) ?: USUAL, p.getOrNull(2)?.toLongOrNull() ?: 0)
            } else if (p.size == 4) {
                val day = p[0].toLongOrNull() ?: continue
                val elapsed = p[1].toIntOrNull()?.takeIf { it > 0 } ?: continue
                val stability = p[2].toDoubleOrNull()?.takeIf { it > 0 } ?: continue
                recalls += Recall(day, elapsed, stability, p[3] == "1")
            }
        }
        return log.copy(recalls = recalls)
    }
}
