package com.gleaped.italianlearning.domain.practice

/** A deck word for the hands-free round: Italian, its English prompt, and how the deck sees it. */
data class WalkCard(
    val id: String,
    val italian: String,
    val english: String,
    val dueEpochDay: Long,
    val lapses: Int,
    val firstEpochDay: Long?,
)

/** One prompt in the round: [card] is an index into the chosen cards, [pass] 0 the first time. */
data class WalkStep(val card: Int, val pass: Int)

/**
 * "In cammino": a hands-free, eyes-free round over deck words, for a walk or the commute.
 * English prompt, a pause to say the Italian aloud, then the Italian twice. Each word comes back
 * after a few others and again later in the round (graduated-interval recall), so it is
 * retrieved three times at growing gaps. It is extra practice: the deck's schedule is untouched.
 */
object WalkRound {
    const val SIZE = 12

    /** Gaps, in steps, before a word's second and third showing. */
    val GAPS = listOf(3, 7)

    /** Seconds of silence for the learner to answer, and between the two hearings of the answer. */
    const val ANSWER_PAUSE_MS = 3_500L
    const val REPEAT_PAUSE_MS = 900L
    const val AFTER_PAUSE_MS = 1_600L

    /**
     * Picks the words most worth a hands-free pass: started cards only (it is retrieval, not
     * first exposure), the ones due soonest and the ones forgotten most, then the newest.
     */
    fun choose(cards: List<WalkCard>, today: Long, size: Int = SIZE): List<WalkCard> =
        cards.asSequence()
            .filter { it.firstEpochDay != null && it.italian.isNotBlank() && it.english.isNotBlank() }
            .sortedWith(
                compareBy<WalkCard>(
                    { (it.dueEpochDay - today).coerceAtLeast(0) / 3 },
                    { -it.lapses },
                    { -(it.firstEpochDay ?: 0L) },
                    { it.id },
                ),
            )
            .distinctBy { it.italian.lowercase() }
            .take(size)
            .toList()

    /** The order of prompts for [count] words: each word three times, at growing gaps. */
    fun sequence(count: Int): List<WalkStep> {
        val out = ArrayList<WalkStep>()
        // (step at which it is due, card, pass)
        val pending = ArrayList<Triple<Int, Int, Int>>()
        var next = 0
        while (next < count || pending.isNotEmpty()) {
            val due = pending.filter { it.first <= out.size }.minByOrNull { it.first }
            val step = when {
                due != null -> {
                    pending.remove(due)
                    WalkStep(due.second, due.third)
                }
                next < count -> WalkStep(next++, 0)
                else -> {
                    // Nothing new left: bring the earliest repeat forward.
                    val first = pending.minBy { it.first }
                    pending.remove(first)
                    WalkStep(first.second, first.third)
                }
            }
            out += step
            GAPS.getOrNull(step.pass)?.let { gap -> pending += Triple(out.size + gap, step.card, step.pass + 1) }
        }
        return out
    }

    /** The English to say as the prompt: the first meaning, without notes in brackets. */
    fun prompt(back: String): String =
        back.split(';', '\n').first()
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd(',', '.')
}
