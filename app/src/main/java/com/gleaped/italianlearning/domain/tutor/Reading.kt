package com.gleaped.italianlearning.domain.tutor

import com.gleaped.italianlearning.domain.dictionary.FormMatch
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.dictionary.WordNormalizer

/** One thing a verb form can be: "congiuntivo presente, io/tu/lui/lei". */
data class VerbForm(
    /** "indicativo", "congiuntivo", "condizionale", "imperativo", "infinito", "gerundio", "participio". */
    val mood: String,
    /** "presente", "imperfetto"…; empty for moods without one. */
    val tense: String = "",
    val persons: Set<String> = emptySet(),
    /** Participles only. */
    val agreement: Agreement? = null,
    /** Pronouns written onto the end ("dammi", "alzarmi"). */
    val attached: String? = null,
) {
    /** "congiuntivo imperfetto", "infinito", "participio passato". */
    val name: String get() = if (tense.isEmpty()) mood else "$mood $tense"
    val finite: Boolean get() = mood in FINITE

    companion object {
        val FINITE = setOf("indicativo", "congiuntivo", "condizionale", "imperativo")
    }
}

/** Gender and number; null where a form does not say. */
data class Agreement(val feminine: Boolean?, val plural: Boolean?) {
    val english: String
        get() = listOfNotNull(feminine?.let { if (it) "feminine" else "masculine" }, plural?.let { if (it) "plural" else "singular" }).joinToString(" ")

    fun fits(other: Agreement): Boolean =
        (feminine == null || other.feminine == null || feminine == other.feminine) &&
            (plural == null || other.plural == null || plural == other.plural)
}

/** One dictionary entry a written word belongs to, and what the word is there. Pure Kotlin. */
class Reading(val lemma: LemmaRow, tags: List<String>) {
    val isVerb: Boolean get() = lemma.pos == "verb"
    val isNoun: Boolean get() = lemma.pos == "noun"
    val isAdjective: Boolean get() = lemma.pos == "adj"

    val verbForms: List<VerbForm> = if (isVerb) tags.flatMap(::parseVerb) else emptyList()

    /** What a noun or adjective agrees as; several when the form is ambiguous ("felice", "città"). */
    val agreements: List<Agreement> = when (lemma.pos) {
        "noun", "adj", "det", "pron" -> tags.flatMap { parseAgreement(it) }.distinct()
        else -> emptyList()
    }

    /** True for a verb whose compound tenses take essere, false for avere, null when unknown or both. */
    val takesEssere: Boolean?
        get() = when (AUX.find(lemma.notes.orEmpty())?.groupValues?.get(1)?.trim()) {
            "essere" -> true
            "avere" -> false
            else -> null
        }

    private fun parseAgreement(tag: String): List<Agreement> {
        val gender = when (lemma.gender) {
            "m" -> false
            "f" -> true
            else -> null
        }
        return tag.split(',', ';').map { it.trim() }.filter { "singolare" in it || "plurale" in it || it == "invariabile" }.map { part ->
            val feminine = when {
                "femminile" in part -> true
                "maschile" in part -> false
                else -> gender
            }
            Agreement(feminine, if ("plurale" in part) true else if ("singolare" in part) false else null)
        }
    }

    companion object {
        private val AUX = Regex("aux: ([^;]+)")

        /** The entries [word] (accents as written) belongs to, commonest first. */
        fun of(word: String, rows: List<Pair<FormMatch, LemmaRow>>): List<Reading> {
            val typed = WordNormalizer.lowerKeepAccents(word).replace('’', '\'')
            return rows
                .filter { (form, _) -> WordNormalizer.lowerKeepAccents(form.form).replace('’', '\'').trimEnd('\'') == typed.trimEnd('\'') }
                .groupBy { it.second.id }
                .map { (_, list) -> Reading(list.first().second, list.map { it.first.tags }) }
        }

        private fun parseVerb(tag: String): List<VerbForm> = tag.split(';').mapNotNull { raw ->
            val part = raw.trim()
            val attached = part.substringAfter(" + ", "").trim().ifEmpty { null }
            // "infinito + mi": the pronoun is told apart elsewhere.
            val head = part.substringBefore(',').substringBefore('+').trim()
            val words = head.split(' ').filter { it.isNotEmpty() }
            val mood = words.firstOrNull() ?: return@mapNotNull null
            when (mood) {
                "indicativo", "congiuntivo", "condizionale" -> VerbForm(mood, words.drop(1).joinToString(" "), persons(part.substringAfter(',', "")))
                "imperativo" -> VerbForm(mood, "", persons(part.substringAfter(',', "").ifBlank { words.drop(1).joinToString(" ") }), attached = attached)
                "infinito", "gerundio" -> VerbForm(mood, attached = attached)
                "participio" -> {
                    if ("passato" !in head) return@mapNotNull null
                    val which = part.substringAfter(',', "")
                    val agreement = if ("." in which) Agreement(feminine = "f." in which, plural = "pl." in which) else null
                    VerbForm(mood, "passato", agreement = agreement)
                }
                else -> null
            }
        }

        /** "io/tu/lui/lei" names io, tu and lui/lei. */
        private fun persons(text: String): Set<String> =
            text.replace("lui/lei", "lui").split('/', ' ').map { it.trim() }.filter { it.isNotEmpty() }
                .map { if (it == "lui" || it == "lei") "lui/lei" else it }.toSet()
    }
}
