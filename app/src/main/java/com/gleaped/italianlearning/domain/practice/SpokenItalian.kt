package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/** Where the Italian of friends differs from that of books. */
enum class SpokenKind(val id: String, val label: String, val english: String) {
    SHORT("corto", "Parlando", "Shortened, turned round, thrown in: how everybody talks"),
    REGION("regione", "Dalle Alpi alla Sicilia", "Words and turns of phrase that change with the place"),
    YOUNG("giovani", "Tra ragazzi", "What younger people say, and what is better only understood"),
    IDIOM("modi", "Modi di dire", "Al verde, in gamba, gatta ci cova: not to be guessed from their words"),
    JOKE("colmi", "Il colmo", "The oldest jokes in Italy, each on a word with two meanings"),
    PAPER("giornali", "Titoli di giornale", "Headlines: è giallo, il Colle, le Fiamme gialle"),
    CHAT("chat", "In chat", "Messages: cmq, xké, tvb"),
    ;

    companion object {
        fun of(id: String): SpokenKind? = entries.firstOrNull { it.id == id }
    }
}

/** A sentence as somebody really says or writes it; [part] of it is asked for, and [meaning] is the answer. */
data class SpokenItem(
    val level: String,
    val kind: SpokenKind,
    val text: String,
    val part: IntRange,
    val meaning: String,
    val wrong: List<String>,
    val note: String,
) {
    val id: String get() = text
    val asked: String get() = text.substring(part)

    /** What the learner is asked about [asked]; a joke plays on its other meaning. */
    val question: String get() = if (kind == SpokenKind.JOKE) "What else does «$asked» mean, for the joke to work?" else "What does «$asked» mean here?"

    /** Messages are read; reading "cmq" aloud would make no sense. */
    val spoken: Boolean get() = kind != SpokenKind.CHAT
}

/**
 * "Come dicono davvero": the short forms, idioms, regional words, slang and chat spellings that a learner meets the first
 * day among Italians and in their papers and never in a course. Understanding them is the aim, so the answers are in English and the
 * note says whether to use them. Pure Kotlin.
 */
object SpokenItalian {
    const val ROUND = 8

    /** One item a line: level | kind | sentence with the [part] in brackets | meaning | wrong | wrong | note. */
    fun parse(text: String): List<SpokenItem> = text.lineSequence().mapNotNull { row ->
        if (row.isBlank() || row.startsWith("#")) return@mapNotNull null
        val p = row.split('|').map { it.trim() }
        if (p.size != 7) return@mapNotNull null
        val kind = SpokenKind.of(p[1]) ?: return@mapNotNull null
        val from = p[2].indexOf('[')
        val to = p[2].indexOf(']')
        if (from < 0 || to <= from + 1) return@mapNotNull null
        SpokenItem(p[0], kind, p[2].replace("[", "").replace("]", ""), from..to - 2, p[3], listOf(p[4], p[5]), p[6])
    }.toList()

    /** A round: what is due again first, then new ones near the learner's [level]; only one [kind] if chosen. */
    fun round(
        items: List<SpokenItem>,
        kind: SpokenKind?,
        level: String,
        memory: Map<String, ItemMemory>,
        today: Long,
        random: Random = Random.Default,
    ): List<SpokenItem> {
        val pool = items.filter { kind == null || it.kind == kind }.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }
        return DrillMemory.pick(pool, { it.id }, memory, today, ROUND, random)
    }

    fun options(item: SpokenItem, random: Random = Random.Default): List<String> = (item.wrong + item.meaning).shuffled(random)
}
