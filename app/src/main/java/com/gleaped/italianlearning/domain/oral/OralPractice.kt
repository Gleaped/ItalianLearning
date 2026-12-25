package com.gleaped.italianlearning.domain.oral

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.SpeakRespond
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** The four areas the CELI oral is marked on, 1 to 5 each, for the learner's own scoring. */
enum class OralCriterion(
    val key: String,
    val italian: String,
    val question: String,
    /** What the examiners' scale says of a 5 and of a 3 (docs/celi3-exam.md). */
    private val top: String,
    private val middle: String,
    /** One thing to do next time when this is the weakest of the four. */
    val aim: String,
) {
    LEXIS(
        "lessico", "Lessico", "Words good and varied for the topic, not repetitive?",
        "always the right word, slips are rare", "nearly always the right word, some repeated",
        "Before you speak, write down five words for the topic, and use each of them once.",
    ),
    GRAMMAR(
        "grammatica", "Grammatica", "A range of structures with few errors?",
        "varied structures, errors are rare", "simple structures, several errors",
        "Plan one sentence with “benché”, “se avessi” or “affinché”, and say it whatever happens.",
    ),
    SOCIAL(
        "sociolinguistica", "Adeguatezza", "Right register, natural and active, little hesitation?",
        "fluent, active, always in the right tone", "some hesitation, now and then the wrong tone",
        "When a word won't come, say “come dire…” or “allora, vediamo…” and keep the turn.",
    ),
    PHONETICS(
        "fonetica", "Pronuncia", "Clear sounds and natural rhythm and intonation?",
        "clear, with a natural melody", "several slips, uncertain rhythm",
        "Play the model answer in short pieces and say each one straight after it.",
    ),
    ;

    /** What a score of 1 to 5 stands for, in a few words; the question itself while there is none. */
    fun band(score: Int): String = when (score) {
        0 -> question
        5 -> "5: $top"
        4 -> "4: between “$middle” and “$top”"
        3 -> "3: $middle"
        else -> "$score: below “$middle”"
    }

    companion object {
        const val MAX_SCORE = 5
    }
}

/** One answer the learner recorded and scored. The recording itself is not kept. */
@Serializable
data class SavedOral(
    val id: String,
    val prompt: String,
    val scores: Map<String, Int> = emptyMap(),
    val savedAtMillis: Long,
)

/** A speaking task for the oral practice. */
data class OralPrompt(
    val unitId: String,
    val exerciseId: String?,
    val instruction: String?,
    val prompt: String,
    val modelAnswer: String,
    /** The model answer is recorded in the voice the lesson gives this item (see content/SpeakingVoices.kt). */
    val manVoice: Boolean = false,
    /** A picture to describe (assets/scenes) and what it shows. */
    val image: String? = null,
    val imageText: String = "",
)

/** The list of scored answers, its storage format and the choice of prompts. Pure Kotlin. */
object OralLog {
    const val LIMIT = 300

    /** Preparation times offered, in minutes. The real oral gives about 15 minutes for all its parts. */
    val PREP_MINUTES = listOf(1, 3, 5)

    /** Tasks in one round, as in the exam: presentation, photo or text, conversation. */
    const val ROUND_SIZE = 3

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(SavedOral.serializer())

    fun encode(entries: List<SavedOral>): String = json.encodeToString(serializer, entries)

