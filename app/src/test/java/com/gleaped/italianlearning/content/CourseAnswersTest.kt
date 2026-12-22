package com.gleaped.italianlearning.content

import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The course's own questions against the marking rules. */
class CourseAnswersTest {
    private val lessons = requireNotNull(File("src/main/assets/course").takeIf { it.isDirectory } ?: File("app/src/main/assets/course").takeIf { it.isDirectory })
        .walkTopDown()
        .filter { it.extension == "json" && it.name != "course.json" }
        .mapNotNull { runCatching { ContentParser.parseUnit(it.readText()) }.getOrNull() }
        .flatMap { it.lessons }
        .toList()

    /** Accepting more wordings must never accept the very sentence the learner was asked to change. */
    @Test
    fun handingTheQuestionBackIsNeverRight() {
        assertTrue(lessons.size > 100)
        val accepted = lessons.flatMap { lesson ->
            lesson.exercises.mapNotNull { e ->
                val (source, answers) = when (e) {
                    is ErrorCorrection -> e.sentence to e.answers
                    is Transform -> e.source to e.answers
                    else -> return@mapNotNull null
                }
                val r = Grader.gradeTyped(source, answers, freedom = Freedom.FORM, unchanged = source)
                "${lesson.id}: $source".takeIf { r.verdict != Verdict.WRONG }
            }
        }
        assertEquals(emptyList<String>(), accepted)
    }
}
