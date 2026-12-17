package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.srs.ReviewLoad

enum class StepKind { REVIEW, LESSON, WEAK, SPEAK }

/** One step of the guided session. Every step but review runs in the lesson player as [unitId]/[lessonId]. */
data class SessionStep(
    val kind: StepKind,
    val label: String,
    val minutes: Int,
    val unitId: String = "",
    val lessonId: String = "",
)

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
        if (speakAvailable && !speakDoneToday) {
            add(SessionStep(StepKind.SPEAK, Practice.SPEAK_TITLE, 3, Practice.UNIT_ID, Practice.SPEAK_LESSON_ID))
        }
    }

    fun minutes(steps: List<SessionStep>): Int = steps.sumOf { it.minutes }
}

/** A guided session under way: its steps and the one being done now. */
data class ActiveSession(val steps: List<SessionStep>, val index: Int = 0) {
    val current: SessionStep? get() = steps.getOrNull(index)
    val finished: Boolean get() = index >= steps.size

    fun advance(): ActiveSession = copy(index = (index + 1).coerceAtMost(steps.size))

    /** True when the lesson player is showing the current step. */
    fun isCurrentLesson(unitId: String, lessonId: String): Boolean =
        current?.let { it.kind != StepKind.REVIEW && it.unitId == unitId && it.lessonId == lessonId } == true

    val onReview: Boolean get() = current?.kind == StepKind.REVIEW
}
