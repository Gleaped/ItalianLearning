package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.reference.ChartTable
import com.gleaped.italianlearning.domain.dictionary.FormFinder
import com.gleaped.italianlearning.domain.dictionary.FormsParser
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.practice.VerbDrill
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormFinderTest {
    private fun table(title: String, vararg rows: Pair<String, String>) =
        ChartTable(title = title, columns = listOf("", ""), rows = rows.map { listOf(it.first, it.second) })

    private val andare = FormsParser.group(
        "verb",
        listOf(
            table("Indicativo presente", "io" to "vado", "tu" to "vai", "lui/lei" to "va"),
            table("Indicativo passato remoto", "io" to "andai", "lui/lei" to "andò"),
            table("Indicativo passato prossimo", "io" to "sono andato/a", "noi" to "siamo andati/e"),
            table("Congiuntivo presente", "io" to "vada", "lui/lei" to "vada"),
            table("Imperativo", "tu" to "va' / vai", "Lei" to "vada"),
            table("Participio", "passato" to "andato, andata, andati, andate"),
        ),
    )

    private fun titles(form: String) = FormFinder.tables(andare, form, verb = true).map { key ->
        val (g, t) = key.split("/").map(String::toInt)
        andare[g].tables[t].title
    }

    @Test
    fun aFormIsFoundInEveryTableThatHasIt() {
        assertEquals(listOf("Indicativo passato remoto"), titles("Andò"))
        assertEquals(listOf("Congiuntivo presente", "Imperativo"), titles("vada"))
        assertEquals(listOf("Indicativo presente", "Imperativo"), titles("vai"))
        assertEquals(listOf("Participio"), titles("andata"))
        assertEquals(listOf("Indicativo passato prossimo"), titles("sono andata"))
        assertEquals(emptyList<String>(), titles("ando"))
    }

    @Test
    fun aNounIsFoundPastItsArticle() {
        assertTrue(FormFinder.holds("i libri", "libri", verb = false))
        assertTrue(FormFinder.holds("l'amica", "amica", verb = false))
        assertFalse(FormFinder.holds("i libri", "libro", verb = false))
    }

    @Test
    fun aSlipBelongsToTheVerbWhoseFormWasNeeded() {
        assertTrue(FormFinder.isFormOf(andare, "vada"))
        assertFalse(FormFinder.isFormOf(andare, "venga"))
        assertFalse(FormFinder.isFormOf(andare, ""))
    }

    @Test
    fun aRoundOnOneVerbSpreadsOverItsTensesWithoutRepeats() {
        val persons = listOf("io", "tu", "lui/lei", "noi", "voi", "loro")
        val tables = listOf("Indicativo presente", "Indicativo imperfetto", "Congiuntivo presente").joinToString(",") { t ->
            """{"title":"$t","columns":["",""],"rows":[${persons.joinToString(",") { p -> """["$p","$t $p"]""" }}]}"""
        }
        val verb = LemmaRow(1, "andare", "verb", null, "go", null, null, null, 10, null, """{"tables":[$tables]}""")
        val all = listOf("Indicativo presente", "Indicativo imperfetto", "Congiuntivo presente")
        val round = VerbDrill.roundOn(verb, all, random = Random(3))
        assertEquals(VerbDrill.ROUND_SIZE, round.size)
        assertEquals(round.size, round.distinct().size)
        assertEquals(setOf(3, 4), round.groupBy { it.tense }.values.map { it.size }.toSet())
    }
}
