package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.content.Roleplay
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** What the course shows as a good spoken answer must be marked as one. */
class ModelAnswerTest {
    @Test
    fun everyModelAnswerWouldBeMarkedRight() {
        val bad = File("src/main/assets/course/units").listFiles().orEmpty().filter { it.extension == "json" }.sorted().flatMap { file ->
            ContentParser.parseUnit(file.readText()).lessons.flatMap { lesson ->
                lesson.exercises.flatMap { e ->
                    when (e) {
                        is SpeakRespond -> listOf(e.modelAnswer to e.keywords)
                        is Roleplay -> e.turns.filter { !it.isNpc }.map { it.text to it.keywords }
                        else -> emptyList()
                    }
                }.filter { (said, words) -> said.isNotBlank() && Grader.gradeKeywords(listOf(said), words).first != Verdict.CORRECT }
                    .map { (said, words) -> "${lesson.id}: $said $words" }
            }
        }
        assertEquals(emptyList<String>(), bad)
    }
}
