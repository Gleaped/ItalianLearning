package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.conversation.Heard

/**
 * The question a good listener, or a CELI examiner, asks after an answer: for the reason, for an
 * example, for how a story ended, or for the other side. It goes by what the answer lacks, never by
 * what it got wrong. No tu or Lei in the lines, so either voice can ask anyone. Pure Kotlin.
 */
object FollowUp {
    const val REASON = "E perché?"
    const val EXAMPLE = "Mi interessa. Un esempio?"
    const val ENDING = "E com'è andata a finire?"
    const val OTHER_SIDE = "E chi la pensa diversamente, che cosa direbbe?"
    const val FEELING = "E che effetto fa?"

    /** Everything that can be asked; tools/audio/render_pack.py records these in both voices. */
    val ALL = listOf(REASON, EXAMPLE, ENDING, OTHER_SIDE, FEELING)

    private const val MIN_CONTENT = 2

    private val REASONS = setOf("perche", "siccome", "poiche", "dato", "visto", "quindi", "percio")
    private val OPINIONS = setOf("penso", "credo", "secondo", "avviso", "parere", "ritengo", "accordo")
    private val AUXILIARIES = setOf("ho", "abbiamo", "sono", "siamo", "ha", "hanno", "e", "era", "ero", "avevo")
    private val PARTICIPLE = Regex("[a-z]{2,}(ato|ata|ati|ate|uto|uta|uti|ute|ito|ita|iti|ite)")
    private val IRREGULAR = setOf("fatto", "detto", "visto", "preso", "messo", "stato", "stata", "successo", "venuto", "rimasto", "perso", "scritto", "letto")

    /** The next question after [answer], or null when there is too little of it, or it is not Italian. */
    fun after(answer: String): String? {
        val heard = Heard.of(answer)
        if (heard.contentWords < MIN_CONTENT || !heard.isItalian) return null
        val words = heard.tokens
        val hasReason = words.any { it in REASONS }
        val hasExample = words.any { it == "esempio" || it == "tipo" }
        val opinion = words.any { it in OPINIONS }
        return when {
            isStory(words) -> ENDING
            !hasReason -> REASON
            opinion && !hasExample -> EXAMPLE
            opinion -> OTHER_SIDE
            else -> FEELING
        }
    }

    /** At least two things that happened: "ho perso", "sono arrivato". */
    private fun isStory(words: List<String>): Boolean =
        words.zipWithNext().count { (a, b) -> a in AUXILIARIES && (b in IRREGULAR || PARTICIPLE.matches(b)) } >= 2
}
