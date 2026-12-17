package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.progress.VocabSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VocabSizeTest {
    @Test
    fun bandsCountDistinctRanks() {
        val ranks = (1..900).toList() + (1..900).toList() + (1001..1500) + listOf(7999, 8000, 8001, 0, -3)
        val p = VocabSize.profile(ranks)
        assertEquals(8, p.bands.size)
        assertEquals(900, p.bands[0].met)
        assertEquals(90, p.bands[0].percent)
        assertEquals(500, p.bands[1].met)
        assertEquals(2, p.bands[7].met)
        assertEquals(1402, p.estimate)
    }

    @Test
    fun secureCountsDistinctPositiveRanks() {
        assertEquals(2, VocabSize.profile(emptyList(), listOf(5, 5, 9, 0)).secure)
        assertTrue(VocabSize.profile(emptyList()).isEmpty)
    }

    @Test
    fun levelMarks() {
        assertNull(VocabSize.levelFor(1_000))
        assertEquals("A2", VocabSize.levelFor(1_500))
        assertEquals("B2", VocabSize.levelFor(3_500))
        assertEquals("B1" to 2_750, VocabSize.nextMark(2_000))
        assertNull(VocabSize.nextMark(5_000))
    }
}
