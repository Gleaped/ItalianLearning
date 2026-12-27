package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.life.Fornelli
import com.gleaped.italianlearning.domain.profile.StartLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FornelliTest {
    private val book = Fornelli.parse(File("src/main/assets/life/fornelli.json").readText())

    @Test fun everyDishCanBeCooked() {
        assertEquals(book.recipes.size, book.recipes.map { it.id }.toSet().size)
        book.recipes.forEach { r ->
            assertTrue(r.id, r.shopping.size >= 4 && r.steps.size >= 6)
            val lines = r.shopping + listOf(r.hello, r.table, r.tell)
            assertTrue(r.id, lines.all { it.it.isNotBlank() && it.en.isNotBlank() } && r.steps.all { it.it.isNotBlank() && it.en.isNotBlank() })
            assertTrue("${r.id}: the timers fit in the time it says", r.steps.sumOf { it.timer ?: 0 } <= r.minutes)
            assertTrue(r.id, r.voice in setOf("woman", "man"))
        }
    }

    @Test fun halfTheCooksAreWomen() = assertEquals(book.recipes.size, 2 * book.recipes.count { it.man })

    @Test fun theLearnersOwnLevelComesFirst() {
        assertEquals("B1", Fornelli.ordered(book) { StartLevel.distance(it, "B1") }.first().level)
        assertEquals("B2", Fornelli.ordered(book) { StartLevel.distance(it, "C1") }.first().level)
    }

    @Test fun theClockCountsDown() {
        assertEquals("10:00", Fornelli.clock(600_000))
        assertEquals("0:01", Fornelli.clock(1))
        assertEquals("0:00", Fornelli.clock(-5))
    }
}
