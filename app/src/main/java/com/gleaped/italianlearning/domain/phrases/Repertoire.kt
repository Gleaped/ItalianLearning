package com.gleaped.italianlearning.domain.phrases

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer
import kotlin.random.Random

/** What a phrase does in talk; the order here is the order shown in Progress. */
enum class PhraseFunction(val key: String, val italian: String, val english: String) {
    OPINION("opinion", "Dare un'opinione", "Giving an opinion"),
    AGREE("agree", "Essere d'accordo", "Agreeing"),
    DISAGREE("disagree", "Non essere d'accordo", "Disagreeing politely"),
    HEDGE("hedge", "Sfumare", "Softening"),
    STRUCTURE("structure", "Organizzare il discorso", "Structuring"),
    EXAMPLE("example", "Spiegare ed esemplificare", "Explaining"),
    CAUSE("cause", "Cause e conseguenze", "Cause and result"),
    CONTRAST("contrast", "Contrasto", "Contrast"),
    CONCLUDE("conclude", "Concludere", "Concluding"),
    REPAIR("repair", "Prendere tempo, chiarire", "Buying time, clarifying"),
    POLITE("polite", "Cortesia", "Politeness"),
    REACT("react", "Reagire", "Reacting"),
    ;

    companion object {
        fun of(key: String): PhraseFunction? = entries.firstOrNull { it.key == key }
    }
}

@Serializable
data class Phrase(
    val id: String,
    val it: String,
    val en: String,
    val function: String,
    val level: String,
    /** Ways of saying it that count; the first is [it]. Matched on whole words, accents and case ignored. */
    val forms: List<String> = emptyList(),
) {
    val kind: PhraseFunction? get() = PhraseFunction.of(function)
}

@Serializable
private data class PhraseFile(val phrases: List<Phrase> = emptyList())

/** How often a phrase has come out in the learner's own words: on how many days, and the last one. */
data class PhraseUse(val days: Int, val lastDay: Long)

/**
 * The learner's active phrase repertoire: the formulaic chunks (connectors, hedges, opinion and
 * repair phrases) that make speech sound fluent, counted when they turn up in the learner's own
 * role-play turns and writing. A phrase counts once per day, so "used on 3 days" means it has
 * really become the learner's own.
 */
object Repertoire {
    /** Days of use after which a phrase counts as part of the learner's own Italian. */
    const val OWNED_DAYS = 3

    private val json = Json { ignoreUnknownKeys = true }
    private val marks = Regex("\\p{Mn}+")
    private val nonWord = Regex("[^\\p{L}\\p{N}]+")
    private val levelOrder = listOf("A1", "A2", "B1", "B2", "C1", "C2")

    fun parse(text: String): List<Phrase> = json.decodeFromString(PhraseFile.serializer(), text).phrases

    /** Lowercase, accents gone, apostrophes and punctuation as spaces: "Sono d'accordo!" -> [sono, d, accordo]. */
    fun tokens(text: String): List<String> =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(marks, "")
            .split(nonWord)
            .filter { it.isNotEmpty() }

    /**
     * Ids of the phrases that appear in [text] as whole words, in bank order. "Non sono d'accordo" is a phrase of its
     * own, so it does not count as "sono d'accordo" too.
     */
    fun found(text: String, bank: List<Phrase>): List<String> {
        val words = tokens(text)
        if (words.isEmpty()) return emptyList()
        val hits = bank.mapNotNull { p -> (listOf(p.it) + p.forms).flatMap { places(words, tokens(it)) }.takeIf { it.isNotEmpty() }?.let { p to it } }
        val denied = hits.flatMap { it.second }.filter { words[it.first] == "non" }
        return hits.filter { (_, at) -> at.any { place -> denied.none { it.first < place.first && place.last <= it.last } } }.map { it.first.id }
    }

    private fun places(words: List<String>, part: List<String>): List<IntRange> {
        if (part.isEmpty() || part.size > words.size) return emptyList()
        return (0..words.size - part.size).filter { start -> part.indices.all { words[start + it] == part[it] } }.map { it until it + part.size }
    }

