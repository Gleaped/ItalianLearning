package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.conversation.Scenario
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.srs.ReviewLoad

/** How much time the learner has today. */
enum class SessionLength(val label: String, val minutes: Int) {
    SHORT("Breve", 5),
    NORMAL("Normale", 15),
    FULL("Completa", 25),
    ;

    companion object {
        /** After this many days away, the short session is offered first. */
        const val LONG_GAP_DAYS = 7

        fun of(id: String?): SessionLength = entries.firstOrNull { it.name == id } ?: NORMAL

        /** The length selected when Today opens: the last choice, or the short one after a long time away. */
        fun suggested(last: SessionLength, daysAway: Int): SessionLength = if (daysAway >= LONG_GAP_DAYS) SHORT else last
    }
}

/** A lesson, text or scene the plan can offer. */
data class PlanItem(val id: String, val title: String, val minutes: Int, val unitId: String = "")

/** What there is to do today. */
data class DayInput(
    /** Sessions finished so far: what alternates goes by this, so nobody who skips days gets the same thing every time. */
    val round: Int,
    /** The level being studied, e.g. "A2". */
    val level: String,
    val reviewReady: Int = 0,
    val lesson: PlanItem? = null,
    val reading: PlanItem? = null,
    val listening: PlanItem? = null,
    val weakDue: Int = 0,
    val drill: DailyDrill? = null,
    /** Enough finished lessons for a round of older questions with the rules shuffled ([DailyMix]). */
    val mixAvailable: Boolean = false,
    val speakAvailable: Boolean = false,
    val speakDoneToday: Boolean = false,
    val scene: PlanItem? = null,
    val examWork: PlanItem? = null,
    /** Days until the exam; null when no date is set. */
    val examDaysLeft: Int? = null,
)

/**
 * The day's one plan, at most four steps: old cards as a warm-up, something new, one thing that
 * changes from session to session (a text, a recording, a drill or older questions), and speaking to use it all.
 * Pure Kotlin.
 */
object DayPlan {
    const val MAX_STEPS = 4

    /** Exam work comes one session in three, and every other one from ten weeks before the exam. */
    const val EXAM_SEASON_DAYS = 70

    /** Missed items waiting before they take the drill's place. */
    private const val WEAK_MIN = 3

    /** Minutes a plan may run over its length before its middle step gets shorter or goes. */
    private const val SLACK = 6

    fun plan(length: SessionLength, input: DayInput): List<SessionStep> = when (length) {
        SessionLength.SHORT -> short(input)
        else -> full(length, input)
    }

    /** Five minutes: a lesson one time, cards and speaking the next. */
    private fun short(d: DayInput): List<SessionStep> {
        val lesson = d.lesson?.let(::lessonStep)
        val keepUp = listOfNotNull(review(d), speaking(d, preferScene = false))
        return if (lesson != null && (d.round % 2 == 0 || keepUp.isEmpty())) listOf(lesson) else keepUp
    }

    private fun full(length: SessionLength, d: DayInput): List<SessionStep> {
        val review = review(d)
        val lesson = d.lesson?.let(::lessonStep)
        // The longer session always ends in a conversation, the normal one every other time.
        val speaking = speaking(d, preferScene = length == SessionLength.FULL || d.round % 2 == 1)
        val exam = examStep(d)
        val fixed = listOfNotNull(review, lesson, speaking).sumOf { it.minutes }
        if (exam != null) {
            // Exam work takes the middle place, and the new lesson's too when both would be too much.
            val both = fixed + exam.minutes <= length.minutes + SLACK
            return listOfNotNull(review, lesson.takeIf { both }, exam, speaking)
        }
        val room = length.minutes + SLACK - fixed
        val options = middle(d)
        val middle = options.firstOrNull { it.minutes <= room } ?: options.firstOrNull().takeIf { lesson == null }
        return listOfNotNull(review, lesson, middle, speaking).take(MAX_STEPS)
    }

    /** What the changing step can be this time, the one whose turn it is first. */
    private fun middle(d: DayInput): List<SessionStep> {
        val read = d.reading?.let { textStep("Leggi: ${it.title}", it) }
        val listen = d.listening?.let { textStep("Ascolta: ${it.title}", it) }
        val drill = when {
            d.weakDue >= WEAK_MIN -> {
                val items = minOf(d.weakDue, WeakSpots.SESSION_SIZE)
                SessionStep(StepKind.WEAK, Practice.TITLE, ((items + 1) / 2).coerceAtLeast(1), Practice.UNIT_ID, Practice.WEAK_LESSON_ID)
            }
            else -> d.drill?.let { SessionStep(StepKind.DRILL, it.label, 3, route = it.route) }
        }
        // What earlier lessons taught comes back mixed up; otherwise a rule is met in its own unit and then dropped.
        val older = if (d.mixAvailable) {
            SessionStep(StepKind.MIX, Practice.MIX_TITLE, (DailyMix.SIZE + 1) / 2, Practice.UNIT_ID, Practice.MIX_LESSON_ID)
        } else {
            null
        }
        val turns = listOf(read, listen, drill, older)
        val first = Math.floorMod(d.round, turns.size)
        return turns.indices.mapNotNull { turns[(first + it) % turns.size] }
    }

