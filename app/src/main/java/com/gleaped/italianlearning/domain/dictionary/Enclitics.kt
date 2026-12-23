package com.gleaped.italianlearning.domain.dictionary

/**
 * Pronouns written onto the end of a verb: "trasferirmi", "vederla", "dirglielo", "mescolateli".
 * The dictionary lists these for the commonest verbs only, so for the rest the verb is found by
 * taking the pronouns off. Pure Kotlin.
 */
object Enclitics {
    private val PRONOUNS = listOf(
        "glielo", "gliela", "glieli", "gliele", "gliene", "melo", "mela", "meli", "mele", "mene", "telo", "tela", "teli", "tele", "tene", "celo", "cela", "celi", "cele", "cene",
        "velo", "vela", "veli", "vele", "vene", "selo", "sela", "seli", "sele", "sene",
        "gli", "mi", "ti", "ci", "vi", "si", "lo", "la", "li", "le", "ne",
    )

    /** What a word may be without its pronouns ("vederla": "vedere"), with the pronouns; the word itself is not included. */
    fun bases(word: String): List<Pair<String, String>> {
        val w = word.lowercase()
        return PRONOUNS.filter { w.endsWith(it) && w.length >= it.length + 3 }.flatMap { pronoun ->
            val stem = w.removeSuffix(pronoun)
            when {
                // "condurla" is condurre, "trasferirsi" trasferire, "accorgerci" accorgersi.
                stem.endsWith("r") -> listOf(stem + "e", stem + "re", stem + "si")
                stem.endsWith("ndo") -> listOf(stem)
                stem.endsWith("te") || stem.length >= 4 && (stem.endsWith("a") || stem.endsWith("i")) -> listOf(stem)
                else -> emptyList()
            }.map { it to pronoun }
        }
    }

    /** The tag of a verb form that can carry pronouns: infinito, gerundio, and tu or voi (or noi) of the imperativo. */
    fun canCarry(tags: String): Boolean = "infinito" in tags || "gerundio" in tags || "imperativo" in tags
}
