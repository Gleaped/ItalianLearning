package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.life.Bivio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BivioTest {
    private val book = Bivio.parse(File("src/main/assets/life/bivi.json").readText())

    @Test fun everyPageCanBeReachedAndLeadsToAnEnding() = book.stories.forEach { s ->
        assertEquals(s.id, s.pages.size, s.pages.map { it.id }.toSet().size)
        s.pages.forEach { p ->
            assertTrue("${s.id}/${p.id}", (p.ending == null) == p.choices.isNotEmpty())
            p.choices.forEach { c -> assertTrue("${s.id}/${p.id} leads to ${c.to}", s.page(c.to) != null) }
        }
        val reached = mutableSetOf(s.first.id)
        while (s.pages.any { p -> p.id in reached && p.choices.any { reached.add(it.to) } }) Unit
        assertEquals("${s.id}: pages nobody can read", emptyList<String>(), s.pages.map { it.id } - reached)
        val ends = s.pages.filter { it.ending != null }.map { it.id }.toMutableSet()
        while (s.pages.any { p -> p.id !in ends && p.choices.any { it.to in ends } && ends.add(p.id) }) Unit
        assertEquals("${s.id}: no way out", emptyList<String>(), s.pages.map { it.id } - ends)
        assertTrue(s.id, s.endings.toSet().size >= 3)
    }

    /** The reader is in the story, so it may not show whether they are a man or a woman. */
    @Test fun theReaderIsAnybody() = book.stories.forEach { s ->
        s.pages.forEach { p ->
            val told = Regex("\\b(sei|eri|ti senti|ti sei|stai) (già |appena |molto )?\\p{L}+(ato|uto|ito|ata|uta|ita|anco|anca|ento|enta)\\b", RegexOption.IGNORE_CASE)
            assertNull("${s.id}/${p.id}", (listOf(p.text) + p.choices.map { it.it }).firstNotNullOfOrNull { told.find(it)?.value })
        }
    }

    @Test fun theStoryGoesOnWhereItWasLeft() {
        val s = book.stories.first()
        val end = s.pages.first { it.ending != null }
        val before = s.pages.first { p -> p.choices.any { it.to == end.id } }
        assertEquals(s.first, Bivio.page(s, null))
        var r = Bivio.turn(s, null, before.id)
        r = Bivio.turn(s, r, end.id)
        assertEquals(end, Bivio.page(s, Bivio.decode(Bivio.encode(listOf(r))).single()))
        assertEquals(listOf(end.id), r.found)
        assertEquals("the page before, to choose again", before, Bivio.page(s, Bivio.back(r)))
        assertEquals("an ending once found stays found", listOf(end.id), Bivio.restart(r).found)
        assertEquals(s.first, Bivio.page(s, Bivio.restart(r)))
        assertEquals("a page that is gone", s.first, Bivio.page(s, r.copy(path = listOf("x"))))
    }
}
