package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.vision.Network
import com.gleaped.italianlearning.domain.vision.Numbers
import com.gleaped.italianlearning.domain.vision.PageLayout
import com.gleaped.italianlearning.domain.vision.PageReader
import com.gleaped.italianlearning.domain.vision.Picture
import com.gleaped.italianlearning.domain.vision.ReadLine
import com.gleaped.italianlearning.domain.vision.Strip
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageReaderTest {
    /** A line of text beginning at [left], as high as [size], with [size] / 2 a letter. */
    private fun line(text: String, left: Int, y: Int, size: Int = 40, slope: Float = 0f): ReadLine {
        val length = text.length * size / 2f
        return ReadLine(Strip(left + length / 2, y + (left + length / 2) * slope, length, size.toFloat(), slope), text, 1f)
    }

    /** Marks every dark point as writing, so that the finding can be tried without the network. */
    private val dark = Network { input ->
        val (_, _, h, w) = input.shape.toList()
        Numbers(intArrayOf(1, 1, h, w), FloatArray(w * h) { if (input.data[it] < 0) 1f else 0f })
    }

    /** Always reads "ab": letter, nothing, letter. */
    private val ab = Network { Numbers(intArrayOf(1, 3, 3), floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) }

    private fun page(width: Int, height: Int, isDark: (Int, Int) -> Boolean) =
        Picture(width, height, IntArray(width * height) { if (isDark(it % width, it / width)) 0 else 0xFFFFFF })

    @Test
    fun aSlopingLineIsFoundWhereItLies() {
        val slope = 0.2f
        val page = page(640, 640) { x, y ->
            val u = (x - 320) * cos(slope) + (y - 300) * sin(slope)
            val v = (y - 300) * cos(slope) - (x - 320) * sin(slope)
            u in -200f..200f && v in -10f..10f
        }
        val strip = PageReader(dark, ab, listOf("a", "b")).find(page).single()
        assertEquals(320f, strip.x, 3f)
        assertEquals(300f, strip.y, 3f)
        assertEquals(slope, strip.slope, 0.02f)
        // Wider than what was marked, or tall letters would lose their heads.
        assertTrue(strip.toString(), strip.length in 405f..440f && strip.thickness in 28f..50f)
    }

    @Test
    fun linesAreReadFromTheTop() {
        val page = page(640, 640) { x, y -> x in 100..400 && (y in 100..120 || y in 300..320) }
        val lines = PageReader(dark, ab, listOf("a", "b")).read(page)
        assertEquals(listOf("ab", "ab"), lines.map { it.text })
        assertTrue(lines[0].strip.y < lines[1].strip.y)
        assertTrue(PageReader(dark, ab, listOf("a", "b")).read(page) { false }.isEmpty())
    }

    @Test
    fun aPageOnItsSideIsTurned() {
        val page = page(640, 480) { x, y -> y in 100..400 && (x in 100..120 || x in 300..320 || x in 500..520) }
        val lines = PageReader(dark, ab, listOf("a", "b")).read(page)
        assertEquals(3, lines.size)
        assertTrue(lines.all { it.strip.length > it.strip.thickness })
    }

    @Test
    fun aQuarterTurnFourTimesIsNoTurn() {
        val p = Picture(3, 2, intArrayOf(1, 2, 3, 4, 5, 6))
        assertEquals(listOf(4, 1, 5, 2, 6, 3), p.turned().pixels.toList())
        assertEquals(p.pixels.toList(), p.turned().turned().turned().turned().pixels.toList())
    }

    @Test
    fun runningTextIsJoinedAndCutWordsMadeWhole() {
        val lines = listOf(
            line("Si comunica che giovedì verrà sospesa l'eroga-", 0, 0),
            line("zione dell'acqua per lavori. Si raccomanda di", 0, 50),
            line("chiudere i rubinetti.", 0, 100),
            line("L'amministratore", 0, 300),
        )
        assertEquals("Si comunica che giovedì verrà sospesa l'erogazione dell'acqua per lavori. Si raccomanda di chiudere i rubinetti.\n\nL'amministratore", PageLayout.text(lines))
    }

    @Test
    fun aMenuKeepsItsLinesAndItsPrices() {
        val lines = listOf(
            line("€ 13,50", 1200, 50, slope = -0.05f),
            line("Risotto ai funghi porcini", 0, 50, slope = -0.05f),
            line("€ 11,00", 1200, 0, slope = -0.05f),
            line("Trofie al pesto con patate", 0, 0, slope = -0.05f),
        )
        assertEquals("Trofie al pesto con patate € 11,00\nRisotto ai funghi porcini € 13,50", PageLayout.text(lines))
    }

    @Test
    fun columnsAreReadOneAfterTheOther() {
        val left = listOf("Possibili ritardi da questa sera", "alle nove fino alla stessa ora", "di domani.")
        val right = listOf("Le aziende invitano i passeggeri", "a informarsi prima di recarsi", "in stazione.")
        val lines = left.mapIndexed { i, t -> line(t, 0, i * 50) } + right.mapIndexed { i, t -> line(t, 680, i * 50) }
        assertEquals("Possibili ritardi da questa sera alle nove fino alla stessa ora di domani.\n\nLe aziende invitano i passeggeri a informarsi prima di recarsi in stazione.", PageLayout.text(lines))
        assertEquals("", PageLayout.text(emptyList()))
    }

    @Test
    fun everyLetterItalianNeedsIsThere() {
        val letters = File("src/main/assets/eyes/letters.txt").readLines()
        "abcdefghijklmnopqrstuvzàèéìòùÀÈÉÌÒÙ€'.,;:!?()0123456789".forEach { assertTrue(it.toString(), it.toString() in letters) }
    }
}
