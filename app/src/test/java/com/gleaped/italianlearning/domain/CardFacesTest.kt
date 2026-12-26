package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.srs.CardFace
import com.gleaped.italianlearning.domain.srs.CardFaces
import com.gleaped.italianlearning.domain.srs.MetSentence
import com.gleaped.italianlearning.domain.srs.MetSentences
import com.gleaped.italianlearning.domain.srs.WordInSentence
import com.gleaped.italianlearning.domain.tutor.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CardFacesTest {
    private fun word(lemma: String, pos: String, rank: Int?) =
        Reading(LemmaRow(lemma.hashCode().toLong(), lemma, pos, null, "", null, null, null, rank, null, ""), listOf(""))

    private val readings: (String) -> List<Reading> = { w ->
        when (w.lowercase()) {
            "vanno" -> listOf(word("andare", "verb", 40))
            "sale" -> listOf(word("salire", "verb", 700), word("sale", "noun", 1400))
            "svegliato" -> listOf(word("svegliare", "verb", 1500))
            "casa" -> listOf(word("casa", "noun", 60), word("casare", "verb", null))
            else -> emptyList()
        }
    }

    @Test
    fun aWordIsReadThenHeardThenUsed() {
        fun faces(hear: Boolean, gap: Boolean) = (0..7).map { CardFaces.of(it, hear, gap) }
        val (r, h, g) = listOf(CardFace.READ, CardFace.HEAR, CardFace.GAP)
        assertEquals(listOf(r, r, h, g, r, h, g, r), faces(hear = true, gap = true))
        assertEquals(listOf(r, r, h, r, h, r, h, r), faces(hear = true, gap = false))
        // No sound wanted and no sentence: the plain card it always was.
        assertTrue(faces(hear = false, gap = false).all { it == r })
    }

    @Test
    fun theWordIsFoundInTheFormItHas() {
        val gap = WordInSentence.gap("I bambini vanno a scuola.", "andare", readings = readings)!!
        assertEquals("I bambini _____ a scuola.", gap.gapped)
        assertEquals("vanno", gap.answer)
        assertEquals("svegliato", WordInSentence.gap("Mi sono svegliato tardi.", "svegliarsi", readings = readings)?.answer)
        assertEquals("casa", WordInSentence.gap("Torno a casa.", "la casa (f.)", sure = true, readings = readings)?.answer)
        assertNull(WordInSentence.gap("Torno presto.", "la casa", readings = readings))
    }

    @Test
    fun aFormThatMayBeAnotherWordIsNoMeeting() {
        assertNull(WordInSentence.gap("L'ascensore sale piano.", "il sale", sure = true, readings = readings))
    }

    @Test
    fun theRightWordInTheWrongFormIsAlmost() {
        val gap = WordInSentence.gap("I bambini vanno a scuola.", "andare", readings = readings)!!
        assertEquals(Verdict.CORRECT, WordInSentence.grade("vanno", gap, "andare"))
        assertEquals(Verdict.ALMOST, WordInSentence.grade("andare", gap, "andare"))
        assertEquals(Verdict.WRONG, WordInSentence.grade("vengono", gap, "andare"))
        assertEquals(Verdict.CORRECT, WordInSentence.gradeSpoken(listOf("i bambini vanno a scuola"), gap, "andare")?.verdict)
        assertEquals(Verdict.ALMOST, WordInSentence.gradeSpoken(listOf("andare"), gap, "andare")?.verdict)
    }

    @Test
    fun theCardsOwnSentenceAndThoseMetTakeTurns() {
        val met = listOf(MetSentence("Vado a casa.", "a1-02", "Al bar", null))
        assertEquals(listOf(null, "Al bar", null), (0..2).map { MetSentences.turn("Casa mia.", met, it)?.from })
        assertEquals("Al bar", MetSentences.turn(null, met, 0)?.from)
        assertNull(MetSentences.turn(" ", emptyList(), 3))
    }

    @Test
    fun onlyWholeSentencesOfFinishedLessonsAreMet() {
        val units = File("src/main/assets/course/units").listFiles()!!.filter { it.extension == "json" }.map { ContentParser.parseUnit(it.readText()) }
        assertEquals(0, MetSentences.collect(units, emptySet()).size)
        val all = MetSentences.collect(units, units.flatMap { it.lessons }.map { it.id }.toSet())
        assertTrue(all.size > 2_000)
        val home = all.of("la casa", "", own = null) { readings(it) }
        assertEquals(MetSentences.PER_WORD, home.size)
        assertTrue(home.all { s -> "casa" in s.text.lowercase() && s.text.last() in ".!?" && '{' !in s.text })
        assertEquals("one meeting from each lesson", home.size, home.map { it.from }.toSet().size)
    }
}
