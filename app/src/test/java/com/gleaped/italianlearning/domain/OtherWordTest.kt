package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.srs.OtherWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtherWordTest {
    private fun entry(lemma: String, gloss: String) = LemmaRow(1, lemma, "noun", null, gloss, null, null, null, 100, null, "")

    @Test
    fun anotherWordIsToldApart() {
        assertEquals("“carta” is paper. The word here is “quaderno”.", OtherWord.note(entry("carta", "paper ; card"), "il quaderno", "notebook"))
    }

    @Test
    fun aSynonymIsNotCalledWrong() {
        assertEquals("“iniziare” can mean that too. This card is after “cominciare”.", OtherWord.note(entry("iniziare", "begin ; start"), "cominciare", "to start, to begin"))
    }

    @Test
    fun aFormOfTheRightWordAndAnEmptyEntrySayNothing() {
        assertNull(OtherWord.note(entry("svegliare", "to wake"), "svegliarsi", "to wake up"))
        assertNull(OtherWord.note(entry("boh", ""), "il quaderno", "notebook"))
    }

    @Test
    fun theWordIsFoundInTheAnswer() {
        assertEquals("carta", OtherWord.asked("La carta."))
        assertNull(OtherWord.asked(""))
    }
}
