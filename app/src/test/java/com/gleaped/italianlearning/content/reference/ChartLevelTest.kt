package com.gleaped.italianlearning.content.reference

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ChartLevelTest {
    private val topics = ReferenceParser.parse(File("src/main/assets/grammar/reference.json").readText()).sections.flatMap { it.topics }
    private fun columns(id: String, level: String) = topics.first { it.id == id }.tables.mapNotNull { it.upTo(level) }.map { it.columns.drop(1) }

    @Test
    fun `a beginner sees the present and the rest comes with the levels`() {
        assertEquals(listOf(listOf("presente")), columns("essere", "A1"))
        assertEquals(listOf(listOf("presente", "imperfetto", "futuro"), listOf("pass. prossimo")), columns("essere", "A2"))
        assertEquals(listOf("presente", "futuro", "cong. pres."), columns("irregolari-modali", "B1").first())
        topics.flatMap { it.tables }.forEach { assertSame(it, it.upTo("C1")) }
    }

    @Test
    fun `every row keeps as many cells as there are columns`() {
        for (level in listOf("A1", "A2", "B1", "B2")) topics.flatMap { it.tables }.mapNotNull { it.upTo(level) }.filter { it.columns.isNotEmpty() }.forEach { t ->
            t.rows.forEach { assertEquals(t.title, t.columns.size, maxOf(t.columns.size, it.size)) }
        }
    }
}
