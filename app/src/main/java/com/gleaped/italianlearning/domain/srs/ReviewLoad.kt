package com.gleaped.italianlearning.domain.srs

/** What a review session offers today: due cards (after the daily cap), new cards, and whether a backlog is being eased. */
data class ReviewCounts(val due: Int, val fresh: Int, val eased: Boolean = false)

/**
 * A daily limit on old cards, so a gap of a few days (or a big new deck) never turns into
 * a pile of hundreds. The rest simply wait, oldest first, and come back on the next days.
 */
object ReviewLoad {
    const val DAILY_CAP = 40

    /** Over this many old cards in a day, new cards nearly stop until the pile is down. */
    private const val HEAVY = DAILY_CAP * 2
    private const val TRICKLE = 2

    /** Core words come from outside the lessons, so they are the first to wait. */
    private const val CORE_WORDS_LIMIT = 30

    /** How many more old cards today's session may show, given those already reviewed today. */
    fun allowance(reviewedToday: Int): Int = (DAILY_CAP - reviewedToday).coerceAtLeast(0)

    /**
     * New cards for today out of the learner's own [perDay] setting: all of them on a normal day, half when
     * old cards have piled up, a couple when the pile is large. The load counts cards [due] and those already
     * [reviewedToday], so reviewing does not make new cards appear halfway through a session.
     */
    fun newAllowance(due: Int, reviewedToday: Int, perDay: Int): Int {
        val load = due + reviewedToday
        return when {
            load <= DAILY_CAP -> perDay
            load <= HEAVY -> (perDay + 1) / 2
            else -> minOf(perDay, TRICKLE)
        }
    }

    /** What is left of [newAllowance] after the new cards already met today. */
    fun newLeft(due: Int, reviewedToday: Int, perDay: Int, introducedToday: Int): Int =
        (newAllowance(due, reviewedToday, perDay) - introducedToday).coerceAtLeast(0)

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

    fun shown(due: Int, reviewedToday: Int): Int = minOf(due, allowance(reviewedToday))

    /** True when more cards are waiting than today's allowance lets through. */
    fun eased(due: Int, reviewedToday: Int): Boolean = due > allowance(reviewedToday)
}
