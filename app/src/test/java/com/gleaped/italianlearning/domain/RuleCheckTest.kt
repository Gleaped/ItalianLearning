package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.MultipleChoice
import com.gleaped.italianlearning.domain.practice.RuleCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RuleCheckTest {
    private fun unit(id: String, questions: Int) = CourseUnit(
        id = id, level = "B1", title = id, objective = "", grammarFocus = "", remedialUnitIds = emptyList(),
        lessons = listOf(Lesson("$id-l1", "L", 5, List(questions) { MultipleChoice(id = "$id-$it", prompt = "Q$it", options = listOf("a", "b"), answer = 0) })),
        vocabulary = emptyList(),
    )

    @Test
    fun lessonIdsRoundTrip() {
        assertEquals("futuro-semplice", RuleCheck.topicOf(RuleCheck.lessonId("futuro-semplice")))
        assertNull(RuleCheck.topicOf("mix"))
        assertNull(RuleCheck.topicOf("rule-"))
    }

    @Test
    fun questionsComeOnlyFromRelatedUnitsAndAnyLesson() {
        val units = listOf(unit("b1-03", 5), unit("b1-07", 5), unit("c1-01", 5))
        val candidates = RuleCheck.candidates(units, listOf("b1-03", "b1-07"))
        assertEquals(10, candidates.size)
        val picked = RuleCheck.pick(candidates, emptySet(), Random(1))
        assertEquals(RuleCheck.SIZE, picked.size)
        assertTrue(picked.all { it.unitId != "c1-01" })
        // The units take turns.
        assertEquals(3, picked.count { it.unitId == "b1-03" })
    }
}
