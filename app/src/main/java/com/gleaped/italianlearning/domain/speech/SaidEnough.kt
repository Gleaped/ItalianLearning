package com.gleaped.italianlearning.domain.speech

/**
 * The right words are not yet an answer: "Se avessi tempo, andrei" uses every keyword of a question that asks for
 * three things. This compares lengths and says how to go on. It never changes the mark. Pure Kotlin.
 */
object SaidEnough {
    /** Models shorter than this ask for a sentence, not for a little speech. */
    private const val LONG_MODEL = 14

    /** What to add to [said], or null when it is long enough beside the [model] answer. */
    fun nudge(said: String, model: String): String? {
        val mine = words(said)
        val theirs = words(model)
        if (mine == 0 || theirs < LONG_MODEL || mine * 2 >= theirs) return null
        val how = if (REASONS.none { it in said.lowercase() }) "Add a reason: “perché…”" else "Add an example: “per esempio…”"
        return "You said $mine words, the model answer has $theirs. $how"
    }

    private fun words(text: String): Int = text.split(Regex("[^\\p{L}\\p{N}'’]+")).count { it.isNotBlank() }

    private val REASONS = listOf("perché", "perche", "siccome", "visto che", "dato che")
}
