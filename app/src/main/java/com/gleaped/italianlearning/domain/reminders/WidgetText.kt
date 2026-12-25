package com.gleaped.italianlearning.domain.reminders

import com.gleaped.italianlearning.domain.practice.GuidedSession
import com.gleaped.italianlearning.domain.practice.DayPlan
import com.gleaped.italianlearning.domain.practice.SessionStep

/** What the next session holds, in the words of the plan on Oggi: kept so the widget can say it without working out the plan. */
data class PlanHint(val title: String, val about: String, val minutes: Int) {
    fun encode(): String = listOf(title, about, minutes.toString()).joinToString("\n")

    companion object {
        fun of(steps: List<SessionStep>): PlanHint? =
            DayPlan.highlight(steps)?.let { PlanHint(it.title, it.about, GuidedSession.minutes(steps)) }

        fun decode(raw: String?): PlanHint? {
            val lines = raw?.split("\n") ?: return null
            if (lines.size != 3 || lines[0].isBlank()) return null
            return PlanHint(lines[0], lines[1], lines[2].toIntOrNull() ?: return null)
        }
    }
}

/** What the home-screen widget says: a headline and one line under it. Calm, never a pile of numbers. */
object WidgetText {
    /** Above this many cards the widget gives no count, as the reminders do. */
    const val QUIET_ABOVE = 20

    /** With [next], the widget and Oggi name the same thing; the cards are part of that plan and need no line of their own. */
    fun of(reviewReady: Int, practicedToday: Boolean, next: PlanHint? = null): Pair<String, String> = when {
        next != null && practicedToday -> "Fatto per oggi ✓" to "Domani: ${next.title}"
        next != null -> next.title to "${next.about}. Today's plan, about ${next.minutes} min."
        practicedToday && reviewReady == 0 -> "Fatto per oggi ✓" to "Nicely done. Anything more is a bonus."
        practicedToday -> "Ben fatto, oggi hai già studiato" to "A few review cards are there if you feel like more."
        reviewReady == 0 -> "Ti va una lezione?" to "Nothing to review. A short lesson, whenever you like."
        reviewReady == 1 -> "Un po' di ripasso?" to "One card is ready, less than a minute."
        reviewReady <= QUIET_ABOVE -> "Un po' di ripasso?" to "$reviewReady cards are ready, about ${(reviewReady + 5) / 6} min."
        else -> "Un po' di ripasso?" to "Some cards are ready. A few minutes is plenty."
    }
}
