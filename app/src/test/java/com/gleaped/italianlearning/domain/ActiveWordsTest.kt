package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.phrases.PhraseUse
import com.gleaped.italianlearning.domain.practice.DayInput
import com.gleaped.italianlearning.domain.practice.DayPlan
import com.gleaped.italianlearning.domain.practice.PlanItem
import com.gleaped.italianlearning.domain.practice.SessionLength
import com.gleaped.italianlearning.domain.tutor.Reading
import com.gleaped.italianlearning.domain.words.ActiveWords
import com.gleaped.italianlearning.domain.words.DeckWord
import com.gleaped.italianlearning.domain.words.OwnSentence
import com.gleaped.italianlearning.domain.words.WordToUse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWordsTest {
    private fun word(lemma: String, pos: String, rank: Int?) =
        Reading(LemmaRow(lemma.hashCode().toLong(), lemma, pos, null, "", null, null, null, rank, null, ""), listOf(""))

    private val readings: (String) -> List<Reading> = { w ->
        when (w.lowercase()) {
            "vado", "vanno" -> listOf(word("andare", "verb", 40))
            "a" -> listOf(word("a", "prep", 3))
            "scuola" -> listOf(word("scuola", "noun", 300))
            "marco" -> listOf(word("marco", "noun", 9000))
            "svegliato" -> listOf(word("svegliare", "verb", 1500))
            else -> emptyList()
        }
    }

    @Test
    fun wordsAreCountedByTheirDictionaryForm() {
        assertEquals(setOf("andare", "scuola"), ActiveWords.lemmas("Vado a scuola con Marco. Vanno a scuola.", readings))
    }

    private fun deck(id: String, front: String, interval: Int = 20) = DeckWord(id, "u", front, "x", null, interval, 4)

    @Test
    fun knownWordsNeverUsedComeUpAndOwnedOnesDoNot() {
        val ranks = mapOf("scuola" to 800, "svegliarsi" to 1500, "tavolo" to 900, "nuovo" to 1000, "raro" to 9000, "riposo" to 1100)
        val deck = listOf(
            deck("v:a:1", "la scuola"), deck("v:a:2", "svegliarsi"), deck("v:a:3", "il tavolo"), deck("v:a:4", "nuovo", interval = 2),
            deck("v:a:5", "raro"), deck("v:a:6", "il riposo"), deck("r:v:a:1", "la scuola"),
        )
        // "Svegliare" counts for "svegliarsi" too.
        val uses = mapOf("scuola" to PhraseUse(3, 10), "svegliare" to PhraseUse(1, 9))
        val found = ActiveWords.toUse(deck, uses, "B1", { ranks[it] }, resting = { it == "v:a:6" })
        assertEquals(listOf("svegliarsi", "il tavolo"), found.map { it.front })
    }

    @Test
    fun theCommonestWordsComeLastButTheyCome() {
        val ranks = mapOf("scegliere" to 250, "viaggio" to 900, "essere" to 5)
        val deck = listOf(deck("v:a:1", "scegliere"), deck("v:a:2", "il viaggio"), deck("v:a:3", "essere"))
        assertEquals(listOf("il viaggio", "scegliere"), ActiveWords.toUse(deck, emptyMap(), "B1", { ranks[it] }, resting = { false }).map { it.front })
    }

    @Test
    fun newWordsOfTheWeek() {
        val uses = mapOf("a" to PhraseUse(1, 100), "b" to PhraseUse(1, 93), "c" to PhraseUse(2, 100), "d" to PhraseUse(1, 97))
        assertEquals(listOf("a", "d"), ActiveWords.fresh(uses, today = 100))
        assertTrue(ActiveWords.firstsToday(uses, 100).isEmpty())
        val many = (0..ActiveWords.ENOUGH_FOR_FIRSTS).associate { "w$it" to PhraseUse(4, 90) }
        assertEquals(listOf("a"), ActiveWords.firstsToday(many + uses, 100))
    }

    @Test
    fun aSentenceMustHoldTheWordAndBeTheLearners() {
        val school = WordToUse("v:a:1", "la scuola", "school", "Vado a scuola.", 300)
        fun fit(vararg said: String) = OwnSentence.check(said.toList(), school, readings)
        assertEquals(OwnSentence.Fit.GOOD, fit("La mia scuola era grande").second)
        assertEquals("la mia scuola era grande", fit("la mia suola era grande", "la mia scuola era grande").first)
        assertEquals(OwnSentence.Fit.NO_WORD, fit("Vado al mare domani").second)
        assertEquals(OwnSentence.Fit.TOO_SHORT, fit("la scuola").second)
        assertEquals(OwnSentence.Fit.SAME, fit("vado a scuola").second)
        assertEquals(OwnSentence.Fit.NO_WORD, fit("").second)
    }

    @Test
    fun everyLevelHasWaysToBegin() {
        for (level in listOf("A1", "A2", "B1", "B2", "C1")) assertEquals(OwnSentence.SIZE, (0 until OwnSentence.SIZE).map { OwnSentence.starter(level, it) }.toSet().size)
    }

    @Test
    fun theRoundTakesItsTurnInThePlan() {
        fun turns(length: SessionLength, ready: Boolean) = (0 until 2 * DayPlan.TURNS).count { round ->
            val lesson = PlanItem("l", "Lezione", 8, unitId = "b1-01")
            val scene = PlanItem("s", "Scena", 4)
            val day = DayInput(round = round, level = "B1", reviewReady = 30, lesson = lesson, scene = scene, speakAvailable = true, wordsToUse = ready)
            DayPlan.plan(length, day).any { it.route == "own-sentence" }
        }
        // Every length of session has it: nobody has to choose the long one to start using words.
        for (length in SessionLength.entries) {
            assertTrue("$length", turns(length, ready = true) in 1..5)
            assertEquals(0, turns(length, ready = false))
        }
    }

    @Test fun wordsOutsideTheLevelFillUpARound() {
        val ranks = mapOf("comune" to 179, "solito" to 417, "giusto" to 900, "raro" to 4100, "lontano" to 7000, "ovunque" to 20)
        val deck = ranks.keys.mapIndexed { i, w -> DeckWord("v:a:$i", "a", w, "", null, 20, 4) }
        val found = ActiveWords.toUse(deck, emptyMap(), "B1", { ranks[it] }, resting = { false })
        assertEquals(listOf("giusto", "raro", "solito", "comune"), found.map { it.front })
    }
}
