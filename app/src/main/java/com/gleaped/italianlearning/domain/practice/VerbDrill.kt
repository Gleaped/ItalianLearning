package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.reference.ChartTable
import com.gleaped.italianlearning.domain.dictionary.FormsParser
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import kotlin.random.Random

/** Which tenses a round asks about. */
enum class TenseSet(val label: String, val description: String, val titles: List<String>) {
    PRESENT("Presente", "The present tense only", listOf("Indicativo presente")),
    EVERYDAY(
        "Tempi di base", "Presente, passato prossimo, imperfetto, futuro",
        listOf("Indicativo presente", "Indicativo passato prossimo", "Indicativo imperfetto", "Indicativo futuro semplice"),
    ),
    CONDITIONAL(
        "Condizionale e imperativo", "Condizionale presente e passato, imperativo",
        listOf("Condizionale presente", "Condizionale passato", "Imperativo"),
    ),
    SUBJUNCTIVE(
        "Congiuntivo", "Presente, passato, imperfetto, trapassato",
        listOf("Congiuntivo presente", "Congiuntivo passato", "Congiuntivo imperfetto", "Congiuntivo trapassato"),
    ),
    PAST(
        "Passati", "Passato remoto, trapassato prossimo, futuro anteriore",
        listOf("Indicativo passato remoto", "Indicativo trapassato prossimo", "Indicativo futuro anteriore"),
    ),
    ALL(
        "Tutti i tempi", "Everything above",
        listOf(
            "Indicativo presente", "Indicativo passato prossimo", "Indicativo imperfetto", "Indicativo futuro semplice",
            "Condizionale presente", "Condizionale passato", "Imperativo",
            "Congiuntivo presente", "Congiuntivo passato", "Congiuntivo imperfetto", "Congiuntivo trapassato",
            "Indicativo passato remoto", "Indicativo trapassato prossimo", "Indicativo futuro anteriore",
        ),
    ),
}

/** One form to produce: "andare, congiuntivo imperfetto, loro". */
data class VerbQuestion(
    val lemmaId: Long,
    val infinitive: String,
    val meaning: String,
    val tense: String,
    val person: String,
    /** The form as the dictionary writes it ("sono andato/a"). */
    val form: String,
    /** Everything accepted: "sono andato/a" gives "sono andato" and "sono andata". */
    val accepted: List<String>,
)

/**
 * An endless supply of conjugation questions from the dictionary's forms tables: any form of the
 * commonest verbs in the tenses chosen. Pure Kotlin.
 */
object VerbDrill {
    const val ROUND_SIZE = 10

    /** The verbs the drill draws from: this many of the most frequent. */
    const val POOL = 300

    /** Only the verbs up to this frequency rank are fetched. */
    const val MAX_RANK = 4000

    private val SKIP_PERSONS = setOf("negativo (tu)", "negativo")

    /** Ranked as verbs only because a noun, an adjective or another word is spelled the same. */
    private val NOT_DRILLED = setOf("militare", "popolare", "titolare", "parlamentare", "farla", "bisognare")

    /** Things happen, people don't: only lui/lei and loro make sense ("succede", never "succedo"). */
    private val THIRD_PERSON_ONLY = setOf(
        "succedere", "accadere", "avvenire", "occorrere", "significare", "riguardare", "volerci", "derivare", "trattarsi",
        "bastare", "costare", "durare", "risultare", "verificarsi", "convenire", "piovere", "nevicare", "scorrere", "consistere",
    )

    /** The auxiliaries person by person (io … loro), to turn "sono finito" into "ho finito" and back. */
    private val AVERE = listOf(
        "ho hai ha abbiamo avete hanno", "avevo avevi aveva avevamo avevate avevano", "avrò avrai avrà avremo avrete avranno",
        "abbia abbia abbia abbiamo abbiate abbiano", "avessi avessi avesse avessimo aveste avessero",
        "avrei avresti avrebbe avremmo avreste avrebbero",
    ).map { it.split(' ') }
    private val ESSERE = listOf(
        "sono sei è siamo siete sono", "ero eri era eravamo eravate erano", "sarò sarai sarà saremo sarete saranno",
        "sia sia sia siamo siate siano", "fossi fossi fosse fossimo foste fossero",
        "sarei saresti sarebbe saremmo sareste sarebbero",
    ).map { it.split(' ') }
    private val PERSONS = listOf("io", "tu", "lui/lei", "noi", "voi", "loro")

