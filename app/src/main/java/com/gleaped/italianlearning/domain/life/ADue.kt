package com.gleaped.italianlearning.domain.life

import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** One card: a question, a word to explain ([never] may not be said) or something to tell. */
@Serializable
data class DuoCard(val level: String, val text: String, val never: List<String> = emptyList())

@Serializable
data class DuoGame(
    val id: String,
    val title: String,
    val english: String,
    val rules: String,
    /** Only the one whose turn it is may see the card. */
    val hidden: Boolean = false,
    val cards: List<DuoCard>,
)

/** [guest]: what the Italian beside the learner reads first. */
@Serializable
data class DuoBook(val guest: String, val games: List<DuoGame>)

/**
 * "A due": games for the learner and somebody who speaks Italian, with one phone between them. An hour
 * with a person does what no app can, and most hours are lost to not knowing what to talk about. Pure Kotlin.
 */
object ADue {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): DuoBook = json.decodeFromString(DuoBook.serializer(), text)

    /** The cards of [game] for a learner at [level], shuffled: their own level first, then the easier ones, nearest first, then the harder ones. */
    fun deal(game: DuoGame, level: String, random: Random): List<DuoCard> =
        game.cards.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }
}
