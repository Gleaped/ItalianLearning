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
    fun episodeIsDistinctAndLongEnough() {
        val lines = (1..40).map { line("l${it % 4}", it) } + RadioLine("x", "B1", "Ciao!") + line("l0", 1)
        val ep = Radio.episode(lines, random = Random(1))
        assertEquals(40, ep.size)
        assertEquals(40, ep.map { it.text }.toSet().size)
        assertTrue(ep.none { it.text == "Ciao!" })
    }

    @Test
    fun lessonsAreSpreadApart() {
        val lines = (1..12).map { line(if (it <= 6) "a" else "b", it) }
        repeat(10) { seed ->
            val ep = Radio.episode(lines, random = Random(seed))
            ep.zipWithNext().forEach { (x, y) -> assertTrue(x.lessonId != y.lessonId) }
        }
    }

    @Test
    fun anEpisodeLastsTenMinutesWithAFewTexts() {
        val text = (1..150).joinToString(" ") { "parola$it" }
        val texts = (1..9).map { RadioLine("t$it", "LET", "$it $text", List(10) { s -> "Frase $s." }, "Testo $it") }
        val ep = Radio.episode((1..300).map { line("l$it", it) } + texts, random = Random(3))
        assertTrue("${Radio.minutes(ep)}", Radio.minutes(ep) in 10..12)
        assertTrue(ep.count { it.title.isNotEmpty() } <= 2)
    }

    @Test
    fun theNextEpisodeBringsOthers() {
        val lines = (1..400).map { line("l$it", it) }
        val first = Radio.episode(lines, random = Random(1)).map { it.text }.toSet()
        assertTrue(Radio.episode(lines, heard = first, random = Random(2)).none { it.text in first })
        assertEquals("with nothing else, the same again", 5, Radio.episode(lines.take(5), heard = lines.map { it.text }.toSet()).size)
    }

    @Test
    fun minutesRoundUp() {
        assertEquals(1, Radio.minutes(listOf(line("a", 1))))
        assertTrue(Radio.minutes((1..15).map { line("a", it) }) in 1..3)
    }
}
