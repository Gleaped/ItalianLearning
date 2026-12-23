package com.gleaped.italianlearning.domain.reminders

/** What the home-screen widget says: a headline and one line under it. Calm, never a pile of numbers. */
object WidgetText {
    /** Above this many cards the widget gives no count, as the reminders do. */
    const val QUIET_ABOVE = 20

    fun of(reviewReady: Int, practicedToday: Boolean): Pair<String, String> = when {
        practicedToday && reviewReady == 0 -> "Fatto per oggi ✓" to "Nicely done. Anything more is a bonus."
        practicedToday -> "Ben fatto, oggi hai già studiato" to "A few review cards are there if you feel like more."
        reviewReady == 0 -> "Ti va una lezione?" to "Nothing to review. A short lesson, whenever you like."
        reviewReady == 1 -> "Un po' di ripasso?" to "One card is ready, less than a minute."
        reviewReady <= QUIET_ABOVE -> "Un po' di ripasso?" to "$reviewReady cards are ready, about ${(reviewReady + 5) / 6} min."
        else -> "Un po' di ripasso?" to "Some cards are ready. A few minutes is plenty."
    }
}
