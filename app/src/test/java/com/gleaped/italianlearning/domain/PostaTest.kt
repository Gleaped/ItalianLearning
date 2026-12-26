package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.life.Posta
import com.gleaped.italianlearning.domain.life.Received
import com.gleaped.italianlearning.domain.profile.StartLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PostaTest {
    private val book = Posta.parse(File("src/main/assets/life/posta.json").readText())
    private val letters = book.people.flatMap { it.letters }

    @Test fun halfTheWritersAreWomen() {
        assertEquals(book.people.count { it.man }, book.people.count { !it.man })
    }

    @Test fun idsAreUniqueAndLevelsOnlyRise() {
        assertEquals(letters.size, letters.map { it.id }.toSet().size)
        book.people.forEach { p ->
            val levels = p.letters.map { StartLevel.LEVEL_ORDER.indexOf(it.level) }
            assertTrue(p.id, levels.all { it >= 0 } && levels == levels.sorted())
        }
    }

    /** The model answers everything that was asked, and is not taken for a refusal. */
    @Test fun modelsAnswerTheirLetters() {
        letters.forEach { l ->
            assertEquals(l.id, emptyList<Any>(), Posta.unanswered(l, l.model))
            assertEquals(l.id, l.after, Posta.after(l, l.model))
        }
    }

    @Test fun aRefusalIsHeard() {
        val dinner = book.letter("giulia-2")!!
        assertEquals(dinner.no!!.after, Posta.after(dinner, "Ciao Giulia, purtroppo sabato non posso."))
        assertEquals(listOf("Mangi tutto?"), Posta.unanswered(dinner, "Ciao! Sì, vengo volentieri!").map { it.it })
    }

    @Test fun oneLetterADayAndNoFullLetterbox() {
        val first = Posta.arriving(book, emptyList(), "A1", 10)!!
        val got = listOf(Received(first.id, 10))
        assertNull(Posta.arriving(book, got, "A1", 10))
        // Nobody answers: three wait at most, each from somebody else.
        var all = emptyList<Received>()
        for (day in 1L..30L) Posta.arriving(book, all, "B1", day)?.let { all = all + Received(it.id, day) }
        assertEquals(Posta.MAX_OPEN, all.size)
        assertEquals(Posta.MAX_OPEN, all.map { book.writer(it.id)!!.id }.toSet().size)
    }

    /** Whoever answers every day gets a letter every day until the level is used up, never one above it, and each story in order. */
    @Test fun aLevelIsPlayedThrough() {
        for (level in StartLevel.LEVEL_ORDER) {
            var all = emptyList<Received>()
            for (day in 1L..60L) {
                val l = Posta.arriving(book, all, level, day) ?: continue
                assertTrue("$level: ${l.id}", StartLevel.LEVEL_ORDER.indexOf(l.level) <= StartLevel.LEVEL_ORDER.indexOf(level))
                all = Posta.answered(all + Received(l.id, day), l.id, l.model, day)
            }
            assertTrue("$level: ${all.size}", all.size >= 3)
            book.people.forEach { p ->
                val order = all.map { it.id }.filter { id -> p.letters.any { it.id == id } }
                assertEquals(order.sorted(), order)
            }
        }
    }

    @Test fun answersSurviveStoring() {
        val all = Posta.answered(listOf(Received("giulia-1", 3)), "giulia-1", " Ciao! ", 4)
        assertEquals(all, Posta.decode(Posta.encode(all)))
        assertEquals("Ciao!", all.single().reply)
        assertFalse(all.single().open)
        assertEquals(emptyList<Received>(), Posta.decode("{broken"))
    }
}
