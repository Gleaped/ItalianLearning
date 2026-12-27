package com.gleaped.italianlearning.domain.conversation

/** What a learner says about the talk itself, not in answer to it: "può ripetere?", "come si dice…?", "un momento". Shared by every partner. */
object Asides {
    /** Vaguer requests count only in an answer of at most so many words. */
    const val SHORT = 6

    private val HOW_TO_SAY = Regex("come\\s+si\\s+dice\\s+[\"“«]?(.+?)[\"”»]?(?:\\s+in\\s+italiano)?\\s*[?.!]*$", RegexOption.IGNORE_CASE)
    private val MEANING = Regex("((?:che\\s+)?cosa\\s+|che\\s+)?(?:significa|vuol\\s+dire|vuole\\s+dire)\\s+[\"“«]?(.+?)[\"”»]?\\s*[?.!]*$", RegexOption.IGNORE_CASE)
    private val HOW_ARE_YOU = Regex("(?<!\\p{L})come (?:stai|sta|va)(?:\\s+(?:tu|lei|oggi|signora|signore))?\\s*(?:[,?.!]|$)", RegexOption.IGNORE_CASE)
    private val REPEAT_REQUESTS = listOf(
        "può ripetere", "puoi ripetere", "ripeti", "ripeta", "ripetere", "ripetermi", "ripeterlo", "ripeterla", "più piano", "più lentamente",
    )
    internal val SHORT_REPEAT_REQUESTS = listOf("non ho capito", "lentamente", "un'altra volta", "ancora una volta", "come scusi", "come scusa")
    private val SLOWLY_PLEASE = IntentMatch.tokens(
        "piano più un po' per favore grazie scusi scusa può puoi potrebbe parlare parli parla piacere"
    ).toSet()
    val WAIT_REQUESTS = listOf(
        "un momento", "un attimo", "aspetti", "aspetta", "mi faccia pensare", "fammi pensare", "ci devo pensare", "ci penso un attimo",
    )
    val DONT_KNOW = listOf("non lo so", "non so", "non saprei", "boh", "non so cosa dire", "non so come dire", "non ne ho idea", "non mi ricordo", "non ricordo")

    /** Word for word, unlike [IntentMatch.best]: "aspetto" is not "aspetta", and says something else. */
    fun says(heard: Heard, phrases: List<String>): Boolean = phrases.any { heard.tokens.containsAll(IntentMatch.tokens(it)) }

    /**
     * Word for word too: "la connessione è molto lenta" does not ask the partner to slow down, and
     * "non ho capito il finale" is an opinion, so the vaguer requests count only when little else is said,
     * and not where they are an answer themselves ([answersHere]). "Al primo piano" is a floor.
     */
    fun asksToRepeat(heard: Heard, answersHere: Boolean = false): Boolean =
        says(heard, REPEAT_REQUESTS) || (heard.tokens.size <= SHORT && !answersHere &&
            (says(heard, SHORT_REPEAT_REQUESTS) || ("piano" in heard.tokens && heard.tokens.all { it in SLOWLY_PLEASE })))

    /** "Come si dice receipt?" and "che cosa significa scontrino?": what is asked, and the word. */
    fun askedAbout(text: String): Pair<Response.Kind, String>? {
        HOW_TO_SAY.find(text)?.let { return Response.Kind.HOW_TO_SAY to it.groupValues[1].trim() }
        MEANING.find(text)?.takeIf { it.groupValues[1].isNotEmpty() || text.trimEnd().endsWith('?') }?.let { return Response.Kind.MEANING to it.groupValues[2].trim() }
        return null
    }

    fun asksHowYouAre(heard: Heard): Boolean = HOW_ARE_YOU.containsMatchIn(heard.text)
}
