package com.gleaped.italianlearning.domain.reading

import com.gleaped.italianlearning.domain.coverage.TextCoverage
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/** One piece of news in a bulletin. */
@Serializable
data class NewsStory(val title: String, val text: String)

/** A bulletin of "Notizie in lingua facile": read out in [audio] (addresses to try in turn), and the same words as text. [day] is 2026-12-18, or blank. */
@Serializable
data class Bulletin(val id: String, val day: String, val audio: List<String>, val stories: List<NewsStory>, val heard: Boolean = false) {
    val address: String get() = News.addressOf(id)
}

/** The radio's real news, read at full speed every hour, without a text. [millis] is when it was on the air, or null. */
data class Newscast(val id: String, val audio: List<String>, val millis: Long?)

/** A headline of a newspaper. [day] is an epoch day, or null when the paper does not say. */
data class Headline(val paper: String, val title: String, val about: String, val link: String, val day: Long?)

/** A headline to tick when it was in the bulletin. */
data class NewsChoice(val title: String, val said: Boolean)

/** A newspaper's list of headlines, made for readers like this one. */
data class Paper(val name: String, val feed: String)

/**
 * "Notizie": today's news. RSI, the radio of Italian-speaking Switzerland, reads a bulletin in plain Italian from Monday to
 * Friday and puts its text beside it; the newspapers' headlines lead on to Dal mondo. Everything is fetched when the
 * learner asks for it and nothing is sent but the address. Pure Kotlin.
 */
object News {
    private const val SITE = "https://www.rsi.ch/rete-uno/programmi/informazione/notizie-in-lingua-facile/"
    const val LIST = "https://www.rsi.ch/notizielinguafacile/"
    const val SOURCE = "rsi-facile"

    /** The hourly news of the same radio. */
    const val NEWSCASTS = "https://www.rsi.ch/rete-uno/programmi/informazione/notiziario/"
    const val NEWSCAST_SOURCE = "rsi-notiziario"

    fun newscastAddress(id: String) = "${NEWSCASTS}Notiziario--$id.html"

    val PAPERS = listOf(
        Paper("ANSA", "https://www.ansa.it/sito/ansait_rss.xml"),
        Paper("Il Post", "https://www.ilpost.it/feed/"),
    )

    fun addressOf(id: String) = "${SITE}Notizie-in-lingua-facile--$id.html"

    private val BULLETIN = Regex("""Notizie-in-lingua-facile--(\d+)\.html""")

    /** The bulletins a page links to, in its order: the newest first. */
    fun bulletins(html: String): List<String> = BULLETIN.findAll(html).map { it.groupValues[1] }.distinct().toList()

    private val NEWSCAST = Regex("""/Notiziario--(\d+)\.html""")

    /** The hourly bulletins a page links to, the newest first. */
    fun newscasts(html: String): List<String> = NEWSCAST.findAll(html).map { it.groupValues[1] }.distinct().toList()

