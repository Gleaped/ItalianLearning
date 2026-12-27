package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.SpokenItalian
import com.gleaped.italianlearning.domain.practice.SpokenKind
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenItalianTest {
    private val text = File("src/main/assets/practice/parlato.txt").readText()
    private val items = SpokenItalian.parse(text)

    @Test
    fun everyLineIsRead() {
        assertEquals(text.lines().count { it.isNotBlank() && !it.startsWith("#") }, items.size)
        assertEquals(items.size, items.distinctBy { it.id }.size)
        items.forEach { i ->
            assertTrue(i.text, i.level in listOf("A2", "B1", "B2", "C1"))
            assertTrue(i.text, i.asked.isNotBlank() && '[' !in i.text && ']' !in i.text)
            assertEquals(i.text, 3, SpokenItalian.options(i).toSet().size)
            assertTrue(i.text, i.note.length > 20)
        }
        SpokenKind.entries.forEach { k -> assertTrue(k.id, items.count { it.kind == k } >= 2 * SpokenItalian.ROUND) }
    }

    @Test
    fun theRightAnswerIsNotGivenAwayByItsLength() {
        val longest = items.count { i -> i.wrong.all { it.length < i.meaning.length } }
        assertTrue("$longest of ${items.size}", longest * 2 < items.size)
    }

    @Test
    fun thePartAskedForIsTheOneInBrackets() {
        val i = SpokenItalian.parse("B1 | corto | [Mi sa che] piove. | I think | I hope | no idea | A note that is long enough.").single()
        assertEquals("Mi sa che", i.asked)
        assertEquals("Mi sa che piove.", i.text)
        assertTrue(i.spoken)
        assertFalse(SpokenItalian.parse("B1 | chat | [Cmq] sì | anyway | now | never | A note.").single().spoken)
        assertTrue(SpokenItalian.parse("B1 | corto | no brackets | a | b | c | d").isEmpty())
    }

    @Test
    fun aRoundStartsNearTheLearnerAndBringsBackWhatWasMissed() {
        val first = SpokenItalian.round(items, null, "B1", emptyMap(), 100, Random(1))
        assertEquals(SpokenItalian.ROUND, first.size)
        assertTrue(first.all { it.level == "B1" })
        val missed = items.first { it.level == "C1" }
        val memory = mapOf(missed.id to DrillMemory.answer(null, false, 99))
        assertTrue(missed in SpokenItalian.round(items, null, "B1", memory, 100, Random(1)))
        assertTrue(SpokenItalian.round(items, SpokenKind.CHAT, "B1", emptyMap(), 100, Random(1)).all { it.kind == SpokenKind.CHAT })
    }
}
