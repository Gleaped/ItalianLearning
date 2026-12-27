package com.gleaped.italianlearning.domain.life

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.practice.Dictogloss
import com.gleaped.italianlearning.domain.reading.ReadAlong
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A question everybody is asked about themselves, with points to touch on and somebody else's answer. */
@Serializable
data class StoryPrompt(
    val id: String,
    val level: String,
    val title: String,
    val question: String,
    val english: String,
    val points: List<LifeLine>,
    val example: String,
)

@Serializable
data class StoryBook(val prompts: List<StoryPrompt>)

/** One of the learner's own stories: the text, how well it is known and when to tell it again. */
@Serializable
data class MyStory(
    val id: String,
    val title: String,
    val text: String,
    /** 0 = read from the page … [Stories.OWNED] = told without any help. */
    val stage: Int = 0,
    /** The day to tell it again, as an epoch day. */
    val dueDay: Long = 0,
    val tellings: Int = 0,
)

/** How much of the text may be seen while telling it. */
enum class StoryHelp(val italian: String, val english: String) {
    TEXT("Con il testo", "Read it aloud, as if you were telling somebody"),
    WORDS("Con le parole chiave", "Tell it from a few words of each sentence"),
    THREAD("Con il filo", "Tell it from one word for each sentence"),
    NONE("Senza niente", "Tell it with nothing in front of you"),
}

/** How a telling went. */
enum class Told(val italian: String, val english: String) {
    WELL("È venuta bene", "It came by itself"),
    NEARLY("Quasi", "With some searching"),
    LOOKED("Ho dovuto guardare", "I had to look"),
}

/**
 * "Le tue storie": what people ask about a life is always the same dozen things, so the answers can be
 * ready. The learner writes one, corrects it, and tells it aloud with less and less in front of them, at
 * growing distances, until it comes without thinking. Prepared stretches like these are where a real
 * conversation gets its fluency from. Pure Kotlin.
 */
object Stories {
    /** From this stage a story counts as the learner's own. */
    const val OWNED = 5
    const val MIN_WORDS = 15

    /** Days until the next telling, by the stage just reached. */
    private val GAPS = listOf(1L, 1L, 3L, 7L, 14L, 30L, 60L)

    /** Words shown for each sentence with [StoryHelp.WORDS]. */
    private const val KEY_WORDS = 3

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): StoryBook = json.decodeFromString(StoryBook.serializer(), text)

    fun help(stage: Int): StoryHelp = when {
        stage <= 0 -> StoryHelp.TEXT
        stage == 1 -> StoryHelp.WORDS
        stage == 2 -> StoryHelp.THREAD
        else -> StoryHelp.NONE
    }

    /** The story after a telling: further on when it went well, one step back when the text was needed. */
    fun told(story: MyStory, how: Told, today: Long): MyStory {
        val stage = when (how) {
            Told.WELL -> (story.stage + 1).coerceAtMost(GAPS.lastIndex)
            Told.NEARLY -> story.stage
            Told.LOOKED -> (story.stage - 1).coerceAtLeast(0)
        }
        val gap = if (how == Told.WELL) GAPS[stage] else 1L
        return story.copy(stage = stage, dueDay = today + gap, tellings = story.tellings + 1)
    }

    /** A changed text has to be learned again, but not from nothing: it goes back to its key words at most. */
    fun edited(story: MyStory, text: String, today: Long): MyStory =
        if (text.trim() == story.text) story else story.copy(text = text.trim(), stage = minOf(story.stage, 1), dueDay = today)

    fun due(stories: List<MyStory>, today: Long): List<MyStory> = stories.filter { it.dueDay <= today }.sortedBy { it.dueDay }

    /** What is shown while telling [text]: a line for each sentence, or none. */
    fun cues(text: String, help: StoryHelp): List<String> = when (help) {
        StoryHelp.TEXT -> ReadAlong.sentences(text)
        StoryHelp.WORDS -> ReadAlong.sentences(text).map { s -> keyWords(s, KEY_WORDS).joinToString(" · ") }.filter { it.isNotEmpty() }
        StoryHelp.THREAD -> ReadAlong.sentences(text).mapNotNull { keyWords(it, 1).firstOrNull() }
        StoryHelp.NONE -> emptyList()
    }

    /** The [count] words of [sentence] that carry most, in the order they are said: names and long words first. */
    fun keyWords(sentence: String, count: Int): List<String> {
        val words = WORD.findAll(sentence).map { it.value }.toList()
        val ranked = words.withIndex()
            .filter { (_, w) -> AnswerNormalizer.tokens(w).any { it.length > 2 && it !in Dictogloss.FUNCTION_WORDS && it !in LIGHT } }
            .sortedWith(compareByDescending<IndexedValue<String>> { (i, w) -> (if (i > 0 && w.first().isUpperCase()) 20 else 0) + w.length }.thenBy { it.index })
            .distinctBy { it.value.lowercase() }
        return ranked.take(count).sortedBy { it.index }.map { it.value }.ifEmpty { words.takeLast(1) }
    }

    /** The prompts not yet answered, the learner's own level first, then easier, then harder ones. */
    fun open(book: StoryBook, stories: List<MyStory>, distance: (level: String) -> Int): List<StoryPrompt> {
        val written = stories.map { it.id }.toSet()
        return book.prompts.filter { it.id !in written }.sortedBy { distance(it.level) }
    }

    private val WORD = Regex("[\\p{L}\\d]+(?:['’]\\p{L}+)*")

    /** Common words that help nobody remember a sentence. */
    private val LIGHT = setOf(
        "sono", "era", "ero", "erano", "siamo", "ho", "hai", "abbiamo", "hanno", "aveva", "avevo", "stato", "stata", "molto", "anche", "quando",
        "perché", "come", "quello", "quella", "questo", "questa", "tutto", "tutti", "tutte", "mia", "mio", "miei", "mie", "sua", "suo", "poi", "però",
        "così", "più", "non", "cosa", "dove", "lei", "lui", "loro", "noi", "voi", "qualcosa", "qualcuno", "essere", "avere", "fatto", "detto", "sempre", "ancora",
    )
}

/** The learner's stories as kept in stories.json. Pure Kotlin. */
object StoryLog {
    @Serializable
    private data class Stored(val stories: List<MyStory> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(stories: List<MyStory>): String = json.encodeToString(Stored.serializer(), Stored(stories))

    fun decode(raw: String?): List<MyStory> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(Stored.serializer(), raw).stories }.getOrDefault(emptyList())

    /** [story] in its place, or added at the end. */
    fun put(stories: List<MyStory>, story: MyStory): List<MyStory> =
        if (stories.any { it.id == story.id }) stories.map { if (it.id == story.id) story else it } else stories + story
}
