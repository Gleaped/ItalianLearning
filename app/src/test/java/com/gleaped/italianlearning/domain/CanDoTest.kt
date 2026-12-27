package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.UnitRef
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.progress.CanDo
import com.gleaped.italianlearning.domain.progress.CanDoItem
import org.junit.Assert.assertEquals
import org.junit.Test

class CanDoTest {
    @Test
    fun whatComesNextStartsAtTheLearnersLevel() {
        val items = listOf("A1", "A2", "B1").map { CanDoItem("u-$it", it, "You can.", done = false) }
        assertEquals("u-B1", CanDo.next(items, StartLevel.B1)?.unitId)
        assertEquals("u-A1", CanDo.next(items, StartLevel.A1)?.unitId)
        assertEquals("u-A1", CanDo.next(items, StartLevel.B2)?.unitId)
    }

    @Test
    fun objectivesBecomeStatements() {
        assertEquals(
            "You can greet people, say and spell your name, and say where you are from.",
            CanDo.statement("By the end you can greet people, say and spell your name, and say where you are from."),
        )
        assertEquals(
            "You can tell the same event three ways.",
            CanDo.statement("By the end of this review you can tell the same event three ways. More text here."),
        )
        assertEquals("Sai argomentare a lungo.", CanDo.statement("Alla fine del percorso sai argomentare a lungo."))
        assertEquals("Usi formule pronte", CanDo.statement("Alla fine dell'unità usi formule pronte").orEmpty().dropLast(1))
        assertEquals(null, CanDo.statement("  "))
    }

    @Test
    fun aUnitWrittenLaterIsNotDoneBeforeItIsBegun() {
        fun lesson(id: String) = Lesson(id = id, title = id, minutes = 5, exercises = emptyList(), added = true)
        val unit = CourseUnit(id = "u", level = "B2", title = "U", objective = "By the end you can argue.", grammarFocus = "", remedialUnitIds = emptyList(), vocabulary = emptyList(), lessons = listOf(lesson("u-l1"), lesson("u-l2")))
        val course = Course(units = listOf(UnitRef(id = "u", level = "B2", title = "U", available = true)))
        assertEquals(listOf(false), CanDo.items(course, mapOf("u" to unit), emptySet()).map { it.done })
        assertEquals(listOf(true), CanDo.items(course, mapOf("u" to unit), setOf("u-l1")).map { it.done })
    }
}
