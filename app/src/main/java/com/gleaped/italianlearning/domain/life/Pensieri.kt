package com.gleaped.italianlearning.domain.life

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** Something to think about, with a thought a beginner can form ([short]) and a fuller one. */
@Serializable
data class Thought(val ask: LifeLine, val short: LifeLine, val full: LifeLine)

@Serializable
data class ThoughtPlace(val id: String, val title: String, val english: String, val questions: List<Thought>)

@Serializable
data class ThoughtBook(val places: List<ThoughtPlace>)

/**
 * "Tra te e te": the learner thinks in Italian about what is in front of them, in the kitchen, in a queue, on a
 * train. Nobody marks it: what counts is that the Italian comes first, and that what is missing gets noticed. Pure Kotlin.
 */
object Pensieri {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): ThoughtBook = json.decodeFromString(ThoughtBook.serializer(), text)

    /** The questions of one go, a few of the place's, so that the next time in the same place there are others. */
    fun round(place: ThoughtPlace, random: Random): List<Thought> = place.questions.shuffled(random).take(ROUND)

    const val ROUND = 4
}
