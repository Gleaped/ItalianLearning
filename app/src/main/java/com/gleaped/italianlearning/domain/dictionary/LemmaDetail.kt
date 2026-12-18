package com.gleaped.italianlearning.domain.dictionary

import com.gleaped.italianlearning.content.ContentParser
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** One English sense from the full Wiktionary entry, with its usage labels and short examples. */
data class Sense(
    val pos: String?,
    val gloss: String,
    val labels: List<String>,
    val examples: List<Example>,
)

/** An Italian sentence and, when there is one, its English translation. */
data class Example(val italian: String, val english: String?)

/**
 * The `lemma_detail` row behind a full dictionary entry (dictionary version 3): pronunciation,
 * usage labels, every sense, synonyms, antonyms, etymology and example sentences.
 */
data class LemmaDetail(
    val ipa: String?,
    /** Register labels that every sense carries ("literary", "regional"); empty for ordinary words. */
    val labels: List<String>,
    val senses: List<Sense>,
    val synonyms: List<String>,
    val antonyms: List<String>,
    val etymology: String?,
    val examples: List<Example>,
) {
    val isEmpty: Boolean
        get() = ipa == null && labels.isEmpty() && senses.isEmpty() && synonyms.isEmpty() &&
            antonyms.isEmpty() && etymology == null && examples.isEmpty()
}

@Serializable
private data class SenseDto(
    @SerialName("p") val pos: String? = null,
    @SerialName("g") val gloss: String = "",
    @SerialName("l") val labels: List<String> = emptyList(),
    @SerialName("ex") val examples: List<List<String>> = emptyList(),
)

/** Parses the text columns of `lemma_detail`. Broken values yield empty parts rather than errors. */
object DetailParser {

    fun parse(
        ipa: String?,
        labels: String?,
        sensesJson: String?,
        synonyms: String?,
        antonyms: String?,
        etymology: String?,
        examplesJson: String?,
    ): LemmaDetail = LemmaDetail(
        ipa = ipa?.trim()?.takeIf { it.isNotEmpty() },
        labels = labels.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() },
        senses = senses(sensesJson),
        synonyms = words(synonyms),
        antonyms = words(antonyms),
        etymology = etymology?.trim()?.takeIf { it.isNotEmpty() },
        examples = examples(examplesJson),
    )

    fun words(raw: String?): List<String> =
        raw.orEmpty().split('|').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun senses(json: String?): List<Sense> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            ContentParser.json.decodeFromString(ListSerializer(SenseDto.serializer()), json)
                .filter { it.gloss.isNotBlank() }
                .map { d -> Sense(d.pos, d.gloss.trim(), d.labels, d.examples.mapNotNull(::example)) }
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    fun examples(json: String?): List<Example> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            ContentParser.json.decodeFromString(
                ListSerializer(ListSerializer(String.serializer())),
                json,
            ).mapNotNull(::example)
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun example(pair: List<String>): Example? {
        val it = pair.firstOrNull()?.trim().orEmpty()
        if (it.isEmpty()) return null
        return Example(it, pair.getOrNull(1)?.trim()?.takeIf { s -> s.isNotEmpty() })
    }

    /** "(n.)", "(adj.)"… for a sense whose part of speech differs from the headword's. */
    fun posTag(sensePos: String?, lemmaPos: String): String? {
        if (sensePos == null || sensePos == lemmaPos) return null
        return LemmaRow.POS_LABELS[sensePos] ?: sensePos
    }
}