    fun newscast(id: String, html: String): Newscast {
        val time = Regex("""\b20\d\d-\d\d-\d\dT\d\d:\d\d(?::\d\d(?:\.\d+)?)?(?:Z|[+-]\d\d:\d\d)""").let { t -> PUBLISHED.find(html)?.let { t.find(it.value) } ?: t.find(html) }?.value
        return Newscast(id, sounds(id, html), time?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() })
    }

    private val PUBLISHED = Regex("""(?i)(?:published_time|datePublished).{0,60}""")

    /** Where the recording of page [id] can be had: as the page says, without what it adds, and where the others are. */
    private fun sounds(id: String, html: String): List<String> {
        val own = MP3.findAll(html).map { it.value.replace("\\/", "/").replace("&amp;", "&").replace("\\u0026", "&") }.firstOrNull { id in it }
        return listOfNotNull(own, own?.substringBefore('?'), "https://rsi-aod-il-dd.akamaized.net/ww/$id.mp3").distinct()
    }

    private val MP3 = Regex("""https:(?:\\?/){2}[^"'\s<>]+?\.mp3[^"'\s<>]*""")
    private val NAMED_DAY = Regex("""(?i)(?:published_time|datePublished)["']?\s*(?:content=|:)\s*["'](\d{4}-\d\d-\d\d)""")
    private val ANY_DAY = Regex("""\b(20\d\d-\d\d-\d\d)T\d\d:""")
    private val HEADING = Regex("(?is)<h([1-6])\\b[^>]*>(.*?)</h\\1\\s*>")
    private val BLOCK = Regex("(?i)</?(p|div|li|ul|ol|section|article|main|br|blockquote|table|tr|td|dl|dt|dd|button|a)\\b[^>]*>")
    private val HIDDEN = Regex("(?is)<!--.*?-->|<(script|style|noscript|svg|nav|footer|aside|form|template)\\b.*?</\\1\\s*>")
    private val AFTERWARDS = setOf("correlati", "ti potrebbe interessare", "ti potrebbero interessare", "scopri anche")
    private const val MARK = '\u0001'

    /** The bulletin on [html]; null when the page holds no news one could read. */
    fun bulletin(id: String, html: String): Bulletin? {
        val visible = HIDDEN.replace(html, " ").let { page -> HEADING.replace(page) { "<br>$MARK${it.groupValues[2].replace(BLOCK, " ")}<br>" } }
        val stories = ArrayList<NewsStory>()
        var title = ""
        val said = ArrayList<String>()
        fun close() {
            val text = said.joinToString("\n")
            if (title.isNotEmpty() && TextCoverage.tokens(text).size >= STORY_WORDS && stories.none { it.title == title }) stories += NewsStory(title, text)
            said.clear()
        }
        for (raw in visible.replace(BLOCK, "\u0002").split('\u0002')) {
            val line = OutsideTexts.plain(raw)
            val heading = line.startsWith(MARK)
            val words = line.trimStart(MARK).trim()
            if (words.isEmpty()) continue
            if (words.lowercase() in AFTERWARDS) break
            if (heading) {
                close()
                // The name of the programme stands over the page; what is under it are dates and buttons.
                title = words.takeIf { !it.equals("Notizie in lingua facile", ignoreCase = true) }.orEmpty()
            } else if (TextCoverage.tokens(words).size >= LINE_WORDS) {
                said += words
            }
        }
        close()
        if (stories.isEmpty()) return null
        val day = (NAMED_DAY.find(html) ?: ANY_DAY.find(html))?.groupValues?.get(1).orEmpty()
        return Bulletin(id, day, sounds(id, html), stories.take(MAX_STORIES))
    }

    /** A line of fewer words is a button or a date, and a story of fewer a caption. */
    private const val LINE_WORDS = 4
    private const val STORY_WORDS = 20
    private const val MAX_STORIES = 8

    private val ITEM = Regex("(?is)<item\\b.*?</item>")

    /** The headlines of a newspaper's feed. */
    fun headlines(paper: String, xml: String): List<Headline> = ITEM.findAll(xml).mapNotNull { m ->
        fun field(name: String): String = Regex("(?is)<$name\\b[^>]*>(.*?)</$name>").find(m.value)?.groupValues?.get(1).orEmpty()
            .trim().removePrefix("<![CDATA[").removeSuffix("]]>")
        val title = OutsideTexts.plain(field("title"))
        val link = field("link").replace("&amp;", "&").trim()
        if (title.isEmpty() || !link.startsWith("https://")) return@mapNotNull null
        // Some papers write their markup twice over.
        val about = OutsideTexts.plain(OutsideTexts.plain(field("description")))
        val day = runCatching { ZonedDateTime.parse(field("pubDate").trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDate().toEpochDay() }.getOrNull()
        Headline(paper, title, about, link, day)
    }.toList()

    /**
     * What was in the bulletin, among headlines of [others] that were not. A headline about the same matter would be no fair
     * trap, so it stays out. Empty when there is nothing to mix in.
     */
    fun choices(bulletin: Bulletin, others: List<Bulletin>, random: Random = Random.Default): List<NewsChoice> {
        val said = bulletin.stories.take(SAID)
        val here = bulletin.stories.flatMap { telling(it.title + " " + it.text) }.toSet()
        val traps = others.filter { it.id != bulletin.id }.flatMap { it.stories }.map { it.title }.distinct()
            .filter { t -> telling(t).let { it.isNotEmpty() && it.none { w -> w in here } } }.shuffled(random).take(TRAPS)
        if (traps.isEmpty()) return emptyList()
        return (said.map { NewsChoice(it.title, true) } + traps.map { NewsChoice(it, false) }).shuffled(random)
    }

    private const val SAID = 4
    private const val TRAPS = 3

    /** The words a headline is recognised by: the long ones, without their endings. */
    private fun telling(text: String): Set<String> =
        TextCoverage.tokens(text).filter { it.length >= 6 }.map { it.take(6) }.toSet()

    /** Those of a fetch and those kept, the newest first. */
    fun merged(new: List<Bulletin>, kept: List<Bulletin>): List<Bulletin> =
        (new + kept).distinctBy { it.id }.sortedByDescending { it.day }.take(KEPT)

    private const val KEPT = 12

    fun day(bulletin: Bulletin): LocalDate? = runCatching { LocalDate.parse(bulletin.day) }.getOrNull()

    private val json = Json { ignoreUnknownKeys = true }
    private val list = ListSerializer(Bulletin.serializer())

    fun serialize(all: List<Bulletin>): String = json.encodeToString(list, all)

    fun parse(stored: String?): List<Bulletin> =
        if (stored.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(list, stored) }.getOrDefault(emptyList())
}
