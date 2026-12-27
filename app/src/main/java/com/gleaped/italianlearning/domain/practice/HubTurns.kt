package com.gleaped.italianlearning.domain.practice

/** A heading inside a door of Pratica, for a door with too many activities to read as one list. */
enum class HubGroup(val italian: String) {
    LEVEL("Al tuo livello"),
    PARTNER("Con qualcuno"),
    QUICK("Botta e risposta"),
    ABOUT_YOU("Di te"),
    PEOPLE("Gente vera"),
    OUTSIDE("Là fuori"),
    ANYTIME("Quando ti serve"),
}

/**
 * Which activity a door of Pratica offers first, and under which heading each stands. With a dozen
 * behind one door, a fixed first place would hide the other eleven, so they take turns: the one
 * opened longest ago comes first, and one never opened comes before those. Activities go by their
 * title. Pure Kotlin, no Android dependencies.
 */
object HubTurns {
    private val GROUPS = mapOf(
        HubGroup.PARTNER to listOf("Conversazione", "Quattro chiacchiere", "Fai tu le domande", "Dillo con altre parole", "Fai da interprete", "A due"),
        HubGroup.QUICK to listOf("Reagisci al volo", "La tua mossa", "A raffica"),
        HubGroup.ABOUT_YOU to listOf("Parla", "Le tue storie", "Una frase tua", "Scioltezza"),
        HubGroup.PEOPLE to listOf("Dal vivo", "A tavola", "Parole piccole", "Come dicono davvero", "Notizie", "Radiodramma", "Vocali", "Prova d'orecchio"),
        HubGroup.OUTSIDE to listOf("Dal mondo", "Che hanno detto?", "Che c'è scritto?", "Cartelli e bollette", "Italiano vero", "Ai fornelli"),
        HubGroup.ANYTIME to listOf("In cammino", "Come si dice…?", "Tra te e te"),
    ).flatMap { (group, titles) -> titles.map { it to group } }.toMap()

    /** Tools for a moment that comes by itself, and what needs somebody else or comes once a month: listed, never proposed. */
    private val NOT_PROPOSED = setOf("A due", "Prova d'orecchio")

    fun groupOf(title: String): HubGroup = GROUPS[key(title)] ?: HubGroup.LEVEL

    fun isProposed(title: String): Boolean = key(title) !in NOT_PROPOSED && groupOf(title) != HubGroup.OUTSIDE && groupOf(title) != HubGroup.ANYTIME

    /** "Leggere: Un caffè" and tomorrow's "Leggere: Il treno" are one activity. */
    fun key(title: String): String = title.substringBefore(": ")

    /** Of [titles], in the order of the list, the one whose turn it is; [opened] holds the day each was last opened. */
    fun next(titles: List<String>, opened: Map<String, Long>): String? =
        titles.filter(::isProposed).ifEmpty { titles }.minByOrNull { opened[key(it)] ?: NEVER }

    private const val NEVER = Long.MIN_VALUE
}
