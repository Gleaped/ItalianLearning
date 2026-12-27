package com.gleaped.italianlearning.domain.life

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Something a letter asks, and the words that show it was answered ("vengo|purtroppo|no"). */
@Serializable
data class LetterAsk(val it: String, val en: String, val words: String)

/** What the writer answers to a refusal, and the words a refusal is known by. */
@Serializable
data class LetterRefusal(val words: String, val after: String)

@Serializable
data class Letter(
    val id: String,
    val level: String,
    val text: String,
    val english: String,
    val asks: List<LetterAsk>,
    /** A good answer, seen only after the learner's own. */
    val model: String,
    /** What the writer answers. */
    val after: String,
    val no: LetterRefusal? = null,
)

@Serializable
data class Correspondent(val id: String, val name: String, val who: String, val voice: String, val letters: List<Letter>) {
    val man: Boolean get() = voice == "man"
}

@Serializable
data class PostaBook(val people: List<Correspondent>) {
    fun letter(id: String): Letter? = people.firstNotNullOfOrNull { p -> p.letters.firstOrNull { it.id == id } }
    fun writer(letterId: String): Correspondent? = people.firstOrNull { p -> p.letters.any { it.id == letterId } }
}

/** A letter that has arrived, and the answer once there is one. */
@Serializable
data class Received(val id: String, val day: Long, val reply: String = "", val repliedDay: Long = 0) {
    val open: Boolean get() = reply.isBlank()
}

/**
 * "La posta": friends, a landlady and colleagues write, one message a day at most, and wait for an
 * answer. A life in a language is made of these small obligations. The people go on where they left
 * off, each a little harder than the last time. Pure Kotlin.
 */
object Posta {
    /** With this many unanswered nobody else writes: a full letterbox is a reason to stay away. */
    const val MAX_OPEN = 3
    const val MIN_WORDS = 5

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): PostaBook = json.decodeFromString(PostaBook.serializer(), text)

    /** The letter that comes in [today] for a learner at [level], or null when none is due. */
    fun arriving(book: PostaBook, received: List<Received>, level: String, today: Long): Letter? {
        if (received.count { it.open } >= MAX_OPEN || received.any { it.day >= today }) return null
        val here = received.map { it.id }.toSet()
        val at = StartLevel.LEVEL_ORDER.indexOf(level)
        // Nobody writes again before their last letter has been answered.
        val silent = received.filter { it.open }.mapNotNull { book.writer(it.id)?.id }.toSet()
        fun nextOf(p: Correspondent, levels: IntRange): Letter? =
            p.letters.firstOrNull { it.id !in here && StartLevel.LEVEL_ORDER.indexOf(it.level) in levels }
                // The order is a story: nothing earlier turns up after something later.
                ?.takeIf { l -> p.letters.drop(p.letters.indexOf(l) + 1).none { it.id in here } }
        val lastDay = received.groupBy { book.writer(it.id)?.id }.mapValues { (_, l) -> l.maxOf { it.day } }
        val people = book.people.filter { it.id !in silent }.sortedBy { lastDay[it.id] ?: Long.MIN_VALUE }
        // The learner's own level or the one before; anything easier only when that is used up.
        return people.firstNotNullOfOrNull { nextOf(it, (at - 1)..at) } ?: people.firstNotNullOfOrNull { nextOf(it, 0..at) }
    }

    /** The things [letter] asked that no word of [reply] seems to answer. A hint, never a mark: it only looks at words. */
    fun unanswered(letter: Letter, reply: String): List<LetterAsk> =
        letter.asks.filter { Grader.gradeKeywords(listOf(reply), listOf(it.words)).second.isEmpty() }

    /** What the writer answers to [reply]. */
    fun after(letter: Letter, reply: String): String =
        letter.no?.takeIf { Grader.gradeKeywords(listOf(reply), listOf(it.words)).second.isNotEmpty() }?.after ?: letter.after

    fun longEnough(reply: String): Boolean = AnswerNormalizer.wordCount(reply) >= MIN_WORDS

    fun answered(received: List<Received>, id: String, reply: String, today: Long): List<Received> =
        received.map { if (it.id == id) it.copy(reply = reply.trim(), repliedDay = today) else it }

    @Serializable
    private data class Stored(val received: List<Received> = emptyList())

    fun encode(received: List<Received>): String = json.encodeToString(Stored.serializer(), Stored(received))

    fun decode(raw: String?): List<Received> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(Stored.serializer(), raw).received }.getOrDefault(emptyList())
}
