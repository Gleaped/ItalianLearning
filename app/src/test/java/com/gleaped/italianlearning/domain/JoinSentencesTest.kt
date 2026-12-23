package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Translate
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.oral.OralPaper
import com.gleaped.italianlearning.domain.srs.ReviewLoad
import java.io.File
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The parts of the exam that ask for whole sentences: joining two into one (C.2), and the examiner who answers back. */
class JoinSentencesTest {
    private val assets = File("src/main/assets")
    private fun unit(id: String): CourseUnit = ContentParser.parseUnit(File(assets, "course/units/$id.json").readText())

    @Test
    fun sentencesToJoinTakeEveryGoodWayAndNoBadOne() {
        val joins = listOf("celi-03", "celi-06", "celi-09", "celi-15").flatMap { u ->
            unit(u).lessons.flatMap { it.exercises }.filterIsInstance<Translate>().filter { it.joins }
        }
        assertEquals(7 * 3 + 9, joins.size)
        assertEquals("no sentence is met twice", joins.size, joins.map { it.source }.toSet().size)
        fun verdict(start: String, said: String) = joins.first { it.source.startsWith(start) }.let { e ->
            Grader.gradeTranslation(said, e.answers, e.alsoRight(), Freedom.MEANING).verdict
        }
        joins.forEach { e ->
            assertTrue(e.source, "\n" in e.source)
            // The two sentences handed back as they stand are not joined.
            assertEquals(e.source, Verdict.WRONG, Grader.gradeTranslation(e.source.replace("\n", " "), e.answers, e.alsoRight(), Freedom.MEANING).verdict)
        }
        assertEquals(Verdict.CORRECT, verdict("Luca era", "Sebbene Luca fosse stanchissimo, è andato alla festa lo stesso."))
        assertEquals(Verdict.CORRECT, verdict("Luca era", "Luca è andato alla festa anche se era stanchissimo"))
        assertEquals(Verdict.WRONG, verdict("Luca era", "Benché Luca era stanchissimo, è andato alla festa."))
        assertEquals(Verdict.CORRECT, verdict("Era tardi", "Era tardi, quindi abbiamo deciso di prendere un taxi."))
        assertEquals(Verdict.WRONG, verdict("Ieri abbiamo visitato", "La casa di cui abbiamo visitato ieri è troppo cara per noi."))
        assertEquals(Verdict.WRONG, verdict("Abbasso", "Abbasso la voce per dormire."))
        assertEquals(Verdict.CORRECT, verdict("Non sapevo che", "Siccome non sapevo che eri malato, non ti ho chiamato."))
    }

    @Test
    fun theExaminerAnswersInEveryRolePlay() {
        val json = Json { ignoreUnknownKeys = true }
        File(assets, "oral").listFiles()!!.filter { it.extension == "json" }.forEach { f ->
            val paper = json.decodeFromString(OralPaper.serializer(), f.readText())
            paper.tasks.forEach { t ->
                val asked = t.questions(Random(1))
                if (t.kind == "roleplay") assertEquals(f.name, t.turns, asked) else assertEquals(f.name, 1, asked.size)
                if (t.kind == "roleplay") assertTrue(f.name, asked.size in 3..4 && asked.all { "?" in it })
            }
        }
    }

    @Test
    fun onAFullDayAWordGivesItsTurnToItsTwin() {
        assertEquals(120L, ReviewLoad.afterTwin(due = 110L, interval = 10))
        assertEquals(111L, ReviewLoad.afterTwin(due = 110L, interval = 0))
    }
}