    /** True when this session has room for the exam: only with a date, from B1 up. */
    fun isExamTurn(d: DayInput): Boolean {
        val left = d.examDaysLeft ?: return false
        if (left < 0 || StartLevel.LEVEL_ORDER.indexOf(d.level) < StartLevel.LEVEL_ORDER.indexOf("B1")) return false
        val every = if (left <= EXAM_SEASON_DAYS) 2 else 3
        return d.round % every == every - 1
    }

    private fun examStep(d: DayInput): SessionStep? =
        d.examWork?.takeIf { isExamTurn(d) }?.let { SessionStep(StepKind.EXAM, it.title, it.minutes.coerceAtLeast(1), it.unitId, it.id) }

    private fun review(d: DayInput): SessionStep? {
        if (d.reviewReady <= 0) return null
        val cards = minOf(d.reviewReady, ReviewLoad.DAILY_CAP)
        return SessionStep(StepKind.REVIEW, "Ripasso", ((cards + 5) / 6).coerceAtLeast(1))
    }

    private fun lessonStep(l: PlanItem) = SessionStep(StepKind.LESSON, l.title, l.minutes.coerceAtLeast(1), l.unitId, l.id)

    private fun textStep(label: String, t: PlanItem) = SessionStep(StepKind.TEXT, label, t.minutes.coerceAtLeast(1), t.unitId, t.id)

    private fun speaking(d: DayInput, preferScene: Boolean): SessionStep? {
        val round = SessionStep(StepKind.SPEAK, Practice.SPEAK_TITLE, 3, Practice.UNIT_ID, Practice.SPEAK_LESSON_ID)
            .takeIf { d.speakAvailable && !d.speakDoneToday }
        // A conversation needs a few lessons behind it, like the speaking round.
        val scene = d.scene?.takeIf { d.speakAvailable }
            ?.let { SessionStep(StepKind.TALK, "Conversazione: ${it.title}", it.minutes.coerceAtLeast(1), route = TALK_ROUTE, scene = it.id) }
        return if (preferScene) scene ?: round else round ?: scene
    }

    const val TALK_ROUTE = "conversation"

    /** The scene to play next: at the learner's level or the nearest one below, the least played first. */
    fun sceneFor(scenes: List<Scenario>, timesDone: Map<String, Int>, level: String): PlanItem? {
        val order = StartLevel.LEVEL_ORDER
        val mine = order.indexOf(level)
        return scenes.filter { order.indexOf(it.level) in 0..mine }
            .sortedWith(
                compareBy<Scenario> { timesDone[it.id] ?: 0 }
                    .thenByDescending { order.indexOf(it.level) }
                    .thenBy { it.title },
            )
            .firstOrNull()
            ?.let { PlanItem(it.id, it.title, it.minutes) }
    }
}

/**
 * What the learner did well during one session, collected as it happens, for the closing screen.
 * Never what went wrong. Pure Kotlin.
 */
data class SessionLog(
    /** Sentences the learner said or wrote correctly. */
    val said: List<String> = emptyList(),
    /** Things missed before and right today. */
    val learned: List<String> = emptyList(),
    /** Course lines heard today, to listen to once more. */
    val lines: List<String> = emptyList(),
) {
    fun withSaid(text: String): SessionLog = if (words(text) < MIN_WORDS) this else copy(said = add(said, text))
    fun withLearned(text: String): SessionLog = if (text.isBlank() || text.length > MAX_LENGTH) this else copy(learned = add(learned, text))
    fun withLine(text: String): SessionLog = if (words(text) < MIN_WORDS) this else copy(lines = add(lines, text))

    /** One or two sentences worth showing: the longest, in the order they were said. */
    fun best(count: Int = 2): List<String> {
        val chosen = said.sortedByDescending { words(it) }.take(count).toSet()
        return said.filter { it in chosen }
    }

    private fun words(text: String): Int = text.trim().split(' ').count { it.isNotBlank() }

    private fun add(list: List<String>, text: String): List<String> {
        val clean = text.trim().replaceFirstChar { it.uppercase() }
        return if (list.any { it.equals(clean, ignoreCase = true) }) list else (list + clean).takeLast(MAX_KEPT)
    }

    private companion object {
        const val MIN_WORDS = 3
        const val MAX_LENGTH = 90
        const val MAX_KEPT = 40
    }
}
