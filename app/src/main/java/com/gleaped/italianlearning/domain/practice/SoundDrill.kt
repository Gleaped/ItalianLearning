package com.gleaped.italianlearning.domain.practice

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** Sounds that English speakers mix up in Italian, as minimal pairs (assets/sounds/pairs.json). */
@Serializable
data class SoundContrast(
    val id: String,
    val title: String,
    val note: String = "",
    val pairs: List<List<String>>,
    /**
     * For a contrast that is all in the melody: which talkers (a to f) were measured to say each pair the
     * way it should sound (tools/audio/check_melody.py). A pair with none is not used. Empty: every talker is fine.
     */
    val talkers: List<String> = emptyList(),
) {
    /** The talkers who may say pair [index], as numbers from 0. */
    fun talkersOf(index: Int): List<Int> =
        if (talkers.isEmpty()) (0 until SoundDrill.TALKERS).toList() else talkers.getOrNull(index).orEmpty().map { it - 'a' }.filter { it in 0 until SoundDrill.TALKERS }

    /** The pairs that can be used now. */
    val ready: List<Int> get() = pairs.indices.filter { pairs[it].size == 2 && talkersOf(it).isNotEmpty() }
}

/** One trial: a word from a pair is played by one talker; the learner picks which of the two it was. */
data class SoundTrial(val contrastId: String, val options: List<String>, val answer: Int, val talker: Int) {
    val word: String get() = options[answer]
}

/** Right answers and trials for one contrast. */
data class SoundScore(val right: Int, val total: Int) {
    val percent: Int? get() = if (total < 5) null else 100 * right / total
}

/**
 * "Orecchio": high-variability phonetic training. Many talkers, many words, a two-way choice and
 * instant feedback; in studies this trains the ear far better than one voice, and gains build over
 * a few hundred minutes. Pure Kotlin.
 */
object SoundDrill {
    const val ROUND = 20
    const val TALKERS = 6

    /** Total training the studies used; shown as a goal, never a lock. */
    const val GOAL_MINUTES = 400

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<SoundContrast> =
        json.decodeFromString(ListSerializer(SoundContrast.serializer()), text).filter { it.ready.isNotEmpty() }

    /**
     * A round of [size] trials over [contrasts] (or only [focus]). Contrasts the learner gets wrong
     * more often come up more; words and talkers vary every time.
     */
    fun round(
        contrasts: List<SoundContrast>,
        scores: Map<String, SoundScore>,
        random: Random,
        focus: String? = null,
        size: Int = ROUND,
    ): List<SoundTrial> {
        val pool = contrasts.filter { focus == null || it.id == focus }.filter { it.ready.isNotEmpty() }
        if (pool.isEmpty()) return emptyList()
        val weights = pool.map { c ->
            val s = scores[c.id]
            // Unseen: 2. Weak: up to 3. Mastered: 1.
            when {
                s == null || s.total < 5 -> 2.0
                else -> 1.0 + 2.0 * (1.0 - s.right.toDouble() / s.total)
            }
        }
        val sum = weights.sum()
        var lastWord = ""
        return List(size) {
            var r = random.nextDouble() * sum
            var i = 0
            while (i < pool.lastIndex && r >= weights[i]) { r -= weights[i]; i++ }
            val contrast = pool[i]
            val pairs = contrast.ready
            var pair = pairs[random.nextInt(pairs.size)]
            var answer = random.nextInt(2)
            // Never the same word twice in a row.
            if (contrast.pairs[pair][answer] == lastWord) {
                if (pairs.size > 1) pair = pairs.filter { it != pair }.random(random) else answer = 1 - answer
            }
            lastWord = contrast.pairs[pair][answer]
            SoundTrial(contrast.id, contrast.pairs[pair], answer, contrast.talkersOf(pair).random(random))
        }
    }

    fun serializeScores(scores: Map<String, SoundScore>): String =
        scores.entries.joinToString(";") { (id, s) -> "$id:${s.right}:${s.total}" }

    fun parseScores(text: String): Map<String, SoundScore> = text.split(';').mapNotNull { part ->
        val bits = part.split(':')
        if (bits.size != 3) return@mapNotNull null
        val right = bits[1].toIntOrNull() ?: return@mapNotNull null
        val total = bits[2].toIntOrNull() ?: return@mapNotNull null
        bits[0] to SoundScore(right, total)
    }.toMap()

    private const val RECENT = 40

    fun record(scores: Map<String, SoundScore>, contrastId: String, right: Boolean): Map<String, SoundScore> {
        val all = scores[contrastId] ?: SoundScore(0, 0)
        // Older answers count for less and less, so the score shows how the ear is now.
        val old = if (all.total >= RECENT) SoundScore(all.right / 2, all.total / 2) else all
        return scores + (contrastId to SoundScore(old.right + if (right) 1 else 0, old.total + 1))
    }
}
