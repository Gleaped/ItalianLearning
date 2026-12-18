package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ConnectorDrill
import com.gleaped.italianlearning.domain.practice.ConnectorGap
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DrillMemoryTest {
    private val today = 20_000L

    @Test
    fun rightAnswersSpaceOutAndAMissStartsAgain() {
        var s = DrillMemory.answer(null, right = true, today = today)
        assertEquals(ItemMemory(1, today + 1, 0), s)
        s = DrillMemory.answer(s, true, today + 1)
        assertEquals(ItemMemory(2, today + 4, 0), s)
        s = DrillMemory.answer(s, false, today + 4)
        assertEquals(ItemMemory(0, today + 4, 1), s)
        repeat(10) { s = DrillMemory.answer(s, true, today) }
        assertEquals(DrillMemory.INTERVALS.size - 1, s.box)
    }

    @Test
    fun aRoundTakesDueFirstThenNewThenSoonest() {
        val pool = (1..20).map { "i$it" }
        val states = mapOf(
            "i1" to ItemMemory(0, today - 2, 3),
            "i2" to ItemMemory(4, today, 0),
            "i3" to ItemMemory(2, today + 5, 0),
            "i4" to ItemMemory(1, today + 1, 0),
        )
        val round = DrillMemory.pick(pool, { it }, states, today, 5, Random(1))
        assertEquals(5, round.size)
        assertTrue("i1" in round && "i2" in round)
        assertTrue("i3" !in round && "i4" !in round)
        // Everything met and ahead of schedule: the ones due soonest.
        val allMet = pool.associateWith { ItemMemory(3, today + pool.indexOf(it) + 1, 0) }
        assertEquals(setOf("i1", "i2", "i3"), DrillMemory.pick(pool, { it }, allMet, today, 3, Random(2)).toSet())
    }

    @Test
    fun drillsKeepTheirOwnItemsAndTheFileRoundTrips() {
        val all = mapOf(
            DrillMemory.key(MemoryDrill.FORMAL, "a") to ItemMemory(1, today, 0),
            DrillMemory.key(MemoryDrill.CONNECTORS, "a") to ItemMemory(3, today + 9, 2),
        )
        assertEquals(mapOf("a" to ItemMemory(1, today, 0)), DrillMemory.of(MemoryDrill.FORMAL, all))
        assertEquals(1, DrillMemory.learned(DrillMemory.of(MemoryDrill.CONNECTORS, all)))
        assertEquals(1, DrillMemory.dueCount(DrillMemory.of(MemoryDrill.FORMAL, all), today))
        assertEquals(all, DrillMemory.deserialize(DrillMemory.serialize(all) + "\nbroken\tline"))
        assertEquals(emptyMap<String, ItemMemory>(), DrillMemory.deserialize(null))
    }

    @Test
    fun aMissedConnectorComesBackTheNextDay() {
        val gaps = (1..30).map { ConnectorGap("g$it", "A ___ b.", "x", listOf("y"), "why", "B1") }
        val memory = mapOf("g7" to DrillMemory.answer(null, right = false, today = today - 1).copy(due = today))
        repeat(5) { seed ->
            assertTrue(ConnectorDrill.round(gaps, "B2", Random(seed), memory = memory, today = today).any { it.gap.id == "g7" })
        }
    }
}
