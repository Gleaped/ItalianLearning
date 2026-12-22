package com.gleaped.italianlearning.domain.dictionary

import com.gleaped.italianlearning.content.reference.ChartTable
import com.gleaped.italianlearning.domain.practice.VerbDrill

/** Finds a word met in a text among the tables of its entry ("andò" is under passato remoto). Pure Kotlin. */
object FormFinder {
    /**
     * True when [cell] is [form] or lists it: "andato, andata", "va' / vai", "il libro", and, for the
     * last word of a longer cell, only outside verbs ("andato" would otherwise light up every compound tense).
     */
    fun holds(cell: String, form: String, verb: Boolean): Boolean {
        val wanted = WordNormalizer.lowerKeepAccents(form)
        if (wanted.isEmpty()) return false
        return cell.split(" / ").flatMap { VerbDrill.accepted(it) }.map { WordNormalizer.lowerKeepAccents(it) }
            .any { it == wanted || (!verb && it.substringAfterLast(' ').substringAfterLast('\'') == wanted) }
    }

    /** Whether any cell of [table] past the row's label holds [form]. */
    fun holds(table: ChartTable, form: String, verb: Boolean): Boolean =
        table.rows.any { row -> row.drop(1).any { holds(it, form, verb) } }

    /** The tables that hold [form], keyed "group/table" as the entry screen counts them. */
    fun tables(groups: List<FormsGroup>, form: String, verb: Boolean): Set<String> =
        groups.flatMapIndexed { gi, group ->
            group.tables.mapIndexedNotNull { ti, table -> if (holds(table, form, verb)) "$gi/$ti" else null }
        }.toSet()

    /** The learner's noted slips that were about a form of this verb: what belonged there is one of its forms. */
    fun isFormOf(groups: List<FormsGroup>, expected: String): Boolean =
        expected.isNotBlank() && tables(groups, expected, verb = true).isNotEmpty()
}
