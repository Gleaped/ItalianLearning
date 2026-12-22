package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.domain.progress.HearIt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class HearItTest {
    private val dir = listOf(File("src/main/assets/course"), File("app/src/main/assets/course")).firstOrNull { it.isDirectory }

    @Test
    fun everyUnitOfThePathHasAnExampleToHear() {
        assumeTrue(dir != null)
        val course = ContentParser.parseCourse(File(dir, "course.json").readText())
        val path = course.units.filter { it.available && it.level in setOf("A1", "A2", "B1", "B2", "C1") }
        val units = path.mapNotNull { ref -> File(dir, "units/${ref.id}.json").takeIf { it.exists() }?.let { ContentParser.parseUnit(it.readText()) } }
        assertTrue(units.size > 20)
        assertEquals(emptyList<String>(), units.filter { HearIt.example(it) == null }.map { it.id })

        val lessons = units.flatMap { it.lessons }
        val tastes = lessons.mapNotNull { HearIt.taste(it) }
        assertTrue("${tastes.size} of ${lessons.size}", tastes.size > lessons.size * 2 / 5)
        // Never a whole conversation: one speaker's line only.
        tastes.forEach { assertTrue(it.text, " — " !in it.text && it.text.length <= 110) }
        if (System.getenv("SHOW") != null) tastes.filterIndexed { i, _ -> i % 12 == 0 }.forEach { println("${it.man} ${it.text}") }
    }
}
