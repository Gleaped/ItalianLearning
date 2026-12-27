package com.gleaped.italianlearning.domain.reading

import com.gleaped.italianlearning.domain.coverage.KnownWords
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.dictionary.WordNormalizer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** An Italian text the learner brought from somewhere else. [page] is the next one to read; at [pages] it is finished. */
@Serializable
data class OutsideText(
    val id: String,
    val title: String,
    val text: String,
    val source: String = "",
    val savedAtMillis: Long,
    val page: Int = 0,
)

/** What another app handed over: words to read, or the address of a page that holds them. */
data class SharedText(val title: String, val text: String, val address: String?)

/**
 * "Dal mondo": articles, messages, lyrics, subtitles. Tidies what comes in, cuts it into pages one can finish on a
 * bus, and finds the words worth knowing before reading. Pure Kotlin.
 */
object OutsideTexts {
    const val PAGE_WORDS = 220

    /** Longer than any article; the rest of a whole book is left out. */
    const val MAX_CHARS = 60_000

    private val ADDRESS = Regex("https?://\\S+")
    private val TAG = Regex("<[^>]{0,300}>")
    private val TIMING = Regex("^(\\d{1,2}:)?\\d{1,2}:\\d{2}[.,]\\d{2,3}\\s*-->.*")
    private val LONE_NUMBER = Regex("^\\d{1,5}$")

    /** Reads what was shared: a browser sends a bare address, or a quotation with the address after it. */
    fun shared(text: String, subject: String?): SharedText {
        val address = ADDRESS.find(text)?.value?.trimEnd('.', ',', ')', '"', '»')
        val rest = clean(text.replace(ADDRESS, " "))
        val title = subject.orEmpty().trim()
        // A few words beside an address are the name of the page, not something to read.
        return if (address != null && TextCoverage.tokens(rest).size < MIN_WORDS) {
            SharedText(title.ifBlank { rest.lineSequence().first() }, "", address)
        } else {
            SharedText(title, rest, address)
        }
    }

    const val MIN_WORDS = 12

    /** [raw] as paragraphs with one empty line between them, without the timings of subtitles. */
    fun clean(raw: String): String {
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').replace('\u00a0', ' ').replace("\u00ad", "").replace("\ufeff", "").lines().map { it.trim() }
        val subtitles = lines.any(TIMING::matches)
        val text = if (subtitles) dialogue(lines) else paragraphs(lines)
        return text.replace(Regex("[ \\t]+"), " ").trim().take(MAX_CHARS)
    }

    /** The lines of a subtitle file. What one person says over several pictures becomes one line again. */
    private fun dialogue(lines: List<String>): String {
        val said = ArrayList<String>()
        for ((i, line) in lines.withIndex()) {
            if (line.isEmpty() || TIMING.matches(line) || line.startsWith("WEBVTT") || line.startsWith("NOTE")) continue
            if (LONE_NUMBER.matches(line) && lines.getOrNull(i + 1)?.let(TIMING::matches) == true) continue
            val words = line.replace(TAG, "").replace(Regex("\\{[^}]*\\}"), "").trim()
            if (words.isEmpty()) continue
            val last = said.lastOrNull()
            if (last != null && last.last() !in ".?!…»\"" && (words.first().isLowerCase() || last.endsWith(','))) said[said.lastIndex] = "$last $words" else said += words
        }
        return said.joinToString("\n")
    }

    /** Lines broken by the width of an e-mail or a PDF are put together again; a line that ends a sentence, and short lines (lyrics, lists), stay. */
    private fun paragraphs(lines: List<String>): String {
        val out = StringBuilder()
        var last = ""
        for (line in lines) {
            when {
                line.isEmpty() -> if (out.isNotEmpty() && !out.endsWith("\n\n")) out.append(if (out.endsWith("\n")) "\n" else "\n\n")
                out.isEmpty() || out.endsWith("\n") -> out.append(line)
                last.length >= WRAPPED && last.last() !in ".?!…:" && line.first().isLowerCase() -> out.append(' ').append(line)
                else -> out.append('\n').append(line)
            }
            last = line
        }
        return out.toString()
    }

    private const val WRAPPED = 45

    /** The title and the text of a web page: its paragraphs, without menus, captions and small print. Null when it has none. */
    fun fromPage(html: String): SharedText? {
        val body = html.replace(Regex("(?is)<!--.*?-->"), " ")
            .replace(Regex("(?is)<(script|style|noscript|svg|nav|footer|aside|form|figure|header|template)\\b.*?</\\1\\s*>"), " ")
        val title = (Regex("(?is)<h1\\b[^>]*>(.*?)</h1>").find(html) ?: Regex("(?is)<title\\b[^>]*>(.*?)</title>").find(html))?.groupValues?.get(1)?.let(::plain).orEmpty()
        val article = Regex("(?is)<article\\b.*?</article>").findAll(body).map { it.value }.maxByOrNull { it.length }
        fun read(part: String): List<String> =
            Regex("(?is)<(p|h2|h3|blockquote)\\b[^>]*>(.*?)</\\1\\s*>").findAll(part)
                .map { m -> m.groupValues[1].lowercase() to plain(m.groupValues[2]) }
                .filter { (tag, t) -> if (tag == "p" || tag == "blockquote") TextCoverage.tokens(t).size >= 6 else t.length in 3..120 }
                .toList().dropLastWhile { it.first.startsWith("h") }.map { it.second }.distinct()
        val inside = article?.let(::read).orEmpty()
        val all = if (inside.sumOf { it.length } >= 250) inside else read(body)
        if (all.sumOf { TextCoverage.tokens(it).size } < MIN_WORDS * 3) return null
        return SharedText(title, all.joinToString("\n\n").take(MAX_CHARS), null)
    }

