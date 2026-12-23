package com.gleaped.italianlearning.domain.profile

/** What the Italian is for, asked once and shown beside the learner's path. */
object OwnGoal {
    const val MAX_LENGTH = 60

    /** Offered answers, Italian to English. */
    val CHOICES = listOf(
        "Un viaggio" to "A trip",
        "Una persona" to "Someone",
        "Un esame" to "An exam",
        "Il piacere" to "The pleasure of it",
    )

    fun clean(text: String): String = text.replace(Regex("\\s+"), " ").trim().take(MAX_LENGTH).trim()

    /** A chosen answer and the learner's own words, either of which may be missing. */
    fun of(choice: String?, words: String): String = listOfNotNull(choice, clean(words).ifEmpty { null }).joinToString(": ").take(MAX_LENGTH)
}
