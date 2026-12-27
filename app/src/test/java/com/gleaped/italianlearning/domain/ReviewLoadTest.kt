package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.srs.ReviewLoad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewLoadTest {
    @Test
    fun aShortSessionShowsOldCardsFirstAndAFewNewOnes() {
        assertEquals(40 to 10, ReviewLoad.split(due = 40, fresh = 10, limit = 0))
        assertEquals(14 to 6, ReviewLoad.split(due = 40, fresh = 10, limit = 20))
        assertEquals(5 to 10, ReviewLoad.split(due = 5, fresh = 10, limit = 20))
        assertEquals(7 to 3, ReviewLoad.split(due = 40, fresh = 10, limit = 10))
        assertEquals(20 to 0, ReviewLoad.split(due = 40, fresh = 0, limit = 20))
    }

    @Test fun smallBacklogIsShownInFull() {
        assertEquals(20, ReviewLoad.shown(20, 0))
        assertFalse(ReviewLoad.eased(20, 0))
    }

    @Test fun bigBacklogIsCapped() {
        assertEquals(ReviewLoad.DAILY_CAP, ReviewLoad.shown(300, 0))
        assertTrue(ReviewLoad.eased(300, 0))
    }

    @Test fun cardsAlreadyReviewedTodayUseUpTheAllowance() {
        assertEquals(10, ReviewLoad.shown(300, ReviewLoad.DAILY_CAP - 10))
        assertEquals(0, ReviewLoad.shown(300, ReviewLoad.DAILY_CAP))
        assertEquals(0, ReviewLoad.allowance(500))
    }

    @Test fun newCardsSlowDownWhenReviewsPileUp() {
        assertEquals(10, ReviewLoad.newAllowance(ReviewLoad.DAILY_CAP, 0, 10))
        assertEquals(5, ReviewLoad.newAllowance(ReviewLoad.DAILY_CAP + 1, 0, 10))
        assertEquals(2, ReviewLoad.newAllowance(300, 0, 10))
        assertEquals(1, ReviewLoad.newAllowance(300, 0, 1))
        assertEquals(0, ReviewLoad.newAllowance(300, 0, 0))
        // The first day back after a long break: hardly anything new while old cards wait, all of it when none do.
        assertEquals(2, ReviewLoad.newAllowance(35, 0, 10, cap = 10))
        assertEquals(10, ReviewLoad.newAllowance(8, 0, 10, cap = 10))
    }

    @Test fun reviewingDoesNotMakeNewCardsAppear() {
        assertEquals(ReviewLoad.newAllowance(60, 0, 10), ReviewLoad.newAllowance(20, 40, 10))
        assertEquals(0, ReviewLoad.newLeft(20, 40, 10, introducedToday = 6))
    }

    @Test fun coreWordsWaitFirst() {
        assertFalse(ReviewLoad.pauseCoreWords(30, 0))
        assertTrue(ReviewLoad.pauseCoreWords(25, 10))
    }

    @Test fun theFirstThreeDaysBackAreGentler() {
        val before = listOf(100L, 101L)
        assertEquals(10, ReviewLoad.cap(before, 120))
        assertEquals("still the first day after some cards", 10, ReviewLoad.cap(before + 120, 120))
        assertEquals(15, ReviewLoad.cap(before + 120, 121))
        assertEquals(20, ReviewLoad.cap(before + 120 + 121, 123))
        assertEquals(ReviewLoad.DAILY_CAP, ReviewLoad.cap(before + 120 + 121 + 123, 124))
        assertEquals("a few days off are no gap", ReviewLoad.DAILY_CAP, ReviewLoad.cap(before, 107))
        assertEquals(ReviewLoad.DAILY_CAP, ReviewLoad.cap(emptyList(), 120))
    }

    @Test fun finishingTheCapMeansNothingElseIsEased() {
        assertFalse(ReviewLoad.eased(0, ReviewLoad.DAILY_CAP))
    }

    @Test fun theWeakestWordsComeFirst() {
        val recall = mapOf("casa" to 0.9, "sedia" to 0.5, "tetto" to 0.7)
        assertEquals(listOf("sedia", "tetto"), ReviewLoad.pick(recall.keys.toList(), 2) { recall.getValue(it) })
        assertEquals("all of them keep their order", recall.keys.toList(), ReviewLoad.pick(recall.keys.toList(), 3) { recall.getValue(it) })
        assertEquals("an easy start after a break", listOf("casa", "tetto"), ReviewLoad.pick(recall.keys.toList(), 2, cap = 10) { recall.getValue(it) })
    }

    @Test fun wordsOfTheUnitStudiedNowDoNotWaitBehindOldOnes() {
        fun words(order: List<String>, recent: List<String>, count: Int) = ReviewLoad.newWords(order, recent, count, { it }) { it.startsWith("d") }
        assertEquals(listOf("n1", "n2", "o1"), words(listOf("o1", "o2", "o3"), listOf("n1", "n2", "n3"), 3))
        assertEquals("own words lead", listOf("d1", "n1", "n2", "o1"), words(listOf("d1", "o1", "o2", "o3"), listOf("n1", "n2", "n3"), 4))
        assertEquals("a unit nearly done", listOf("n1", "o1", "o2"), words(listOf("o1", "o2", "o3"), listOf("n1"), 3))
        assertEquals("only one unit in the deck", listOf("n1", "n2", "n3"), words(listOf("n1", "n2", "n3"), listOf("n1", "n2", "n3"), 3))
        assertEquals(listOf("d1", "d2"), words(listOf("d1", "d2"), listOf("n1", "n2"), 2))
        assertEquals(emptyList<String>(), words(emptyList(), emptyList(), 0))
    }
}
