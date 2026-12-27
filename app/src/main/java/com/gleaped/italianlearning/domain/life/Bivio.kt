package com.gleaped.italianlearning.domain.life

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Something the reader can do, and the page it leads to. */
@Serializable
data class BivioChoice(val it: String, val to: String)

/** A page of the story: it asks for a choice, or it is an [ending] with a name of its own. */
@Serializable
data class BivioPage(val id: String, val text: String, val choices: List<BivioChoice> = emptyList(), val ending: String? = null)

@Serializable
data class BivioStory(val id: String, val title: String, val english: String, val level: String, val pages: List<BivioPage>) {
    val first: BivioPage get() = pages.first()
    val endings: List<String> get() = pages.mapNotNull { it.ending }

    fun page(id: String): BivioPage? = pages.firstOrNull { it.id == id }
}

@Serializable
data class BivioBook(val stories: List<BivioStory>)

/** How far the reader is in one story: the pages read this time, in order, and the endings found so far (page ids). */
@Serializable
data class BivioReading(val story: String, val path: List<String> = emptyList(), val found: List<String> = emptyList())

/**
 * "Al bivio": stories in which the reader decides what happens. A choice has to be understood before it can be
 * made, and the endings not seen yet are a reason to read it all again. Pure Kotlin.
 */
object Bivio {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): BivioBook = json.decodeFromString(BivioBook.serializer(), text)

    /** The page the reader is on; the first one when nothing was read, or when a new version of the app lost the page. */
    fun page(story: BivioStory, reading: BivioReading?): BivioPage = reading?.path?.lastOrNull()?.let(story::page) ?: story.first

    /** The reader goes on to page [to]; an ending is remembered for good. */
    fun turn(story: BivioStory, reading: BivioReading?, to: String): BivioReading {
        val now = reading ?: BivioReading(story.id)
        val path = now.path.ifEmpty { listOf(story.first.id) } + to
        val found = if (story.page(to)?.ending != null && to !in now.found) now.found + to else now.found
        return now.copy(path = path, found = found)
    }

    /** One page back, to choose something else. */
    fun back(reading: BivioReading): BivioReading = reading.copy(path = reading.path.dropLast(1))

    fun restart(reading: BivioReading): BivioReading = reading.copy(path = emptyList())

    @Serializable
    private data class Stored(val readings: List<BivioReading> = emptyList())

    fun encode(readings: List<BivioReading>): String = json.encodeToString(Stored.serializer(), Stored(readings))

    fun decode(raw: String?): List<BivioReading> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(Stored.serializer(), raw).readings }.getOrDefault(emptyList())
}
