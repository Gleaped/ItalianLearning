package com.gleaped.italianlearning.domain.conversation

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Short lines any partner may say, in both voices and to anyone (no tu or Lei in them), so one set
 * serves every scene. Written in assets/partner/lines.json; tools/audio/render_pack.py records them.
 */
@Serializable
data class PartnerLines(
    /** After an answer that needs no praise: a refusal, an opinion, or something the scene does not know about. */
    val neutral: List<String> = listOf("Capisco."),
    /** After bad news. */
    val sorry: List<String> = listOf("Mi dispiace."),
    /** Asks for a little more after a very short answer. */
    val followUp: List<String> = listOf("Cioè?"),
    /** The learner asked for a moment. */
    val wait: List<String> = listOf("Certo."),
    /** The learner does not know what to say. */
    val noProblem: List<String> = listOf("Non c'è problema."),
    /** A question the scene has no answer to. */
    val dontKnow: List<String> = listOf("Questo non lo so."),
    /** The learner answered in English. */
    val inItalian: List<String> = listOf("Proviamo in italiano."),
    /** Before moving on from a question the learner could not answer. */
    val moveOn: List<String> = listOf("Va bene, andiamo avanti."),
    /** The learner asked how to say something, or what a word means; the answer is shown on the screen. */
    val howToSay: List<String> = listOf("Certo."),
    /** The learner asked "Come sta?" or "Come va?". */
    val wellThanks: List<String> = listOf("Bene, grazie!"),
) {
    val all: List<String> get() = neutral + sorry + followUp + wait + noProblem + dontKnow + inItalian + moveOn + howToSay + wellThanks

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(raw: String): PartnerLines = json.decodeFromString(serializer(), raw)
    }
}