    /** [form] with the other auxiliary, for verbs that take both ("ho finito", "sono finito/a"); null when it has none. */
    fun otherAuxiliary(form: String, person: String): String? {
        val i = PERSONS.indexOf(person)
        val aux = form.substringBefore(' ')
        val participle = form.substringAfter(' ', "").substringBefore('/')
        if (i < 0 || participle.length < 3) return null
        val masculine = participle.dropLast(1) + "o"
        AVERE.indexOfFirst { it[i] == aux }.takeIf { it >= 0 }?.let {
            return "${ESSERE[it][i]} " + if (i < 3) "$masculine/a" else "${participle.dropLast(1)}i/e"
        }
        return ESSERE.indexOfFirst { it[i] == aux }.takeIf { it >= 0 }?.let { "${AVERE[it][i]} $masculine" }
    }

    /** "sono andato/a" gives ["sono andato/a", "sono andato", "sono andata"]; "ha, abbia" and "fa' / fai" lists are split. */
    fun accepted(form: String): List<String> {
        val out = LinkedHashSet<String>()
        for (part in form.split(",", ";", " / ").map { it.trim() }.filter { it.isNotEmpty() }) {
            out += part
            // "andato/a" and "andati/e": the ending letter replaces the last one(s) of the participle.
            Regex("^(.*?)(\\p{L}+?)/(\\p{L})$").matchEntire(part)?.let { m ->
                val head = m.groupValues[1]
                val word = m.groupValues[2]
                val alt = m.groupValues[3]
                out += head + word
                out += head + word.dropLast(1) + alt
            }
        }
        return out.toList()
    }

    /** All questions for one verb in the tenses [titles]. */
    fun questionsFor(verb: LemmaRow, titles: Collection<String>): List<VerbQuestion> {
        if (verb.lemma in NOT_DRILLED) return emptyList()
        val tables = FormsParser.parse(verb.formsJson)
        // A verb that takes both auxiliaries has a second passato prossimo, "(con essere)" or "(con avere)".
        val both = tables.any { it.title.startsWith("Indicativo passato prossimo (con ") }
        val thirdOnly = verb.lemma in THIRD_PERSON_ONLY
        return tables.filter { it.title in titles && !(thirdOnly && it.title == "Imperativo") }.flatMap { table ->
            table.rows.mapNotNull { row ->
                val person = row.getOrNull(0)?.trim().orEmpty()
                val form = row.getOrNull(1)?.trim().orEmpty()
                if (person.isEmpty() || form.isEmpty() || person.lowercase() in SKIP_PERSONS) return@mapNotNull null
                if (thirdOnly && person != "lui/lei" && person != "loro") return@mapNotNull null
                val other = if (both && table.title in COMPOUND) otherAuxiliary(form, person) else null
                VerbQuestion(
                    verb.id, verb.lemma, shortMeaning(verb.firstGloss), table.title, person, form,
                    (accepted(form) + other?.let { accepted(it) }.orEmpty()).flatMap { listOf(it) + twins(verb.lemma, table.title, it) }.distinct(),
                )
            }
        }
    }

    /** Whole words with a second form that is just as right. */
    private val TWINS = mapOf(
        "devo" to "debbo", "devono" to "debbono", "debba" to "deva", "debbano" to "devano",
        "diedi" to "detti", "diede" to "dette", "diedero" to "dettero",
        "perso" to "perduto", "persa" to "perduta", "persi" to "perduti", "perse" to "perdute",
        "visto" to "veduto", "vista" to "veduta", "visti" to "veduti", "viste" to "vedute",
    )

    /** The passato remoto of a regular verb in -ere has two sets of endings: credei and credetti, ricevé and ricevette. */
    private val REMOTO = listOf("ei" to "etti", "é" to "ette", "erono" to "ettero")

