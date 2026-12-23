package com.gleaped.italianlearning.domain.backup

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** When the app makes a safety copy of its own, and how many it keeps. Pure Kotlin. */
object Snapshots {
    const val KEEP = 6
    private const val EVERY_DAYS = 7

    /** Of the copies made just before a restore or a reset. They never push out a weekly one. */
    const val KEEP_BEFORE = 3

    /** A copy dated in the future, from a day the clock was wrong, does not count. */
    fun due(copyDays: List<Long>, today: Long): Boolean = copyDays.none { today - it in 0 until EVERY_DAYS }

    fun isWeekly(fileName: String): Boolean = dayOf(fileName) != null && !fileName.endsWith(BEFORE)

    /** The copies to delete: beyond the newest few of each kind, those from the future going first. */
    fun surplus(fileNames: List<String>, today: LocalDate): List<String> =
        fileNames.filter { dayOf(it) != null }.groupBy(::isWeekly).flatMap { (weekly, names) ->
            names.sortedWith(compareBy<String> { dayOf(it)?.isAfter(today) == true }.thenByDescending { it })
                .drop(if (weekly) KEEP else KEEP_BEFORE)
        }

    /** The day in a copy's file name ("italiano-copy-2026-12-23-173500.json"), or null for any other file. */
    fun dayOf(fileName: String): LocalDate? =
        NAME.matchEntire(fileName)?.let { runCatching { LocalDate.parse(it.groupValues[1]) }.getOrNull() }

    /** Carries the time too, so a copy made before a restore never replaces the one being restored. */
    fun fileName(now: LocalDateTime, beforeChange: Boolean = false): String =
        "italiano-copy-" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT)) + if (beforeChange) BEFORE else ".json"

    private val NAME = Regex("italiano-copy-([0-9]{4}-[0-9]{2}-[0-9]{2})-[0-9]{6}(?:-prima)?[.]json")
    private const val BEFORE = "-prima.json"
}

/** Settings as text for the backup file, each with its type so it comes back as it was. Pure Kotlin. */
object PreferenceCodec {
    fun encode(value: Any): String? = when (value) {
        is Boolean -> "b:$value"
        is Int -> "i:$value"
        is Long -> "l:$value"
        is Float -> "f:$value"
        is String -> "s:$value"
        is Set<*> -> "t:" + value.joinToString("\n")
        else -> null
    }

    fun decode(raw: String): Any? {
        val text = raw.drop(2)
        return when (raw.take(2)) {
            "b:" -> text.toBooleanStrictOrNull()
            "i:" -> text.toIntOrNull()
            "l:" -> text.toLongOrNull()
            "f:" -> text.toFloatOrNull()?.takeIf { it.isFinite() }
            "s:" -> text
            "t:" -> text.split('\n').filter { it.isNotEmpty() }.toSet()
            else -> null
        }
    }
}
