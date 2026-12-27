package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.life.Pensieri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class PensieriTest {
    private val book = Pensieri.parse(File("src/main/assets/life/pensieri.json").readText())

    @Test fun everyPlaceHasEnoughToThinkAbout() {
        assertEquals(book.places.size, book.places.map { it.id }.toSet().size)
        book.places.forEach { p ->
            assertTrue(p.id, p.questions.size > Pensieri.ROUND)
            assertEquals(p.id, p.questions.size, p.questions.map { it.ask.it }.toSet().size)
            p.questions.forEach { q ->
                assertTrue(q.ask.it, listOf(q.ask, q.short, q.full).all { it.it.isNotBlank() && it.en.isNotBlank() })
                assertTrue("${q.ask.it}: the first thought is the shorter one", q.short.it.length < q.full.it.length)
            }
        }
    }

    @Test fun aRoundIsAFewOfThem() {
        val place = book.places.first()
        val round = Pensieri.round(place, Random(1))
        assertEquals(Pensieri.ROUND, round.toSet().size)
        assertTrue(place.questions.containsAll(round))
    }
}
