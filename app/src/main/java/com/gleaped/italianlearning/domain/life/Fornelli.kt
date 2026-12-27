package com.gleaped.italianlearning.domain.life

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One thing to do at the stove; [timer] is how many minutes it takes on its own. */
@Serializable
data class CookingStep(val it: String, val en: String, val timer: Int? = null)

@Serializable
data class Recipe(
    val id: String,
    val title: String,
    val english: String,
    val level: String,
    val minutes: Int,
    val people: Int,
    val cook: String,
    val voice: String,
    val hello: LifeLine,
    val shopping: List<LifeLine>,
    val steps: List<CookingStep>,
    /** What the cook says when it is ready. */
    val table: LifeLine,
    /** How somebody might tell the others what they cooked. */
    val tell: LifeLine,
) {
    val man: Boolean get() = voice == "man"
}

@Serializable
data class CookBook(val recipes: List<Recipe>)

/**
 * "Ai fornelli": a real dish cooked from Italian instructions, said by a cook one at a time. Whether the Italian was
 * understood shows in the pan, not in a mark. Pure Kotlin.
 */
object Fornelli {
    private val json = Json { ignoreUnknownKeys = true }

    /** Said by the cook when the time of a step is over. */
    const val TIME_IS_UP = "Ecco, il tempo è passato. Dai un'occhiata!"

    fun parse(text: String): CookBook = json.decodeFromString(CookBook.serializer(), text)

    /** The dishes nearest to the learner's level first ([distance] as in StartLevel.distance). */
    fun ordered(book: CookBook, distance: (String) -> Int): List<Recipe> = book.recipes.sortedBy { distance(it.level) }

    /** What is left of a step's time, as a clock shows it: "7:05". */
    fun clock(leftMs: Long): String {
        val seconds = ((leftMs.coerceAtLeast(0) + 999) / 1000).toInt()
        return "%d:%02d".format(java.util.Locale.ROOT, seconds / 60, seconds % 60)
    }
}
