package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

@Serializable
data class FormalPair(
    val id: String,
    val tu: String,
    val lei: List<String>,
    val why: String,
    val level: String,
    /** Other ways to say [tu] that are just as right: "Non ti preoccupare!" beside "Non preoccuparti!". */
    val tuAlso: List<String> = emptyList(),
)

@Serializable
private data class FormalFile(val pairs: List<FormalPair>)

enum class FormalMode(val label: String, val description: String) {
    TO_LEI("Dal tu al Lei", "Come stai? → Come sta? · Siediti! → Si sieda!"),
    TO_TU("Dal Lei al tu", "The other way round, for when someone says: diamoci del tu"),
    MIX("Misto", "Both directions"),
}

data class FormalQuestion(val prompt: String, val toLei: Boolean, val accepted: List<String>, val why: String, val id: String = "") {
    val model: String get() = accepted.first()
}

/**
 * "Dare del Lei": turning informal Italian into the formal Lei and back. Verb endings, the
 * congiuntivo imperative (si sieda, mi dica), ti → La / Le, tuo → Suo. Curated sentence pairs.
 */
object FormalDrill {
    const val ROUND = 10

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<FormalPair> = runCatching { json.decodeFromString(FormalFile.serializer(), text).pairs }.getOrDefault(emptyList())

    fun question(pair: FormalPair, toLei: Boolean): FormalQuestion =
        if (toLei) FormalQuestion(pair.tu, true, pair.lei, pair.why, pair.id) else FormalQuestion(pair.lei.first(), false, listOf(pair.tu) + pair.tuAlso, pair.why, pair.id)

    /** A round: the pairs due again first ([DrillMemory.pick]), then new ones, those at the learner's [level] first. */
    fun round(
        pairs: List<FormalPair>,
        mode: FormalMode,
        random: Random = Random.Default,
        size: Int = ROUND,
        memory: Map<String, ItemMemory> = emptyMap(),
        today: Long = 0,
        level: String = "C1",
    ): List<FormalQuestion> =
        DrillMemory.pick(pairs.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }, { it.id }, memory, today, size, random).map { pair ->
            val toLei = when (mode) {
                FormalMode.TO_LEI -> true
                FormalMode.TO_TU -> false
                FormalMode.MIX -> random.nextBoolean()
            }
            question(pair, toLei)
        }

    /** Correct or almost (an accent or one small slip) counts as right; the note says what to fix. */
    fun check(input: String, q: FormalQuestion): Pair<Verdict, String?> {
        val r = Grader.gradeTyped(input, q.accepted, allowSlip = true)
        return r.verdict to r.note
    }
}
