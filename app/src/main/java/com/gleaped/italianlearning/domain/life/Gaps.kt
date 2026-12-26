package com.gleaped.italianlearning.domain.life

import com.gleaped.italianlearning.domain.srs.Cards
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Something the learner wanted to say and could not: in English, and in Italian once it is found. */
@Serializable
data class Gap(val id: Long, val english: String, val italian: String = "", val epochDay: Long) {
    val open: Boolean get() = italian.isBlank()
}

/**
 * "Non sapevo dirlo": what was missing in a real conversation is the next thing worth learning, and it is
 * forgotten by the evening unless it is written down. Kept in gaps.json. Pure Kotlin.
 */
object Gaps {
    const val LIMIT = 400

    @Serializable
    private data class Stored(val gaps: List<Gap> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(gaps: List<Gap>): String = json.encodeToString(Stored.serializer(), Stored(gaps))

    fun decode(raw: String?): List<Gap> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(Stored.serializer(), raw).gaps }.getOrDefault(emptyList())

    /** The newest first; the same English again takes the place of the older one and keeps its Italian. */
    fun put(gaps: List<Gap>, gap: Gap): List<Gap> {
        val clean = gap.copy(english = gap.english.trim(), italian = gap.italian.trim())
        val same = gaps.firstOrNull { it.id == clean.id || it.english.equals(clean.english, ignoreCase = true) }
        val next = if (same != null && clean.open) clean.copy(id = same.id, italian = same.italian) else clean.copy(id = same?.id ?: clean.id)
        return (listOf(next) + gaps.filter { it != same }).take(LIMIT)
    }

    /** The review card a solved gap becomes: one that asks for the Italian from the first day, because saying it is the point. */
    fun cardId(gap: Gap): String = Cards.produceId("own:${gap.id}")

    /** Source "unit" of these cards. */
    const val UNIT_ID = "~miei"
}