    fun decode(raw: String?): List<SavedOral> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(serializer, raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(entries: List<SavedOral>, entry: SavedOral, limit: Int = LIMIT): List<SavedOral> =
        (listOf(entry.copy(scores = cleanScores(entry.scores))) + entries.filter { it.id != entry.id }).take(limit)

    fun cleanScores(scores: Map<String, Int>): Map<String, Int> =
        scores.filter { (key, value) -> value in 1..OralCriterion.MAX_SCORE && OralCriterion.entries.any { it.key == key } }

    /**
     * The speaking tasks of the exam track: the oral lesson of "Parlare per l'esame", the
     * oral paper of the mock exam and the picture lessons. Only tasks with a model answer are used.
     */
    fun candidates(units: Map<String, CourseUnit>): List<OralPrompt> {
        val out = ArrayList<OralPrompt>()
        fun addFrom(unitId: String, keep: (com.gleaped.italianlearning.content.Lesson) -> Boolean) {
            units[unitId]?.lessons?.filter(keep)?.forEach { lesson ->
                lesson.exercises.filterIsInstance<SpeakRespond>().filter { it.modelAnswer.isNotBlank() }.forEach {
                    out += OralPrompt(unitId, it.id, it.instruction, it.prompt, it.modelAnswer, it.manVoice, it.image, it.imageText)
                }
            }
        }
        addFrom("celi-05") { true }
        addFrom("celi-06") { it.title.startsWith("Prova orale") }
        addFrom("celi-09") { it.title.startsWith("Prova orale") }
        addFrom("celi-15") { it.title.startsWith("Prova orale") }
        addFrom("foto-b1") { true }
        addFrom("foto-b2") { true }
        return out
    }

    /** [count] different tasks, chosen at random. */
    fun pick(candidates: List<OralPrompt>, count: Int = ROUND_SIZE, random: Random = Random.Default): List<OralPrompt> =
        candidates.distinctBy { it.prompt }.shuffled(random).take(count)

    /** Points out of 60 from the learner's own scores in the latest full rehearsal; null before the first. */
    fun rehearsalPoints(entries: List<SavedOral>): Int? =
        entries.filter { it.prompt.startsWith(REHEARSAL) }.maxByOrNull { it.savedAtMillis }?.let { OralFeedback.estimate(it.scores) }

    /** How the entry of a full rehearsal begins, to tell it from a single task. */
    const val REHEARSAL = "Esame orale: "

    /** The titles of the papers rehearsed so far, each with the last time. */
    fun rehearsed(entries: List<SavedOral>): Map<String, Long> =
        entries.filter { it.prompt.startsWith(REHEARSAL) }
            .groupBy({ it.prompt.removePrefix(REHEARSAL) }, { it.savedAtMillis })
            .mapValues { (_, times) -> times.max() }

    /** The paper to suggest: the first one not rehearsed yet, else the one rehearsed longest ago. */
    fun nextPaper(titles: List<String>, entries: List<SavedOral>): String? {
        val done = rehearsed(entries)
        return titles.firstOrNull { it !in done } ?: titles.minByOrNull { done.getValue(it) }
    }

    /** The weakest criterion of [scores], once at least two are given and they differ. */
    fun weakest(scores: Map<String, Int>): OralCriterion? {
        val given = OralCriterion.entries.filter { it.key in scores }
        if (given.size < 2 || given.map { scores[it.key] }.distinct().size < 2) return null
        return given.minByOrNull { scores.getValue(it.key) }
    }

    /** How the entry of one part of a paper begins. */
    private const val PART = "Una parte: "

    /** How one part is written down, so that the plan can move on to the next. */
    fun partLabel(paper: OralPaper, task: ExamTask): String = "$PART${paper.title} · ${task.title}"

    /**
     * The one part to practise next, as a paper of its own: the presentation first, then a photo, a role-play and a
     * text from each paper; once all have been done, the one done longest ago.
     */
    fun nextPart(papers: List<OralPaper>, entries: List<SavedOral>): OralPaper? {
        val parts = papers.take(1).flatMap { p -> p.tasks.filter { it.kind == "presentation" }.map { p to it } } +
            papers.flatMap { p -> PART_ORDER.flatMap { kind -> p.tasks.filter { it.kind == kind }.map { p to it } } }
        val last = entries.filter { it.prompt.startsWith(PART) }.groupBy({ it.prompt }, { it.savedAtMillis }).mapValues { it.value.max() }
        val (paper, task) = parts.minByOrNull { (p, t) -> last[partLabel(p, t)] ?: 0L } ?: return null
        return paper.copy(title = partLabel(paper, task), prepareMinutes = PART_PREP, greeting = emptyList(), closing = emptyList(), tasks = listOf(task))
    }

    private val PART_ORDER = listOf("photo", "roleplay", "text")

    /** Minutes to prepare one part. */
    const val PART_PREP = 3

    /** Days since the latest full rehearsal; null before the first. */
    fun daysSinceRehearsal(entries: List<SavedOral>, nowMillis: Long): Int? =
        rehearsed(entries).values.maxOrNull()?.let { ((nowMillis - it) / DAY_MILLIS).toInt() }

    private const val DAY_MILLIS = 86_400_000L

    /** The average score per criterion over the latest [last] answers that scored it; absent without data. */
    fun averages(entries: List<SavedOral>, last: Int = 10): Map<OralCriterion, Double> {
        val recent = entries.filter { it.scores.isNotEmpty() }.take(last)
        return OralCriterion.entries.mapNotNull { c ->
            val values = recent.mapNotNull { it.scores[c.key] }
            if (values.isEmpty()) null else c to values.average()
        }.toMap()
    }
}
