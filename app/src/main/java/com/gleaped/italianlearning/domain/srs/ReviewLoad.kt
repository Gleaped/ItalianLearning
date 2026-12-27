package com.gleaped.italianlearning.domain.srs

/** What a review session offers today: due cards (after the daily cap), new cards, and whether a backlog is being eased. */
data class ReviewCounts(val due: Int, val fresh: Int, val eased: Boolean = false)

/**
 * A daily limit on old cards, so a gap of a few days (or a big new deck) never turns into
 * a pile of hundreds. The rest simply wait and come back on the next days (see [pick] for which).
 */
object ReviewLoad {
    const val DAILY_CAP = 40

    /** Over this many old cards in a day, new cards nearly stop until the pile is down. */
    private const val HEAVY = DAILY_CAP * 2
    private const val TRICKLE = 2

    /** Core words come from outside the lessons, so they are the first to wait. */
    private const val CORE_WORDS_LIMIT = 30

    /** After this many days without practice the first days back are gentler. */
    private const val LONG_GAP = 7

    /** The cap on the first, second and third day of practice after a long gap. */
    private val RETURN_CAPS = listOf(10, 15, 20)

    /** Today's cap on old cards: [DAILY_CAP], or fewer on the first three days of practice after a gap ([activeDays] as epoch days). */
    fun cap(activeDays: Collection<Long>, today: Long): Int {
        val days = (activeDays.filter { it < today }.toSet() + today).sortedDescending()
        val back = RETURN_CAPS.indices.firstOrNull { i -> i + 1 < days.size && days[i] - days[i + 1] >= LONG_GAP } ?: return DAILY_CAP
        return RETURN_CAPS[back]
    }

    /** How many more old cards today's session may show, given those already reviewed today. */
    fun allowance(reviewedToday: Int, cap: Int = DAILY_CAP): Int = (cap - reviewedToday).coerceAtLeast(0)

    /**
     * New cards for today out of the learner's own [perDay] setting: all of them on a normal day, half when
     * old cards have piled up, a couple when the pile is large. The load counts cards [due] and those already
     * [reviewedToday], so reviewing does not make new cards appear halfway through a session. On a gentler day
     * back ([cap] below the usual) only a couple are new while old cards are still waiting.
     */
    fun newAllowance(due: Int, reviewedToday: Int, perDay: Int, cap: Int = DAILY_CAP): Int {
        val load = due + reviewedToday
        return when {
            cap < DAILY_CAP && load > cap -> minOf(perDay, TRICKLE)
            load <= DAILY_CAP -> perDay
            load <= HEAVY -> (perDay + 1) / 2
            else -> minOf(perDay, TRICKLE)
        }
    }

    /** What is left of [newAllowance] after the new cards already met today. */
    fun newLeft(due: Int, reviewedToday: Int, perDay: Int, introducedToday: Int, cap: Int = DAILY_CAP): Int =
        (newAllowance(due, reviewedToday, perDay, cap) - introducedToday).coerceAtLeast(0)

    /** New cards in a session that shows only a few cards, so the old ones still get most of the room. */
    private const val SMALL_NEW = 6

    /** How many (old, new) cards a session limited to [limit] cards shows, out of what the day allows; 0 means no limit. */
    fun split(due: Int, fresh: Int, limit: Int): Pair<Int, Int> {
        if (limit <= 0) return due to fresh
        val new = minOf(fresh, SMALL_NEW, limit / 3)
        val old = minOf(due, limit - new)
        return old to minOf(fresh, limit - old, if (due > limit - new) new else limit)
    }

    /**
     * True when there is room for the other direction of a word (meaning shown, Italian asked) beside the word itself.
     * On a full day the twin takes the word's own turn instead, and the word waits one more interval ([afterTwin]):
     * saying a word matters most to whoever has many cards, and the pile gets no higher.
     */
    fun roomForTwin(due: Int, reviewedToday: Int): Boolean = due + reviewedToday <= DAILY_CAP

    /** The day a word comes back when its twin has taken the turn it had on [due], [interval] days after its last one. */
    fun afterTwin(due: Long, interval: Int): Long = due + interval.coerceAtLeast(1)

    /** True when no more core words should join the deck today. */
    fun pauseCoreWords(due: Int, reviewedToday: Int): Boolean = due + reviewedToday > CORE_WORDS_LIMIT

    fun shown(due: Int, reviewedToday: Int, cap: Int = DAILY_CAP): Int = minOf(due, allowance(reviewedToday, cap))

    /**
     * The [count] cards of [waiting] that today's session shows, by the chance [recall] that each is still known.
     *
     * The weakest come first. In a simulated year of 25 cards a day, the other order left about 45 cards waiting for
     * months, by which time they were forgotten; this one leaves none, and more words are known at the end, also after
     * a break of up to two months. Only the gentler first days back after such a break ([cap] below the usual) start
     * with the words most likely still known.
     */
    fun <T> pick(waiting: List<T>, count: Int, cap: Int = DAILY_CAP, recall: (T) -> Double): List<T> = when {
        count >= waiting.size -> waiting
        cap < DAILY_CAP -> waiting.sortedByDescending(recall).take(count)
        else -> waiting.sortedBy(recall).take(count)
    }

    /**
     * The [count] new words of a day. The learner's own words ([own]) lead; of the places left, two in three go to the
     * unit being studied now ([recent]) and the rest to those that have waited longest ([inOrder], own words first).
     *
     * Lessons bring words faster than short sessions let them in, so with the oldest always first a word met today
     * could wait for months, and be forgotten, before it was asked once.
     */
    fun <T> newWords(inOrder: List<T>, recent: List<T>, count: Int, id: (T) -> String, own: (T) -> Boolean): List<T> {
        val mine = inOrder.filter(own)
        val room = (count - mine.size).coerceAtLeast(0)
        val now = recent.take((room * 2 + 2) / 3)
        return (mine + now + inOrder.filterNot(own) + recent).distinctBy(id).take(count)
    }

    /** True when more cards are waiting than today's allowance lets through. */
    fun eased(due: Int, reviewedToday: Int, cap: Int = DAILY_CAP): Boolean = due > allowance(reviewedToday, cap)
}
