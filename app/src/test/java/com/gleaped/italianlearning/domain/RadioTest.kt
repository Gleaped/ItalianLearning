package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.Radio
import com.gleaped.italianlearning.domain.practice.RadioLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RadioTest {
    private fun line(lesson: String, n: Int, level: String = "B1") =
        RadioLine(lesson, level, "Questa è la frase numero $n del giorno.")

    @Test
    fun episodeIsDistinctLongEnoughAndSized() {
        val lines = (1..40).map { line("l${it % 4}", it) } + RadioLine("x", "B1", "Ciao!") + line("l0", 1)
        val ep = Radio.episode(lines, size = 15, random = Random(1))
        assertEquals(15, ep.size)
        assertEquals(15, ep.map { it.text }.toSet().size)
        assertTrue(ep.none { it.text == "Ciao!" })
    }

    @Test
    fun lessonsAreSpreadApart() {
        val lines = (1..12).map { line(if (it <= 6) "a" else "b", it) }
        repeat(10) { seed ->
            val ep = Radio.episode(lines, size = 12, random = Random(seed))
            ep.zipWithNext().forEach { (x, y) -> assertTrue(x.lessonId != y.lessonId) }
        }
    }

    @Test
    fun levelsFilter() {
        val lines = (1..10).map { line("l$it", it, if (it % 2 == 0) "A2" else "C1") }
        assertTrue(Radio.episode(lines, levels = setOf("A2")).all { it.level == "A2" })
    }

    @Test
    fun minutesRoundUp() {
        assertEquals(1, Radio.minutes(listOf(line("a", 1))))
        assertTrue(Radio.minutes((1..15).map { line("a", it) }) in 1..3)
    }
}
