package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.MultipleChoice
import com.gleaped.italianlearning.content.Shadow
import com.gleaped.italianlearning.content.SpeakRepeat
import com.gleaped.italianlearning.domain.practice.SpeakingMix
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakingMixTest {
    private fun unit(lessonId: String, exercises: List<Exercise>) = CourseUnit(
        id = "u-$lessonId", level = "B1", title = "t", objective = "", grammarFocus = "",
        remedialUnitIds = emptyList(), lessons = listOf(Lesson(lessonId, "l", 5, exercises)), vocabulary = emptyList(),
    )

    @Test
    fun candidatesAreSpeakingExercisesOfFinishedLessonsOnly() {
        val done = unit("done", listOf(Shadow(text = "ciao"), MultipleChoice(prompt = "p", options = listOf("a", "b"), answer = 0), SpeakRepeat(text = "buongiorno")))
        val open = unit("open", listOf(Shadow(text = "arrivederci")))
        val c = SpeakingMix.candidates(listOf(done, open), setOf("done"))
        assertEquals(2, c.size)
        assertTrue(c.all { it.lessonId == "done" })
    }

    @Test
    fun pickPrefersUnseenAndCapsOneType() {
        val exercises = List(6) { Shadow(text = "frase $it") } + List(6) { SpeakRepeat(text = "dico $it") }
        val c = SpeakingMix.candidates(listOf(unit("l", exercises)), setOf("l"))
        val recent = c.filter { it.exerciseIndex < 3 }.associate { it.key to 95L }
        val picked = SpeakingMix.pick(c, recent, today = 100, Random(1))
        assertEquals(SpeakingMix.SIZE, picked.size)
        assertTrue(picked.count { it.type == "shadow" } <= 3)
        assertTrue(picked.count { it.type == "speak_repeat" } <= 3)
        assertTrue(picked.none { it.key in recent })
    }

    @Test
    fun aRoundRepeatsTheOldestRatherThanTheSameTwo() {
        val few = SpeakingMix.candidates(listOf(unit("l", List(8) { Shadow(text = "frase numero $it") } + Shadow(text = "Ciao!"))), setOf("l"))
        val asked = few.associate { it.key to 100L - it.exerciseIndex }
        val picked = SpeakingMix.pick(few, asked, today = 101, Random(1))
        assertEquals(listOf(7, 6, 5, 4, 3), picked.map { it.exerciseIndex })
        // Two weeks later they count as fresh again, and a single word is left to its lesson.
        assertTrue((1..20).flatMap { SpeakingMix.pick(few, asked, today = 130, Random(it)) }.none { it.exerciseIndex == 8 })
    }

    @Test
    fun emptyInputGivesEmptyRound() {
        assertTrue(SpeakingMix.pick(emptyList(), emptyMap(), 100, Random(1)).isEmpty())
    }

    @Test
    fun rolePlayTurnsComeBackOneAtATime() {
        val units = java.io.File("src/main/assets/course/units").listFiles()!!.map { com.gleaped.italianlearning.content.ContentParser.parseUnit(it.readText()) }
        val finished = units.flatMap { u -> u.lessons.map { it.id } }.toSet()
        val turns = SpeakingMix.roleplayTurns(units, finished)
        assertTrue("${turns.size}", turns.size >= 100)
        assertTrue(turns.all { val e = it.exercise as com.gleaped.italianlearning.content.SpeakRespond; e.prompt.endsWith("?") && e.modelAnswer.isNotBlank() && '{' !in e.prompt })
        val round = SpeakingMix.pick(turns, emptyMap(), 10, kotlin.random.Random(3))
        assertEquals(round.size, round.map { it.key }.toSet().size)
        assertTrue(SpeakingMix.roleplayTurns(units, emptySet()).isEmpty())
    }
}
