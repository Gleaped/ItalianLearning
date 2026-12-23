package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.conversation.Scenario
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.srs.ReviewLoad
import kotlinx.serialization.Serializable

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
    /** A conversation; null while someone starting from zero has no lessons behind them. */
    val scene: PlanItem? = null,
    val examWork: PlanItem? = null,
    /** Days until the exam; null when no date is set. */
    val examDaysLeft: Int? = null,
)

/**
 * The day's one plan, at most four steps: old cards as a warm-up, something new, one thing that
 * changes from session to session (a text, a recording, a drill or older questions), and speaking to use it all.
 * One session in four is built around a text, which takes the lesson's place when there is no room for both:
 * reading and listening at length would otherwise never fit beside a lesson.
 * Pure Kotlin.
 */
object DayPlan {
    const val MAX_STEPS = 4

    /** Exam work comes one session in three, and every other one from ten weeks before the exam. */
    const val EXAM_SEASON_DAYS = 70

    /** A learner still at B1 starts on the exam's papers this long before it; they are written for B2. */
    const val EARLY_EXAM_DAYS = 180

    /** Missed items waiting before they take the drill's place. */
    private const val WEAK_MIN = 3

    /** Minutes a plan may run over its length before its middle step gets shorter or goes. */
    private const val SLACK = 7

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
        // Close to the exam its work takes the odd turns, so the conversations move to some of the others.
        val sceneTurn = d.round % 2 == 1 || (inSeason(d) && d.round % 4 == 0)
        val planned = speaking(d, preferScene = length == SessionLength.FULL || sceneTurn)
        val exam = examStep(d)
        // An exam task and a long conversation are too much for one sitting: the short speaking round then.
        val speaking = if (exam != null && listOfNotNull(review, exam, planned).sumOf { it.minutes } > length.minutes + SLACK) {
            speaking(d, preferScene = false)
        } else {
            planned
        }
        val fixed = listOfNotNull(review, lesson, speaking).sumOf { it.minutes }
        if (exam != null) {
            // Exam work takes the middle place, and the new lesson's too when both would be too much.
            val both = fixed + exam.minutes <= length.minutes + SLACK
            return listOfNotNull(review, lesson.takeIf { both }, exam, speaking)
        }
        val text = mainText(d)
        if (text != null) {
            val both = fixed + text.minutes <= length.minutes + SLACK
            return listOfNotNull(review, lesson.takeIf { both }, text, speaking)
        }
        val room = length.minutes + SLACK - fixed
        val options = middle(d)
        val middle = options.firstOrNull { it.minutes <= room } ?: options.firstOrNull().takeIf { lesson == null }
        return listOfNotNull(review, lesson, middle, speaking).take(MAX_STEPS)
    }

    private fun read(d: DayInput) = d.reading?.let { textStep("Leggi: ${it.title}", it) }

    private fun listen(d: DayInput) = d.listening?.let { textStep("Ascolta: ${it.title}", it) }

    /** The text of a session built around one: every fourth, reading and listening in turn. */
    private fun mainText(d: DayInput): SessionStep? = when (Math.floorMod(d.round, 8)) {
        2 -> read(d) ?: listen(d)
        6 -> listen(d) ?: read(d)
        else -> null
    }

    /** What the changing step can be this time, the one whose turn it is first. */
    private fun middle(d: DayInput): List<SessionStep> {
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
        val turns = listOf(drill, listen(d), null, drill, older, read(d), null, older)
        // When it cannot come today, a drill or older questions, not the same one twice running for long.
        val fallback = if (d.round % 2 == 0) listOf(drill, older) else listOf(older, drill)
        return (listOf(turns[Math.floorMod(d.round, turns.size)]) + fallback + read(d) + listen(d)).filterNotNull().distinct()
    }

    /** True when this session has room for the exam: only with a date, from B1 up. */
    fun isExamTurn(d: DayInput): Boolean {
        val left = d.examDaysLeft ?: return false
        val level = StartLevel.LEVEL_ORDER.indexOf(d.level)
        val b1 = StartLevel.LEVEL_ORDER.indexOf("B1")
        if (left < 0 || level < b1 || (level == b1 && left > EARLY_EXAM_DAYS)) return false
        val every = if (inSeason(d)) 2 else 3
        return d.round % every == every - 1
    }

    private fun inSeason(d: DayInput): Boolean = d.examWork != null && d.examDaysLeft in 0..EXAM_SEASON_DAYS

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
        val scene = d.scene
            ?.let { SessionStep(StepKind.TALK, "Conversazione: ${it.title}", it.minutes.coerceAtLeast(1), route = TALK_ROUTE, scene = it.id) }
        return if (preferScene) scene ?: round else round ?: scene
    }

    const val TALK_ROUTE = "conversation"

    /** The scene to play next: the least played at the learner's level or the one below; easier ones only when there are none. */
    fun sceneFor(scenes: List<Scenario>, timesDone: Map<String, Int>, level: String): PlanItem? {
        val order = StartLevel.LEVEL_ORDER
        val mine = order.indexOf(level)
        val open = scenes.filter { order.indexOf(it.level) in 0..mine }
        return open.filter { order.indexOf(it.level) >= mine - 1 }.ifEmpty { open }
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
@Serializable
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
