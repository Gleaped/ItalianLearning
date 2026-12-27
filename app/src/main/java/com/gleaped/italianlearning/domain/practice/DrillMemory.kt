package com.gleaped.italianlearning.domain.practice

import kotlin.random.Random

/** How well one drill item is known: a Leitner box, the day it is next due, and how often it was missed. */
data class ItemMemory(val box: Int, val due: Long, val misses: Int)

/** The Palestra drills whose items are remembered between rounds. The key prefixes what is stored. */
enum class MemoryDrill(val key: String) {
    PREPOSITIONS("prep"),
    CONNECTORS("conn"),
    COLLOCATIONS("coll"),
    FAMILIES("fam"),
    FORMAL("lei"),
    REACTIONS("react"),
    /** Fai tu le domande: the people met, right when most was found out without help. */
    PEOPLE("chi"),
    /** Dillo con altre parole: the words described, right when the other person guessed without the learner reading a model. */
    DESCRIBE("dillo"),
    MOVES("mossa"),
    INTERPRET("interprete"),
    OPINIONS("opinioni"),
    /** Pronto?: the calls, right when what the caller wanted was understood. */
    CALLS("pronto"),
    /** In compagnia: the scenes, right when the learner broke in and understood what was said. */
    COMPANY("compagnia"),
    /** Passaparola: the voice messages, right when most of one was passed on without help. */
    MESSAGES("messaggi"),
    /** A raffica: whole patterns, right when most of the eight sentences were. */
    RAPID("raffica"),
    LIVE("live"),
    SMALL("small"),
    TABLE("table"),
    SPOKEN("spoken"),
    SIGNS("signs"),
    DRAMA("drama"),
    NOTES("vocali"),

    /** "Una frase tua": the words tried in a sentence of the learner's own, by card id. */
    OWN_SENTENCE("own"),
    /** Coniuga: only forms once missed are remembered (the drill is endless), keyed by [VerbDrill.key]. */
    VERBS("verb"),
}

/**
 * The Palestra's memory: every curated drill item answered is scheduled like Trappole, so a
 * round is not a random draw but spaced practice. Missed items come back the next day, right
 * ones at growing intervals (1, 3, 7, 21, 60 days). A round takes what is due first (the
 * weakest first), then items not met yet, then the ones due soonest.
 */
object DrillMemory {
    val INTERVALS = listOf(0, 1, 3, 7, 21, 60)
    /** From this box on, an item counts as learned. */
    const val LEARNED = 3

    fun key(drill: MemoryDrill, id: String) = "${drill.key}:$id"

    /** The states of one drill's items, by item id. */
    fun of(drill: MemoryDrill, all: Map<String, ItemMemory>): Map<String, ItemMemory> {
        val prefix = drill.key + ":"
        return all.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
    }

    /** Moves an item up a box when right, back to the start when missed. */
    fun answer(state: ItemMemory?, right: Boolean, today: Long): ItemMemory {
        val box = if (right) ((state?.box ?: 0) + 1).coerceAtMost(INTERVALS.size - 1) else 0
        val misses = (state?.misses ?: 0) + if (right) 0 else 1
        return ItemMemory(box, today + INTERVALS[box], misses)
    }

    /**
     * Up to [size] items from [pool]: those due (lowest box, then most overdue, first), then new
     * ones in [fresh] order (the caller's order, already shuffled or levelled), then those due soonest.
     * The result is shuffled so a round never runs weakest-first.
     */
    fun <T> pick(
        pool: List<T>,
        id: (T) -> String,
        states: Map<String, ItemMemory>,
        today: Long,
        size: Int,
        random: Random = Random.Default,
    ): List<T> {
        val due = pool.filter { states[id(it)]?.let { s -> s.due <= today } == true }
            .sortedWith(compareBy({ states.getValue(id(it)).box }, { states.getValue(id(it)).due }))
        val fresh = pool.filter { id(it) !in states }
        val later = pool.filter { states[id(it)]?.let { s -> s.due > today } == true }
            .sortedBy { states.getValue(id(it)).due }
        return (due + fresh + later).distinctBy(id).take(size).shuffled(random)
    }

    /** Items of one drill due again today. */
    fun dueCount(states: Map<String, ItemMemory>, today: Long): Int = states.values.count { it.due <= today }

    /** Items of one drill answered right often enough to count as learned. */
    fun learned(states: Map<String, ItemMemory>): Int = states.values.count { it.box >= LEARNED }

    fun serialize(states: Map<String, ItemMemory>): String =
        states.entries.sortedBy { it.key }.joinToString("\n") { (k, s) -> "$k\t${s.box}\t${s.due}\t${s.misses}" }

    fun deserialize(text: String?): Map<String, ItemMemory> {
        if (text.isNullOrBlank()) return emptyMap()
        return text.lineSequence().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 4 || p[0].isBlank()) return@mapNotNull null
            val box = p[1].toIntOrNull() ?: return@mapNotNull null
            val due = p[2].toLongOrNull() ?: return@mapNotNull null
            val misses = p[3].toIntOrNull() ?: return@mapNotNull null
            p[0] to ItemMemory(box.coerceIn(0, INTERVALS.size - 1), due, misses)
        }.toMap()
    }
}
