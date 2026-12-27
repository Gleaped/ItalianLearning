package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.VoiceNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class VoiceNotesTest {
    private val text = File("src/main/assets/practice/vocali.txt").readText()
    private val all = VoiceNotes.parse(text)

    @Test
    fun everyMessageIsReadWhole() {
        assertEquals(text.lines().count { it.startsWith("@") }, all.size)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        for (n in all) {
            assertTrue(n.id, n.id.startsWith("voc-" + n.level.lowercase()))
            assertTrue(n.id, n.lines.size in 5..8 && n.lines.sumOf { it.split(' ').size } in 60..170)
            assertTrue(n.id, n.questions.size == 3 && n.questions.all { it.wrong.size == 2 && it.right.isNotBlank() && it.text.endsWith("?") })
            assertTrue(n.id, n.replies.size == 2 && '*' !in n.note)
        }
        // One message, one voice.
        val voices = text.split("\n@ ").drop(1).map { m -> m.lines().filter { Regex("[a-f]:.*").matches(it) }.map { it[0] }.distinct().size }
        assertTrue(voices.all { it == 1 })
    }

    @Test
    fun womenAndMenSendAboutEquallyMany() {
        val men = all.count { it.voice in LiveListening.MEN }
        assertTrue("$men of ${all.size}", abs(all.size - 2 * men) <= 1)
    }

    @Test
    fun theRightAnswerIsNotTheLongest() {
        val questions = all.flatMap { it.questions }
        val longest = questions.count { q -> q.wrong.all { it.length < q.right.length } }
        assertTrue("$longest of ${questions.size}", longest <= questions.size * 0.4)
    }

    @Test
    fun offersTheNextMessage() {
        assertNull(VoiceNotes.next(emptyList(), "B1", emptyMap(), 10))
        assertEquals("voc-b1-1", VoiceNotes.next(all, "B1", emptyMap(), 10)?.id)
        assertEquals("voc-a2-1", VoiceNotes.next(all, "B1", mapOf("voc-a2-1" to DrillMemory.answer(null, false, 9)), 10)?.id)
        val heard = all.associate { it.id to ItemMemory(DrillMemory.LEARNED, 100, 0) } + ("voc-c1-3" to ItemMemory(DrillMemory.LEARNED, 50, 0))
        assertEquals("voc-c1-3", VoiceNotes.next(all, "B1", heard, 10)?.id)
    }
}
