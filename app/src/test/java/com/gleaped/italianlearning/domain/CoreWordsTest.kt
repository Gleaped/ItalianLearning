package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.srs.CoreDeck
import com.gleaped.italianlearning.domain.srs.CoreWord
import com.gleaped.italianlearning.domain.srs.CoreWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoreWordsTest {
    private val words = CoreWords.parse(File("src/main/assets/practice/core_words.json").readText())

    private fun row(lemma: String, pos: String, gloss: String, rank: Int, gender: String? = null, example: String? = null) =
        LemmaRow(rank.toLong(), lemma, pos, gender, gloss, null, example, null, rank, null, "{}", core = words.find(lemma, pos))

    @Test
    fun aCardShowsTheHandWrittenMeaningAndSentence() {
        val vita = row("vita", "noun", "(anatomy) waist ; life", 91, "mf", "Un esempio qualunque.")
        assertEquals("vita (f.)", CoreDeck.front(vita))
        assertEquals("life; waist", CoreDeck.back(vita))
        assertEquals("La vita in campagna è tranquilla.", CoreDeck.example(vita))
        assertEquals("life; waist", vita.firstGloss)
    }

    @Test
    fun aRareWordKeepsWhatTheDictionarySays() {
        val rare = row("diegetico", "adj", "(narratology) diegetic", 9000, example = "Un suono diegetico.")
        assertNull(rare.core)
        assertEquals("diegetic", CoreDeck.back(rare))
        assertEquals("Un suono diegetico.", CoreDeck.example(rare))
        assertTrue(CoreDeck.usable(rare, emptySet(), completeTo = CoreWords.COMPLETE_TO_RANK))
    }

    @Test
    fun aCommonWordWithoutAnEntryIsNotOffered() {
        val slip = row("parolainventata", "noun", "something", 500, "f")
        assertFalse(CoreDeck.usable(slip, emptySet(), completeTo = CoreWords.COMPLETE_TO_RANK))
        assertTrue(CoreDeck.usable(slip, emptySet()))
    }

    @Test
    fun aCoarseWordStaysInTheDictionaryAndOffTheCards() {
        assertFalse(CoreDeck.usable(row("puttanata", "noun", "(vulgar) bullshit", 12100, "f"), emptySet()))
        assertFalse(CoreDeck.usable(row("orgasmo", "noun", "orgasm", 7146, "m"), emptySet()))
        assertTrue(CoreDeck.usable(row("vendemmia", "noun", "grape harvest", 9000, "f"), emptySet()))
    }

    @Test
    fun aWordTaughtUnderItsCardFormIsNotOfferedAgain() {
        val row = LemmaRow(
            1, "lamentare", "verb", null, "to lament", null, null, null, 2000, null, "{}",
            core = CoreWord("lamentare", "verb", "to complain", "Si lamenta sempre.", front = "lamentarsi"),
        )
        assertTrue(CoreDeck.usable(row, emptySet()))
        assertFalse(CoreDeck.usable(row, setOf("lamentarsi")))
    }

    @Test
    fun theDictionaryLeadsWithTheMeaningOnlyWhenItIsTheSameWord() {
        assertTrue(CoreWord("vita", "noun", "life", "x", front = "vita (f.)").isHeadword)
        assertFalse(CoreWord("fine", "adj", "end", "x", front = "fine (f.)").isHeadword)
        assertFalse(CoreWord("lamentare", "verb", "to complain", "x", front = "lamentarsi").isHeadword)
    }

    @Test
    fun aCardAndItsProduceTwinLeadBackToTheEntry() {
        assertEquals(12L, CoreDeck.lemmaId("c:12"))
        assertEquals(12L, CoreDeck.lemmaId("r:c:12"))
        assertNull(CoreDeck.lemmaId("d:12"))
    }

    @Test
    fun everyWordOfferedIsHandWritten() {
        assertEquals(CoreDeck.END_RANK, CoreWords.COMPLETE_TO_RANK)
        val divano = row("divano", "noun", "(furniture) sofa, divan, settee", 3138, "m")
        assertEquals("sofa", CoreDeck.back(divano))
        assertTrue(CoreDeck.usable(divano, emptySet(), completeTo = CoreWords.COMPLETE_TO_RANK))
        assertFalse(CoreDeck.usable(row("puglia", "noun", "counter, token", 3005, "f"), emptySet(), completeTo = CoreWords.COMPLETE_TO_RANK))
    }

    @Test
    fun theListIsWhole() {
        assertTrue("${words.size} words", words.size > 5200)
    }

    @Test
    fun aWordKnownOnlyFromANameIsNotOffered() {
        assertTrue(CoreDeck.onlyAsAName("alice", "\"Di chi sono questi libri?\" \"Sono di Alice.\""))
        assertTrue(CoreDeck.onlyAsAName("corea", "Questa è la tua prima volta in Corea?"))
        assertFalse(CoreDeck.onlyAsAName("fontana", "Fontana e giardino sono chiusi."))
        assertFalse(CoreDeck.onlyAsAName("pasqua", "A Pasqua, anzi ogni pasqua, torno a casa."))
        assertFalse(CoreDeck.onlyAsAName("casa", null))
    }
}
