package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.EarResult
import com.gleaped.italianlearning.domain.practice.EarTest
import com.gleaped.italianlearning.domain.practice.SmallWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class EarTestTest {
    private val lines = EarTest.parse(File("src/main/assets/practice/orecchio.txt").readText())

    private fun lost(typed: String, said: String) = EarTest.mark(typed, said).filter { !it.caught }.map { it.text }

    @Test
    fun everySentenceHasItsRecordingAndIsHeardNowhereElse() {
        assertEquals(72, lines.size)
        assertEquals(36, lines.count { it.clip.startsWith("w") })
        for (l in lines) assertTrue(l.clip, File("src/main/assets/voices/real/${l.clip}.ogg").length() > 1000)
        val drilled = SmallWords.parse(File("src/main/assets/practice/voci.txt").readText()).map { it.text }.toSet()
        assertTrue(lines.none { it.text in drilled })
        fun words(l: Int) = lines[l].text.split(' ').size
        assertTrue(words(0) < words(lines.lastIndex))
    }

    @Test
    fun everyTestIsAlikeAndAYearBringsNoRepeats() {
        var log = emptyList<EarResult>()
        repeat(12) { month ->
            val six = EarTest.pick(lines, log, Random(month))
            assertEquals(EarTest.SPEEDS.size, six.size)
            assertEquals(3, six.count { it.clip.startsWith("w") })
            // A woman and a man at every speed.
            for (pair in six.chunked(2)) assertEquals(2, pair.map { it.clip.first() }.distinct().size)
            assertTrue("$month", six.none { l -> log.any { l.clip in it.clips } })
            log = log + EarResult(month * 28L, 50, six.map { it.clip })
        }
        // Then the ones heard longest ago begin again.
        assertEquals(6, EarTest.pick(lines, log, Random(1)).size)
    }

    @Test
    fun countsWhatWasCaught() {
        val said = "L'acqua è più fredda dell'aria, ha detto lui."
        assertEquals(emptyList<String>(), lost("l acqua e piu freda dell'aria a detto lui", said))
        // A wrong ending was not heard.
        assertEquals(listOf("fredda"), lost("l'acqua è più freddo dell'aria ha detto lui", said))
        assertEquals(listOf("è", "più", "dell'aria,", "ha"), lost("l'acqua fredda detto lui", said))
        assertEquals(8 - 0, EarTest.mark("", said).count { !it.caught })
        // Words in the wrong place are not the sentence.
        assertEquals(1, EarTest.mark("lui detto", said).count { it.caught })
        // Everybody who writes the sentence itself gets all of it.
        for (l in lines) assertEquals(l.text, 100, EarTest.percent(listOf(EarTest.mark(l.text, l.text))))
    }

    @Test
    fun saysWhatKindOfWordsWereLost() {
        assertNull(EarTest.mostlySmall(listOf(EarTest.mark("il cane", "Il cane dorme."))))
        assertEquals(true, EarTest.mostlySmall(listOf(EarTest.mark("Vado mare amici", "Vado al mare con gli amici."))))
        assertEquals(false, EarTest.mostlySmall(listOf(EarTest.mark("il di", "Il ghiacciaio immenso di montagna scricchiola."))))
    }

    @Test
    fun resultsAreKeptAndTheNextOneIsAMonthAway() {
        val log = listOf(EarResult(100, 41, listOf("w1", "m2")), EarResult(130, 58, emptyList()))
        assertEquals(log, EarTest.decode(EarTest.encode(log)))
        assertEquals(emptyList<EarResult>(), EarTest.decode(null))
        assertEquals(emptyList<EarResult>(), EarTest.decode("x;5:200:"))
        assertEquals(158L, EarTest.nextDay(log, 131))
        assertNull(EarTest.nextDay(log, 158))
        assertNull(EarTest.nextDay(emptyList(), 158))
    }
}
