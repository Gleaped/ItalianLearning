package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.domain.speech.SpeakableText
import kotlin.random.Random

/** A deck word for the hands-free round: Italian, its English prompt, and how the deck sees it. */
data class WalkCard(
    val id: String,
    val italian: String,
    val english: String,
    val dueEpochDay: Long,
    val lapses: Int,
    val firstEpochDay: Long?,
    /** A short sentence with the word in it, for its later showings; null when there is none. */
    val example: String? = null,
)

/** A question of "Botta e risposta" and one way to answer it. */
data class WalkQuestion(val id: String, val question: String, val answer: String, val manVoice: Boolean, /** Who says the answer; null for the voice its words ask for. */ val answerVoice: Boolean? = manVoice)

/** One prompt in the round: [card] is an index into the chosen cards, [pass] 0 the first time. */
data class WalkStep(val card: Int, val pass: Int)

/**
 * "In cammino": a hands-free, eyes-free round over deck words, for a walk or the commute.
 * English prompt, a pause to say the Italian aloud, then the Italian twice. Each word comes back
 * after a few others and again later in the round (graduated-interval recall), so it is
 * retrieved three times at growing gaps. From the second time a sentence takes the place of the repeat. It is extra practice: the deck's schedule is untouched.
 */
object WalkRound {
    const val SIZE = 12

    /** Gaps, in steps, before a word's second and third showing. */
    val GAPS = listOf(3, 7)

    /** Seconds of silence for the learner to answer, and between the two hearings of the answer. */
    const val ANSWER_PAUSE_MS = 3_500L
    const val REPEAT_PAUSE_MS = 900L
    const val AFTER_PAUSE_MS = 1_600L

    /** Days a word rests after a walk, so the next walk brings others. */
    const val REST_DAYS = 3

    /** Words that keep slipping, at most this many in a round: a walk is not a list of failures. */
    const val SLIPPING = 4

    /**
     * Picks the words most worth a hands-free pass: started cards only (it is retrieval, not
     * first exposure), the ones due soonest and the ones forgotten most, then the newest. Words of the last
     * walks ([walked], card id to day) rest first, and come back only when there are too few others.
     */
    fun choose(cards: List<WalkCard>, today: Long, size: Int = SIZE, walked: Map<String, Long> = emptyMap()): List<WalkCard> {
        val ranked = ranked(cards, today)
        val (resting, ready) = ranked.partition { c -> walked[c.id]?.let { today - it < REST_DAYS } == true }
        val slipping = ready.filter { it.lapses >= 2 }.drop(SLIPPING).toSet()
        return (ready.filter { it !in slipping } + slipping + resting.sortedBy { walked[it.id] }).take(size)
    }

    /** The words of the last walks as text, "id=day" a line; days that no longer matter are dropped. */
    fun encodeWalked(walked: Map<String, Long>, today: Long): String =
        walked.filterValues { today - it < REST_DAYS }.entries.joinToString("\n") { "${it.key}=${it.value}" }

    fun decodeWalked(text: String): Map<String, Long> =
        text.lines().mapNotNull { l -> l.substringAfterLast('=').toLongOrNull()?.let { l.substringBeforeLast('=') to it } }.toMap()

    /**
     * "Botta e risposta": questions of finished lessons to answer aloud in one's own words, with an answer to hear after.
     * Only those one can follow by ear: a real question, not long, with no text or picture and no words that must be used.
     */
    fun questions(candidates: List<MixCandidate>, today: Long, walked: Map<String, Long>, random: Random, size: Int = QUESTIONS): List<WalkQuestion> {
        val all = candidates.mapNotNull { c ->
            val e = c.exercise as? SpeakRespond ?: return@mapNotNull null
            val asked = SpeakableText.italianPart(e.prompt)
            val words = asked.split(' ').size
            val fits = '?' in asked && words <= MAX_QUESTION_WORDS && e.image == null && e.modelAnswer.isNotBlank() &&
                e.modelAnswer.split(' ').size <= MAX_ANSWER_WORDS && !NEEDS_THE_PAGE.containsMatchIn(asked)
            if (fits) WalkQuestion("q:${c.lessonId}/${c.exerciseIndex}", asked, e.modelAnswer, e.manVoice, e.manVoice.takeUnless { e.modelInOwnVoice }) else null
        }.distinctBy { it.question }
        val (resting, ready) = all.shuffled(random).partition { q -> walked[q.id]?.let { today - it < REST_DAYS } == true }
        return (ready + resting).take(size)
    }

    const val QUESTIONS = 8

    /** Fewer questions than this make no round. */
    const val MIN_QUESTIONS = 4
    private const val MAX_QUESTION_WORDS = 24
    private const val MAX_ANSWER_WORDS = 32
    private val NEEDS_THE_PAGE = Regex("(?i)(?<!\\p{L})(usa|usando|articolo|testo|foto|immagine|brano|grafico|tabella)(?!\\p{L})|[«…]")

    /** Time to answer a question in one's own words, and to say the answer after the voice. */
    const val QUESTION_PAUSE_MS = 9_000L
    fun echoPause(answer: String): Long = 1_000L + 420L * answer.split(' ').size

    private fun ranked(cards: List<WalkCard>, today: Long): List<WalkCard> =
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

    /** An example short enough to take in by ear alone. */
    fun example(text: String?): String? = text?.trim()?.takeIf { it.length in 1..MAX_EXAMPLE }

    private const val MAX_EXAMPLE = 70

    /** The English to say as the prompt: the first meaning, without notes in brackets. */
    fun prompt(back: String): String =
        back.split(';', '\n').first()
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd(',', '.')
}
