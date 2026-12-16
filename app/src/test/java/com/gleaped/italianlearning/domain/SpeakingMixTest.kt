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
        val recent = c.filter { it.exerciseIndex < 3 }.map { it.key }.toSet()
        val picked = SpeakingMix.pick(c, recent, Random(1))
        assertEquals(SpeakingMix.SIZE, picked.size)
        assertTrue(picked.count { it.type == "shadow" } <= 3)
        assertTrue(picked.count { it.type == "speak_repeat" } <= 3)
        assertTrue(picked.none { it.key in recent })
    }

    @Test
    fun emptyInputGivesEmptyRound() {
        assertTrue(SpeakingMix.pick(emptyList(), emptySet(), Random(1)).isEmpty())
    }
}
