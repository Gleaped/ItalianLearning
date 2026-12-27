package com.gleaped.italianlearning.domain.practice

/**
 * Which activity a door of Pratica offers first. With a dozen behind one door, a fixed first place
 * would hide the other eleven, so they take turns: the one opened longest ago comes first, and one
 * never opened comes before those. Pure Kotlin, no Android dependencies.
 */
object HubTurns {
    /** Of [ids], in the order of the list, the one whose turn it is; [opened] holds the day each was last opened. */
    fun next(ids: List<String>, opened: Map<String, Long>): String? = ids.minByOrNull { opened[it] ?: NEVER }

    /** "Conversazione=20814;Parla=20811" as days by name; anything unreadable is left out. */
    fun parse(text: String): Map<String, Long> = text.split(';').mapNotNull { part ->
        val at = part.lastIndexOf('=')
        val day = part.substring(at + 1).toLongOrNull()
        if (at <= 0 || day == null) null else part.substring(0, at) to day
    }.toMap()

    fun write(opened: Map<String, Long>): String = opened.entries.joinToString(";") { "${it.key}=${it.value}" }

    private const val NEVER = Long.MIN_VALUE
}
