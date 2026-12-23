package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.GrammarNote
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.MultipleChoice
import com.gleaped.italianlearning.domain.practice.RuleCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class RuleCheckTest {
    private fun unit(id: String, questions: Int, topic: String) = CourseUnit(
        id = id, level = "B1", title = id, objective = "", grammarFocus = "", remedialUnitIds = emptyList(),
        lessons = listOf(Lesson("$id-l1", "L", 5, listOf(GrammarNote(topic = topic), MultipleChoice(id = "$id-w", prompt = "W", options = listOf("a", "b"), answer = 0, stage = "warmup")) + List(questions) { MultipleChoice(id = "$id-$it", prompt = "Q$it", options = listOf("a", "b"), answer = 0) })),
        vocabulary = emptyList(),
    )

    @Test
    fun lessonIdsRoundTrip() {
        assertEquals("futuro-semplice", RuleCheck.topicOf(RuleCheck.lessonId("futuro-semplice")))
        assertNull(RuleCheck.topicOf("mix"))
        assertNull(RuleCheck.topicOf("rule-"))
    }

    @Test
    fun everyRulePageWithLessonsHasEnoughQuestions() {
        val dir = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        val units = File(dir, "course/units").listFiles()!!.map { ContentParser.parseUnit(it.readText()) }
        for (topic in listOf("dimostrativi", "indefiniti", "plurali-irregolari", "verbi-preposizioni", "fare-lasciare", "pronomi-relativi")) {
            assertTrue(topic, RuleCheck.candidates(units, topic).size >= RuleCheck.SIZE)
        }
    }

    @Test
    fun questionsComeOnlyFromTheLessonsThatTeachTheRule() {
        val units = listOf(unit("b1-03", 5, "futuro"), unit("b1-07", 5, "futuro"), unit("c1-01", 5, "passivo"))
        val candidates = RuleCheck.candidates(units, "futuro")
        assertEquals(10, candidates.size)
        val picked = RuleCheck.pick(candidates, emptySet(), Random(1))
        assertEquals(RuleCheck.SIZE, picked.size)
        assertTrue(picked.all { it.unitId != "c1-01" })
        // The units take turns.
        assertEquals(3, picked.count { it.unitId == "b1-03" })
    }
}
