package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.WrittenItaly
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WrittenItalyTest {
    private val source = File("src/main/assets/practice/scritte.txt").readText()
    private val pieces = WrittenItaly.parse(source)

    @Test
    fun everyPieceIsRead() {
        assertEquals(source.lines().count { it.startsWith("@ ") }, pieces.size)
        assertEquals(source.lines().count { it.startsWith("? ") }, pieces.sumOf { it.questions.size })
        assertEquals(pieces.size, pieces.distinctBy { it.id }.size)
        pieces.forEach { p ->
            assertTrue(p.id, p.text.isNotBlank() && p.questions.size == 2 && p.words.isNotEmpty())
            p.questions.forEach { q -> assertEquals(q.ask, 3, q.options().toSet().size) }
            p.words.forEach { assertTrue("${p.id}: $it", ':' in it || ';' in it) }
        }
        listOf("A1", "A2", "B1", "B2", "C1").forEach { level -> assertTrue(level, pieces.count { it.level == level } >= WrittenItaly.ROUND) }
    }

    @Test
    fun theRightAnswerIsNotGivenAwayByItsLength() {
        val all = pieces.flatMap { it.questions }
        assertTrue(all.count { q -> q.wrong.all { it.length < q.right.length } } * 2 < all.size)
    }

    @Test
    fun aRoundSuitsTheLevel() {
        listOf("A1", "A2", "B1", "B2", "C1").forEach { level ->
            val round = WrittenItaly.round(pieces, level, emptyMap(), 100, Random(2))
            assertEquals(WrittenItaly.ROUND, round.size)
            assertTrue(level, round.all { it.level == level })
        }
    }
}
