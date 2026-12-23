package com.gleaped.italianlearning.domain.speech

/** Prepares text for the Italian voice. Pure Kotlin, no Android dependencies. */
object SpeakableText {

    private val BRACKETED = Regex("\\s*\\([^)]*\\)")
    private val WHITESPACE = Regex("\\s+")
    private val SPACE_BEFORE_PUNCT = Regex("\\s+([,.;:!?])")
    private val BOTH_ARTICLES = Regex("\\b([Ii]l|[Ll]o)/la\\b")
    private val OTHER_ENDING = Regex("(?<=[a-z][oi])/[ae]\\b")
    private val BECOMES = Regex("\\s+[→=]\\s+")
    private val SENTENCE_END = Regex("(?<=[.?!…])\\s+")
    private val NOT_LETTERS = Regex("[^a-zàèéìòù]+")
    private val ENGLISH = setOf(
        "the", "you", "your", "and", "say", "are", "is", "at", "with", "what", "where", "how", "one", "each", "like", "ask", "asks",
        "her", "she", "his", "someone", "see", "do", "use", "order", "answer", "time", "meet", "from", "thing", "or",
    )
    private val TURN_BREAK = Regex("(?:^|\\s+)[–—]\\s+")

    /**
     * A vocabulary card as it should be spoken: bracketed notes are for the eye only, so
     * "l'umido (m.)" is read as "l'umido" and "fare (porre) una domanda" as "fare una domanda".
     * Of two genders written together the first is said: "limpido/a" as "limpido", "il/la testimone" as "il testimone".
     * Falls back to the original text when nothing else is left.
     */
    fun forCard(text: String): String {
        val stripped = OTHER_ENDING.replace(BOTH_ARTICLES.replace(BRACKETED.replace(text, " "), "$1"), "")
        val tidy = SPACE_BEFORE_PUNCT.replace(WHITESPACE.replace(stripped, " ").trim(), "$1")
        return tidy.ifBlank { text }
    }

    /**
     * The sentence with the gap, filled: of "«Sono stanca.» → Ha detto che ___ stanca." only the second half,
     * of "La strada è ___. → participio" only the first. [filled] is [sentence] with its answer in place.
     */
    fun gapPart(sentence: String, filled: String): String {
        val at = sentence.split(BECOMES).indexOfFirst { "___" in it }
        val parts = filled.split(BECOMES)
        return if (parts.size > 1) parts.getOrNull(at) ?: filled else filled
    }

    /** What an Italian voice can read of a task: beginners get theirs in English, or a question in Italian and then what to say in English. */
    fun italianPart(task: String): String =
        task.split(SENTENCE_END).takeWhile { !isEnglish(it) }.joinToString(" ").trim()

    private fun isEnglish(sentence: String): Boolean =
        sentence.lowercase().split(NOT_LETTERS).count { it in ENGLISH } >= 2

    /**
     * The turns of a listening text in which a dash marks a change of speaker
     * ("Come va? – Bene, grazie."). A text without such dashes is one turn.
     */
    fun dialogueTurns(text: String): List<String> =
        TURN_BREAK.split(text.trim()).map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text) }
}
