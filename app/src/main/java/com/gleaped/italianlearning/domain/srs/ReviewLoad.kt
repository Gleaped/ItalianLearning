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

    /** True when no more core words should join the deck today. */
    fun pauseCoreWords(due: Int, reviewedToday: Int): Boolean = due + reviewedToday > CORE_WORDS_LIMIT

    fun shown(due: Int, reviewedToday: Int): Int = minOf(due, allowance(reviewedToday))

    /** True when more cards are waiting than today's allowance lets through. */
    fun eased(due: Int, reviewedToday: Int): Boolean = due > allowance(reviewedToday)
}