    private val ENTITY = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")
    private val NAMED = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "agrave" to "à", "egrave" to "è", "eacute" to "é",
        "igrave" to "ì", "ograve" to "ò", "ugrave" to "ù", "Agrave" to "À", "Egrave" to "È", "Eacute" to "É", "Igrave" to "Ì", "Ograve" to "Ò", "Ugrave" to "Ù",
        "laquo" to "«", "raquo" to "»", "ldquo" to "“", "rdquo" to "”", "lsquo" to "‘", "rsquo" to "’", "ndash" to "–", "mdash" to "—", "hellip" to "…", "euro" to "€",
        "deg" to "°", "middot" to "·", "bull" to "•", "shy" to "",
    )

    internal fun plain(html: String): String {
        val text = html.replace(Regex("(?i)<br\\s*/?>"), " ").replace(TAG, "")
        return ENTITY.replace(text) { m ->
            val name = m.groupValues[1]
            val code = when {
                name.startsWith("#x") || name.startsWith("#X") -> name.drop(2).toIntOrNull(16)
                name.startsWith("#") -> name.drop(1).toIntOrNull()
                else -> null
            }
            when {
                code != null -> if (Character.isValidCodePoint(code)) String(Character.toChars(code)) else ""
                else -> NAMED[name] ?: m.value
            }
        }.replace(Regex("\\s+"), " ").trim()
    }

    /** What to call a text nobody named: its first words. */
    fun titleOf(text: String): String {
        val first = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim()
        if (first.length <= TITLE_LENGTH) return first
        return first.take(TITLE_LENGTH).substringBeforeLast(' ').trimEnd(',', ';', ':', '.', '–', '-') + "…"
    }

    private const val TITLE_LENGTH = 60

    /** The text in pages of about [PAGE_WORDS] words, cut between paragraphs, or between sentences in a very long one. */
    fun pages(text: String): List<String> {
        val pages = ArrayList<String>()
        val page = StringBuilder()
        var words = 0
        fun turn() {
            if (page.isNotBlank()) pages += page.toString().trim()
            page.clear()
            words = 0
        }
        for (paragraph in text.split("\n")) {
            val size = TextCoverage.tokens(paragraph).size
            val parts = if (size <= PAGE_WORDS) listOf(paragraph) else ReadAlong.sentences(paragraph)
            for ((i, part) in parts.withIndex()) {
                val n = if (parts.size == 1) size else TextCoverage.tokens(part).size
                if (words > 0 && words + n > PAGE_WORDS * 5 / 4) turn()
                page.append(part).append(if (i == parts.lastIndex) "\n" else " ")
                words += n
            }
            if (words >= PAGE_WORDS) turn()
        }
        // A last page of a few lines belongs to the one before it.
        if (pages.isNotEmpty() && words < PAGE_WORDS / 4 && page.isNotBlank()) {
            pages[pages.lastIndex] = pages.last() + "\n" + page.toString().trim()
        } else {
            turn()
        }
        return pages
    }

    private val WORD = Regex("[\\p{L}\\p{Mn}]+")

    /** Words that stand with a capital inside a sentence and never without one: people, places, brands. Nobody needs to look them up. */
    fun names(text: String): Set<String> {
        val inside = HashSet<String>()
        val small = HashSet<String>()
        for (m in WORD.findAll(text)) {
            val word = WordNormalizer.normalize(m.value)
            if (word.isEmpty()) continue
            if (m.value[0].isLowerCase()) {
                small += word
                continue
            }
            val before = text.substring(0, m.range.first).trimEnd(' ', '«', '“', '"', '(', '\'', '’')
            if (before.isNotEmpty() && before.last() !in ".?!…:\n-–—") inside += word
        }
        return inside - small
    }

    /** What the learner knows, for reading [text]: its names count as known. */
    fun knownIn(text: String, known: KnownWords): KnownWords = known.copy(forms = known.forms + names(text))

    /** The [count] new words that open up most of [text]: first those it uses again and again, then the commonest in Italian. */
    fun worthKnowing(text: String, known: KnownWords, count: Int = 8): List<String> {
        val spelled = HashMap<String, String>()
        val times = HashMap<String, Int>()
        val mine = knownIn(text, known)
        for (m in WORD.findAll(text)) {
            val word = WordNormalizer.normalize(m.value)
            if (word.length < 3 || mine.knows(word)) continue
            spelled.getOrPut(word) { m.value.lowercase() }
            times[word] = (times[word] ?: 0) + 1
        }
        // A word the dictionary does not have cannot be explained.
        return times.keys.filter { it in known.ranks }
            .sortedWith(compareByDescending<String> { minOf(times.getValue(it), 3) }.thenBy { known.ranks.getValue(it) })
            .take(count).map { spelled.getValue(it) }
    }

    /** The sentence of [text] where [word] first stands. */
    fun sentenceWith(word: String, text: String): String? =
        text.split('\n').flatMap(ReadAlong::sentences).firstOrNull { s -> WORD.findAll(s).any { it.value.equals(word, ignoreCase = true) } }

    private val json = Json { ignoreUnknownKeys = true }
    private val list = ListSerializer(OutsideText.serializer())

    fun serialize(texts: List<OutsideText>): String = json.encodeToString(list, texts)

    fun parse(stored: String?): List<OutsideText> =
        if (stored.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(list, stored) }.getOrDefault(emptyList())
}
