package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.WalkCard
import com.gleaped.italianlearning.domain.practice.WalkRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkRoundTest {
    private fun card(id: String, due: Long, lapses: Int = 0, first: Long? = 1) =
        WalkCard(id, "it-$id", "en-$id", due, lapses, first)

    @Test
    fun everyWordThreeTimesInOrderOfPasses() {
        val seq = WalkRound.sequence(12)
        assertEquals(36, seq.size)
        (0 until 12).forEach { c ->
            assertEquals(listOf(0, 1, 2), seq.filter { it.card == c }.map { it.pass })
        }
    }

    @Test
    fun gapsGrowAndNoWordTwiceInARow() {
        val seq = WalkRound.sequence(12)
        seq.zipWithNext().forEach { (a, b) -> assertTrue(a.card != b.card) }
        (0 until 12).forEach { c ->
            val at = seq.withIndex().filter { it.value.card == c }.map { it.index }
            assertTrue("card $c at $at", at[1] - at[0] >= 3)
            assertTrue("card $c at $at", at[2] - at[1] >= 3)
        }
        // The first words, before the round gets crowded, get a longer second gap.
        (0 until 4).forEach { c ->
            val at = seq.withIndex().filter { it.value.card == c }.map { it.index }
            assertTrue("card $c at $at", at[2] - at[1] > at[1] - at[0])
        }
    }

    @Test
    fun smallRoundsStillWork() {
        assertEquals(3, WalkRound.sequence(1).size)
        assertEquals(6, WalkRound.sequence(2).size)
        assertTrue(WalkRound.sequence(0).isEmpty())
    }

    @Test
    fun choosesStartedCardsDueSoonAndForgottenOnes() {
        val cards = listOf(
            card("new", due = 0, first = null),
            card("far", due = 60),
            card("soon", due = 10),
            card("lapsed", due = 40, lapses = 3),
            card("due", due = 9),
        )
        val chosen = WalkRound.choose(cards, today = 10, size = 3).map { it.id }
        assertEquals(listOf("due", "soon", "lapsed"), chosen)
    }

    @Test
    fun promptIsTheFirstMeaningWithoutNotes() {
        assertEquals("dog", WalkRound.prompt("dog (m.); hound"))
        assertEquals("to go out", WalkRound.prompt("to go out [intr.]"))
    }

    @Test
    fun wordsRestAfterAWalkAndSlippingOnesNeverFillTheRound() {
        val cards = (1..30).map { card("w%02d".format(it), due = 10, lapses = if (it <= 10) 3 else 0) }
        val first = WalkRound.choose(cards, today = 10).map { it.id }
        assertEquals(4, first.count { it <= "w10" })
        val walked = WalkRound.decodeWalked(WalkRound.encodeWalked(first.associateWith { 10L } + ("old" to 5L), today = 11))
        assertEquals(first.toSet(), walked.keys)
        assertTrue(WalkRound.choose(cards, today = 11, walked = walked).none { it.id in first })
        assertEquals("a small deck still fills its round", 6, WalkRound.choose(cards.take(6), today = 11, walked = cards.associate { it.id to 11L }).size)
        assertTrue(WalkRound.decodeWalked("").isEmpty())
    }
}
