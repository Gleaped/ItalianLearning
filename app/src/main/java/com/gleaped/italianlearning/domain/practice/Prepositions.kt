package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

@Serializable
data class PrepGap(
    val id: String,
    /** The sentence, with ___ for each blank. */
    val s: String,
    /** For each blank, the answers accepted. */
    val blanks: List<List<String>>,
    val why: String,
    val level: String,
)

@Serializable
private data class PrepFile(val gaps: List<PrepGap>)

enum class PrepMode(val label: String, val description: String) {
    MIX("Misto", "Both kinds together"),
    USE("Quale preposizione?", "Vado al mare, in montagna, dal medico; cominciare a, finire di"),
    JOIN("Preposizioni articolate", "di + gli studenti = degli studenti; su + l'albero = sull'albero"),
}

/** One question: a sentence with blanks, each with its accepted answers. */
data class PrepQuestion(
    val sentence: String,
    val blanks: List<List<String>>,
    val why: String,
    val model: String,
    /** The curated gap it came from, so the Palestra can remember it; null for generated joins. */
    val id: String? = null,
)

/**
 * "Preposizioni": which preposition a sentence takes (a Milano, in Spagna, dal medico, cominciare a,
 * finire di), and how it joins the article (degli, sull', nello). The usage sentences are curated;
 * the joined forms are generated, so they never run out.
 */
object PrepositionDrill {
    const val ROUND = 10

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<PrepGap> = runCatching { json.decodeFromString(PrepFile.serializer(), text).gaps }.getOrDefault(emptyList())

    private val PREPS = listOf("di", "a", "da", "in", "su")
    private val JOINED = mapOf(
        "il" to listOf("del", "al", "dal", "nel", "sul"),
        "lo" to listOf("dello", "allo", "dallo", "nello", "sullo"),
        "l'" to listOf("dell'", "all'", "dall'", "nell'", "sull'"),
        "la" to listOf("della", "alla", "dalla", "nella", "sulla"),
        "i" to listOf("dei", "ai", "dai", "nei", "sui"),
        "gli" to listOf("degli", "agli", "dagli", "negli", "sugli"),
        "le" to listOf("delle", "alle", "dalle", "nelle", "sulle"),
    )
    private val NOUNS = listOf(
        "il libro", "il tavolo", "il treno", "lo zaino", "lo studente", "lo specchio", "lo zio", "l'albero", "l'ufficio",
        "l'amica", "l'aeroporto", "la casa", "la stazione", "la porta", "la finestra", "i libri", "i ragazzi", "i tavoli",
        "gli zaini", "gli studenti", "gli alberi", "gli amici", "gli occhi", "le case", "le chiavi", "le amiche", "le scale",
    )

    private fun article(articleNoun: String) = if (articleNoun.startsWith("l'")) "l'" else articleNoun.substringBefore(' ')

    private fun form(prep: String, articleNoun: String) = JOINED.getValue(article(articleNoun))[PREPS.indexOf(prep)]

    fun joined(prep: String, articleNoun: String): String {
        val noun = if (article(articleNoun) == "l'") articleNoun.removePrefix("l'") else articleNoun.substringAfter(' ')
        val f = form(prep, articleNoun)
        return if (f.endsWith("'")) f + noun else "$f $noun"
    }

    fun joinQuestion(random: Random): PrepQuestion {
        val prep = PREPS.random(random)
        val noun = NOUNS.random(random)
        val answer = joined(prep, noun)
        return PrepQuestion("$prep + $noun = ___", listOf(listOf(answer, form(prep, noun))), "$prep + ${article(noun)} = ${form(prep, noun)}", answer)
    }

    fun gapQuestion(gap: PrepGap): PrepQuestion {
        var model = gap.s
        gap.blanks.forEach { model = model.replaceFirst("___", it.first()) }
        // An elided form joins the next word: "all'" + "una" reads all'una.
        model = model.replace("' ", "'").replaceFirstChar { it.uppercase() }
        return PrepQuestion(gap.s, gap.blanks, gap.why, model, gap.id)
    }

    /**
     * A round. Curated gaps come from [DrillMemory.pick]: the ones due first, then new ones, those at or below
     * [maxLevel] before harder ones.
     */
    fun round(
        gaps: List<PrepGap>,
        mode: PrepMode,
        random: Random = Random.Default,
        size: Int = ROUND,
        memory: Map<String, ItemMemory> = emptyMap(),
        today: Long = 0,
        maxLevel: String = "C1",
    ): List<PrepQuestion> {
        val joins = when (mode) {
            PrepMode.USE -> 0
            PrepMode.JOIN -> size
            PrepMode.MIX -> size * 3 / 10
        }.let { if (gaps.isEmpty()) size else it }
        val cap = StartLevel.LEVEL_ORDER.indexOf(maxLevel).let { if (it < 0) StartLevel.LEVEL_ORDER.size else it }
        val (fit, above) = gaps.partition { StartLevel.LEVEL_ORDER.indexOf(it.level) <= cap }
        val fromGaps = DrillMemory.pick(fit.shuffled(random) + above.shuffled(random), { it.id }, memory, today, size - joins, random).map { gapQuestion(it) }
        val seen = mutableSetOf<String>()
        val fromJoins = generateSequence { joinQuestion(random) }.filter { seen.add(it.sentence) }.take(joins).toList()
        return (fromGaps + fromJoins).shuffled(random)
    }

    private fun norm(s: String) = AnswerNormalizer.normalize(s).replace("' ", "'").trim()

    /** One verdict per blank. */
    fun check(inputs: List<String>, q: PrepQuestion): List<Boolean> =
        q.blanks.mapIndexed { i, accepted -> norm(inputs.getOrElse(i) { "" }).let { typed -> accepted.any { norm(it) == typed } } }
}
