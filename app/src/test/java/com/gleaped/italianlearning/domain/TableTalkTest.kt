package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.Radio
import com.gleaped.italianlearning.domain.practice.RealItalian
import com.gleaped.italianlearning.domain.practice.TableTalks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

class TableTalkTest {
    private val text = File("src/main/assets/practice/tavolata.txt").readText()
    private val all = TableTalks.parse(text)

    @Test
    fun everyMealIsReadWhole() {
        assertEquals(text.lines().count { it.startsWith("@") }, all.size)
        assertEquals(text.lines().count { Regex("[a-f]:.*").matches(it) }, all.sumOf { it.turns.size })
        assertEquals(text.lines().count { it.startsWith("?") }, all.sumOf { it.questions.size })
        assertEquals(all.size, all.map { it.id }.distinct().size)
        for (t in all) {
            assertTrue(t.id, t.id.startsWith("tav-" + t.level.lowercase()) && t.level in RealItalian.LEVELS)
            assertTrue(t.id, t.turns.size in 12..20 && t.present.size in 4..6 && t.questions.size in 3..4)
            assertTrue(t.id, t.asked.text.endsWith("?") || t.asked.text.contains("?") || t.asked.text.contains("Sinceramente"))
            assertEquals(t.id, 2, t.answers.size)
            assertTrue(t.id, '*' !in t.note && t.turns.none { '*' in it.text })
            for (q in t.questions) {
                assertTrue("${t.id} ${q.text}", q.text.endsWith("?") && q.right.isNotBlank() && q.wrong.size == 2)
                assertEquals(q.text, 3, TableTalks.options(q, Random(1)).distinct().size)
                assertTrue(q.text, q.right in TableTalks.options(q, Random(2)))
            }
            // Nobody answers themselves.
            assertTrue(t.id, t.turns.zipWithNext().none { (x, y) -> x.voice == y.voice })
        }
        for (l in RealItalian.LEVELS) assertTrue(l, all.count { it.level == l } >= 2)
    }

    @Test
    fun womenAndMenSpeakAboutEqually() {
        val men = all.sumOf { t -> t.turns.count { it.voice in LiveListening.MEN } }
        assertTrue("$men", abs(all.sumOf { it.turns.size } - 2 * men) <= 6)
        val asking = all.count { it.asked.voice in LiveListening.MEN }
        assertTrue("$asking", abs(all.size - 2 * asking) <= 2)
    }

    @Test
    fun theRightAnswerIsNotTheLongest() {
        val longest = all.flatMap { it.questions }.count { q -> q.wrong.all { it.length < q.right.length } }
        val total = all.sumOf { it.questions.size }
        assertTrue("$longest of $total", longest <= total * 0.45)
    }

    @Test
    fun radioBringsBackOnlyWhatWasMet() {
        val lines = Radio.talk(all.map { it.piece }, setOf("tav-b1-1", "nobody"))
        assertEquals(listOf("tav-b1-1"), lines.map { it.lessonId })
        assertEquals(all.first { it.id == "tav-b1-1" }.turns, lines.single().turns)
        assertEquals(lines, Radio.episode(lines))
    }

    @Test
    fun offersTheNextMeal() {
        assertNull(TableTalks.next(emptyList(), "B1", emptyMap(), 10))
        assertEquals("B1", TableTalks.next(all, "B1", emptyMap(), 10)?.level)
        // One missed comes back first.
        assertEquals("tav-a1-1", TableTalks.next(all, "B1", mapOf("tav-a1-1" to DrillMemory.answer(null, false, 9)), 10)?.id)
        // With the learner's own level done, those below come before those above.
        val b1 = all.filter { it.level == "B1" }.associate { it.id to ItemMemory(3, 100, 0) }
        assertEquals("A2", TableTalks.next(all, "B1", b1, 10)?.level)
        val done = all.associate { it.id to ItemMemory(3, 100L + it.id.length, 0) } + ("tav-c1-1" to ItemMemory(4, 50, 0))
        assertEquals("tav-c1-1", TableTalks.next(all, "B1", done, 10)?.id)
    }
}
