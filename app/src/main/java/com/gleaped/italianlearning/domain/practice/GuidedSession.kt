package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.feedback.ErrorKind
import com.gleaped.italianlearning.domain.srs.ReviewLoad

enum class StepKind { REVIEW, LESSON, WEAK, DRILL, SPEAK }

/**
 * One step of the guided session. Review opens the deck, a drill opens its own screen at [route],
 * and every other step runs in the lesson player as [unitId]/[lessonId].
 */
data class SessionStep(
    val kind: StepKind,
    val label: String,
    val minutes: Int,
    val unitId: String = "",
    val lessonId: String = "",
    val route: String = "",
)

/** The Palestra drills that take turns as the session's short drill, one a day. Routes match the app's navigation. */
enum class DailyDrill(val label: String, val route: String) {
    TRAPS("Trappole", "traps"),
    PRONOUNS("Pronomi", "pronouns"),
    NUMBERS("Numeri al volo", "numbers"),
    PREPOSITIONS("Preposizioni", "prepositions"),
    VERBS("Coniuga", "verbs"),
    FORMAL("Dare del Lei", "formal"),
    CONNECTORS("Connettivi", "connectors"),
    COLLOCATIONS("Collocazioni", "collocations"),
    ;

    companion object {
        /** Today's drill: they rotate, so over a week every one comes round (interleaved practice). */
        fun forDay(epochDay: Long): DailyDrill = entries[Math.floorMod(epochDay, entries.size.toLong()).toInt()]

        /** The drill that trains the skill behind a kind of mistake, where there is one. */
        fun forError(kind: ErrorKind?): DailyDrill? = when (kind) {
            ErrorKind.PREPOSITION, ErrorKind.ARTICLE -> PREPOSITIONS
            ErrorKind.ENDING -> VERBS
            ErrorKind.WORD_ORDER -> PRONOUNS
            ErrorKind.WORD_CHOICE -> TRAPS
            else -> null
        }

        /** Items due again before a drill's memory outranks the rotation. */
        const val REVISIT_MIN = 3

        /**
         * Today's drill, adapted: on even days the one that targets the learner's commonest recent
         * mistake (if a drill trains it); otherwise the drill with the most items due again
         * ([revisit], at least [REVISIT_MIN]), so spaced practice happens on time; otherwise the
         * rotation, so practice stays interleaved.
         */
        fun choose(epochDay: Long, topError: ErrorKind?, revisit: Map<DailyDrill, Int> = emptyMap()): DailyDrill =
            forError(topError)?.takeIf { epochDay % 2 == 0L }
                ?: revisit.filterValues { it >= REVISIT_MIN }.maxWithOrNull(compareBy<Map.Entry<DailyDrill, Int>> { it.value }.thenBy { -it.key.ordinal })?.key
                ?: forDay(epochDay)
    }
}

/**
 * "La sessione di oggi": one button that runs the day's practice in a sensible order, so the
 * learner never has to choose. Retrieval first as a warm-up (old cards), then something new
 * (the next lesson), then the items missed lately, and speaking last to use what came up.
 */
object GuidedSession {
    /** The next lesson to offer: its unit and lesson ids, title and length in minutes. */
    data class NextLesson(val unitId: String, val lessonId: String, val title: String, val minutes: Int)

    fun plan(
        reviewReady: Int,
        lesson: NextLesson?,
        weakDue: Int,
        speakAvailable: Boolean,
        speakDoneToday: Boolean,
        /** The day's short drill, or null to leave it out (for example when the learner has turned it off). */
        drill: DailyDrill? = null,
    ): List<SessionStep> = buildList {
        if (reviewReady > 0) {
            val cards = minOf(reviewReady, ReviewLoad.DAILY_CAP)
            add(SessionStep(StepKind.REVIEW, "Ripasso", ((cards + 5) / 6).coerceAtLeast(1)))
        }
        if (lesson != null) {
            add(SessionStep(StepKind.LESSON, lesson.title, lesson.minutes.coerceAtLeast(1), lesson.unitId, lesson.lessonId))
        }
        if (weakDue > 0) {
            val items = minOf(weakDue, WeakSpots.SESSION_SIZE)
            add(SessionStep(StepKind.WEAK, Practice.TITLE, ((items + 1) / 2).coerceAtLeast(1), Practice.UNIT_ID, Practice.WEAK_LESSON_ID))
        }
        // A short drill on one skill, after the lesson has warmed things up; it never needs content unlocked.
        if (drill != null && (lesson != null || reviewReady > 0 || weakDue > 0)) {
            add(SessionStep(StepKind.DRILL, drill.label, 3, route = drill.route))
        }
        if (speakAvailable && !speakDoneToday) {
            add(SessionStep(StepKind.SPEAK, Practice.SPEAK_TITLE, 3, Practice.UNIT_ID, Practice.SPEAK_LESSON_ID))
        }
    }

    fun minutes(steps: List<SessionStep>): Int = steps.sumOf { it.minutes }

    /** Drills in a revisit chain, at most. */
    const val REVISIT_DRILLS = 4

    /**
     * "Ripassa tutto": one drill after another, every Palestra drill with items due again, most due
     * first, so spaced practice is one tap instead of a tour of the Palestra. Each round takes its
     * due items first. About a minute for every three items, at least two and at most five a drill.
     */
    fun revisit(due: Map<DailyDrill, Int>): List<SessionStep> =
        due.filterValues { it > 0 }.entries
            .sortedWith(compareByDescending<Map.Entry<DailyDrill, Int>> { it.value }.thenBy { it.key.ordinal })
            .take(REVISIT_DRILLS)
            .map { (drill, n) -> SessionStep(StepKind.DRILL, drill.label, ((n + 2) / 3).coerceIn(2, 5), route = drill.route) }
}

/** A guided session under way: its steps and the one being done now. */
data class ActiveSession(
    val steps: List<SessionStep>,
    val index: Int = 0,
    /** True for the day's session, which marks the day done; false for a Palestra revisit chain. */
    val daily: Boolean = true,
) {
    val current: SessionStep? get() = steps.getOrNull(index)
    val finished: Boolean get() = index >= steps.size

    fun advance(): ActiveSession = copy(index = (index + 1).coerceAtMost(steps.size))

    /** True when the lesson player is showing the current step. */
    fun isCurrentLesson(unitId: String, lessonId: String): Boolean =
        current?.let { it.kind != StepKind.REVIEW && it.kind != StepKind.DRILL && it.unitId == unitId && it.lessonId == lessonId } == true

    /** True when the drill screen at [route] is the current step. */
    fun isCurrentDrill(route: String?): Boolean = current?.let { it.kind == StepKind.DRILL && it.route == route } == true

    val onReview: Boolean get() = current?.kind == StepKind.REVIEW
}
