package com.gleaped.italianlearning.domain.conversation

/** An answer from a conversation worth saying once more: to put a slip right, or because the words did not come. */
data class SecondGo(
    /** What the partner had said. */
    val question: String,
    /** The learner's words that were wrong; null when they needed help instead. */
    val said: String?,
    /** The whole answer as it should sound. */
    val better: String,
    /** The words that put it right; null when any answer will do. */
    val focus: String?,
    /** The partner is played by the man's voice. */
    val manVoice: Boolean,
)

/** A [SecondGo] kept for another day. */
data class KeptAnswer(val go: SecondGo, val addedDay: Long, val askedDay: Long = 0, val asked: Int = 0, val right: Int = 0)

/**
 * The answers that come back in "Parla" on a later day: said right on [RIGHT_DAYS] days they are done,
 * and after [MAX_ASKED] times they are dropped all the same. Kept in say_again.txt, one tab-separated line each. Pure Kotlin.
 */
object SayAgain {
    const val CAP = 30
    const val PER_ROUND = 2
    const val RIGHT_DAYS = 2
    const val MAX_ASKED = 4

    /** Longer answers are cut down to the part with the slip. */
    private const val MAX_WORDS = 14
    private const val MAX_PASSES = 3
    private val SPACES = Regex("\\s+")
    private val PARTS = Regex("(?<=[.!?;,])\\s+")
    private val BREAKS = Regex("[\\t\\n\\r]+")
    private const val FIELDS = 9

    /** [answer] with the [corrections] made, as a sentence; the bare better words when the slip can't be found in it. */
    fun repaired(answer: String, corrections: List<Correction>): String {
        val first = corrections.first()
        var text = answer.trim().replace(SPACES, " ").replace('’', '\'')
        if (corrections.none { text.contains(it.said, ignoreCase = true) }) return sentence(first.better)
        corrections.forEach { c -> text = replaceWords(text, c.said, c.better) }
        // Slips named earlier in the scene, or made twice, are put right too: this sentence is a model.
        repeat(MAX_PASSES) { LearnerErrors.find(text).forEach { c -> text = replaceWords(text, c.said, c.better) } }
        if (text.split(' ').size > MAX_WORDS) text = text.split(PARTS).firstOrNull { it.contains(first.better, ignoreCase = true) } ?: text
        return sentence(text)
    }

    private fun replaceWords(text: String, said: String, better: String): String =
        Regex("(?<!\\p{L})" + Regex.escape(said) + "(?!\\p{L})", RegexOption.IGNORE_CASE).replace(text) { better }

    private fun sentence(text: String): String {
        val t = text.trim().trimEnd(',', ';', ':').replaceFirstChar { it.uppercase() }
        return if (t.isEmpty() || t.last() in ".!?…") t else "$t."
    }

    fun add(kept: List<KeptAnswer>, fresh: List<SecondGo>, today: Long): List<KeptAnswer> {
        val new = fresh.distinctBy { it.better }
        return (kept.filter { k -> new.none { it.better == k.go.better } } + new.map { KeptAnswer(it, today) }).takeLast(CAP)
    }

    /** Up to [PER_ROUND] answers for today: from an earlier day, the ones waiting longest first. */
    fun due(kept: List<KeptAnswer>, today: Long): List<KeptAnswer> =
        kept.filter { it.addedDay < today && it.askedDay < today }.sortedBy { maxOf(it.addedDay, it.askedDay) }.take(PER_ROUND)

    fun answered(kept: List<KeptAnswer>, go: SecondGo, right: Boolean, today: Long): List<KeptAnswer> = kept.mapNotNull { k ->
        if (k.go.better != go.better) return@mapNotNull k
        val next = k.copy(askedDay = today, asked = k.asked + 1, right = if (right) k.right + 1 else 0)
        next.takeIf { it.right < RIGHT_DAYS && it.asked < MAX_ASKED }
    }

    fun serialize(kept: List<KeptAnswer>): String = kept.joinToString("\n") { k ->
        listOf(
            k.addedDay.toString(), k.askedDay.toString(), k.asked.toString(), k.right.toString(), if (k.go.manVoice) "1" else "0",
            k.go.question, k.go.said.orEmpty(), k.go.better, k.go.focus.orEmpty(),
        ).joinToString("\t") { it.replace(BREAKS, " ") }
    }

    /** Lines that do not parse are left out. */
    fun parse(text: String?): List<KeptAnswer> = text.orEmpty().lineSequence().mapNotNull { line ->
        val f = line.split('\t')
        if (f.size != FIELDS || f[5].isBlank() || f[7].isBlank()) return@mapNotNull null
        KeptAnswer(
            go = SecondGo(f[5], f[6].ifEmpty { null }, f[7], f[8].ifEmpty { null }, manVoice = f[4] == "1"),
            addedDay = f[0].toLongOrNull() ?: return@mapNotNull null,
            askedDay = f[1].toLongOrNull() ?: return@mapNotNull null,
            asked = f[2].toIntOrNull() ?: return@mapNotNull null,
            right = f[3].toIntOrNull() ?: return@mapNotNull null,
        )
    }.toList()
}