    /** Adds one day of use for each of [ids]; a phrase already counted [today] is left as it is. */
    fun record(uses: Map<String, PhraseUse>, ids: Collection<String>, today: Long): Map<String, PhraseUse> {
        if (ids.isEmpty()) return uses
        val out = uses.toMutableMap()
        ids.forEach { id ->
            val old = out[id]
            if (old == null) {
                out[id] = PhraseUse(1, today)
            } else if (old.lastDay != today) {
                out[id] = PhraseUse(old.days + 1, today)
            }
        }
        return out
    }

    /** Of [ids], the phrases the learner had never used before. */
    fun newToday(before: Map<String, PhraseUse>, ids: Collection<String>): List<String> = ids.filter { it !in before }

    fun serialize(uses: Map<String, PhraseUse>): String =
        uses.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value.days}:${it.value.lastDay}" }

    fun deserialize(raw: String?): Map<String, PhraseUse> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(';').mapNotNull { part ->
            val bits = part.split(':')
            if (bits.size != 3) return@mapNotNull null
            val days = bits[1].toIntOrNull() ?: return@mapNotNull null
            val last = bits[2].toLongOrNull() ?: return@mapNotNull null
            if (bits[0].isBlank() || days <= 0) null else bits[0] to PhraseUse(days, last)
        }.toMap()
    }

    private fun rank(level: String): Int = levelOrder.indexOf(level.uppercase()).let { if (it < 0) levelOrder.size else it }

    /**
     * One phrase to try in a conversation: one that its model answers and phrases use, as [sceneText] shows,
     * or else one that suits the kind of talk, opinions in an argument and courtesies elsewhere.
     */
    fun forScene(
        bank: List<Phrase>,
        uses: Map<String, PhraseUse>,
        level: String,
        sceneText: String,
        argues: Boolean,
        random: Random = Random.Default,
    ): Phrase? {
        val open = bank.filter { rank(it.level) <= rank(level) && (uses[it.id]?.days ?: 0) < OWNED_DAYS }.shuffled(random)
        val said = found(sceneText, open).toSet()
        val kinds = if (argues) ARGUING else CHATTING
        return open.filter { it.id in said || it.function in kinds }
            .minWithOrNull(compareBy<Phrase>({ it.id !in said }, { uses[it.id]?.days ?: 0 }, { -rank(it.level) }))
    }

    private val ARGUING = setOf("opinion", "contrast", "agree", "disagree", "cause", "example", "conclude")
    private val CHATTING = setOf("polite", "react", "hedge", "repair", "cause")

    /**
     * Up to [count] phrases to try next: at or below [level], least used first, preferring
     * phrases near the top of the learner's level and spreading across functions.
     */
    fun targets(
        bank: List<Phrase>,
        uses: Map<String, PhraseUse>,
        level: String,
        count: Int = 3,
        random: Random = Random.Default,
    ): List<Phrase> {
        val top = rank(level).coerceAtMost(levelOrder.lastIndex)
        val open = bank.filter { rank(it.level) <= top && (uses[it.id]?.days ?: 0) < OWNED_DAYS }
        if (open.isEmpty()) return emptyList()
        // Least used first; within that, phrases of the learner's own level before easier ones.
        val ordered = open.shuffled(random).sortedWith(
            compareBy<Phrase>({ uses[it.id]?.days ?: 0 }, { top - rank(it.level) }),
        )
        val out = ArrayList<Phrase>()
        val usedKinds = HashSet<String>()
        for (p in ordered) {
            if (out.size == count) break
            if (usedKinds.add(p.function)) out += p
        }
        for (p in ordered) {
            if (out.size == count) break
            if (p !in out) out += p
        }
        return out
    }

    /** Per function: phrases used at least once, phrases owned (used on [OWNED_DAYS] days), and how many there are. */
    data class FunctionTally(val kind: PhraseFunction, val used: Int, val owned: Int, val total: Int)

    fun tally(bank: List<Phrase>, uses: Map<String, PhraseUse>): List<FunctionTally> =
        PhraseFunction.entries.mapNotNull { kind ->
            val inKind = bank.filter { it.function == kind.key }
            if (inKind.isEmpty()) return@mapNotNull null
            FunctionTally(
                kind,
                used = inKind.count { it.id in uses },
                owned = inKind.count { (uses[it.id]?.days ?: 0) >= OWNED_DAYS },
                total = inKind.size,
            )
        }
}