    /** Other right forms beside [form]: "ricevetti" for "ricevei", "debbo" for "devo". */
    private fun twins(lemma: String, title: String, form: String): List<String> {
        val words = form.split(' ')
        val out = ArrayList<String>()
        val last = words.last()
        if (title == "Indicativo passato remoto" && (lemma.endsWith("ere") || lemma.endsWith("ersi")) && !lemma.startsWith("batt")) {
            for ((short, long) in REMOTO) {
                if (last.endsWith(long)) out += last.removeSuffix(long) + short
                else if (last.endsWith(short)) out += last.removeSuffix(short) + long
            }
        }
        // "persi" is the passato remoto too, and "perduti" is not.
        if (words.size > 1 || title != "Indicativo passato remoto" || lemma.startsWith("dar")) TWINS[last]?.let { out += it }
        return out.map { (words.dropLast(1) + it).joinToString(" ") }
    }

    private val COMPOUND = setOf(
        "Indicativo passato prossimo", "Indicativo trapassato prossimo", "Indicativo futuro anteriore",
        "Condizionale passato", "Congiuntivo passato", "Congiuntivo trapassato",
    )

    private val BRACKETED = Regex("\\s*\\([^)]*\\)")

    private fun shortMeaning(gloss: String): String = BRACKETED.replace(gloss, "").trim().ifEmpty { gloss }

    /** At most this share of a round is forms missed before, so new ones still come. */
    const val REVISIT_SHARE = 2

    /** How a form is remembered: verb, tense and person. */
    fun key(q: VerbQuestion): String = "${q.lemmaId}|${q.tense}|${q.person}"

    /**
     * A round of [size] questions: different verbs, mixed tenses. Forms missed before and due again
     * ([memory], from [DrillMemory]) come first, up to half the round, if their tense is in [set].
     */
    fun round(
        verbs: List<LemmaRow>,
        set: TenseSet,
        size: Int = ROUND_SIZE,
        random: Random = Random.Default,
        memory: Map<String, ItemMemory> = emptyMap(),
        today: Long = 0,
    ): List<VerbQuestion> {
        val byId = verbs.associateBy { it.id }
        val out = ArrayList<VerbQuestion>()
        val due = memory.filterValues { it.due <= today }.entries.sortedWith(compareBy({ it.value.box }, { it.value.due }))
        for ((k, _) in due) {
            if (out.size >= size / REVISIT_SHARE) break
            val parts = k.split('|')
            if (parts.size != 3) continue
            val verb = parts[0].toLongOrNull()?.let { byId[it] } ?: continue
            if (out.any { it.lemmaId == verb.id }) continue
            questionsFor(verb, set.titles).firstOrNull { it.tense == parts[1] && it.person == parts[2] }?.let { out += it }
        }
        val pool = verbs.take(POOL).shuffled(random).filter { v -> out.none { it.lemmaId == v.id } }
        for (verb in pool) {
            if (out.size >= size) break
            val options = questionsFor(verb, set.titles)
            if (options.isNotEmpty()) out += options.random(random)
        }
        return out.shuffled(random)
    }

    /** A round on [verb] alone: [size] of its forms, spread evenly over the tenses [titles]. */
    fun roundOn(verb: LemmaRow, titles: Collection<String>, size: Int = ROUND_SIZE, random: Random = Random.Default): List<VerbQuestion> {
        val byTense = questionsFor(verb, titles).groupBy { it.tense }.values.map { it.shuffled(random) }.shuffled(random)
        val deepest = byTense.maxOfOrNull { it.size } ?: return emptyList()
        return (0 until deepest).flatMap { i -> byTense.mapNotNull { it.getOrNull(i) } }.take(size).shuffled(random)
    }

    /** Grades [typed] against the question; a missing accent is "almost", a leading subject pronoun or "che" is ignored. */
    fun grade(typed: String, q: VerbQuestion): Verdict {
        val said = typed.trim().let { if (q.tense.startsWith("Congiuntivo")) CHE.replace(it, "") else it }
        return q.accepted.map { Grader.gradeConjugation(said, it).verdict }.minByOrNull { it.ordinal } ?: Verdict.WRONG
    }

    private val CHE = Regex("^(?:che|ch')\\s*", RegexOption.IGNORE_CASE)
}
