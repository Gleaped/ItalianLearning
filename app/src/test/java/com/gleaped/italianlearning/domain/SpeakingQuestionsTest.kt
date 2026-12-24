package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.SpeakingQuestions
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.SpeakableText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakingQuestionsTest {
    private val assets = File("src/main/assets")
    private val text = File(assets, "practice/questions.txt").readText()
    private val all = SpeakingQuestions.parse(text)
    private val units = File(assets, "course/units").listFiles()!!.map { ContentParser.parseUnit(it.readText()) }

    @Test
    fun everyLineIsAQuestionOfARealUnitWhoseAnswerCounts() {
        assertEquals(text.lines().count { it.isNotBlank() && !it.startsWith("#") }, all.size)
        val ids = units.map { it.id }.toSet()
        val wrong = all.mapNotNull { c ->
            val e = c.exercise as SpeakRespond
            val problem = when {
                c.unitId !in ids -> "no such unit"
                SpeakableText.italianPart(e.prompt) != e.prompt -> "would not be read whole: ${SpeakableText.italianPart(e.prompt)}"
                Grader.gradeKeywords(listOf(e.modelAnswer), e.keywords).first != Verdict.CORRECT -> "its own answer is not right"
                else -> null
            }
            problem?.let { "${c.key} ${e.prompt}: $it" }
        }
        assertEquals(emptyList<String>(), wrong)
        assertEquals(all.size, all.map { it.key }.toSet().size)
        assertEquals(all.size, all.map { (it.exercise as SpeakRespond).prompt }.toSet().size)
    }

    @Test
    fun bothVoicesAskAboutEquallyOften() {
        val man = all.count { (it.exercise as SpeakRespond).manVoice }
        assertTrue("$man of ${all.size}", man * 100 / all.size in 40..60)
    }

    @Test
    fun theyOpenWithTheirUnits() {
        val first = units.first { it.id == "a1-01" }
        assertTrue(SpeakingQuestions.open(all, units, setOf(first.lessons.first().id), StartLevel.A1).isEmpty())
        val done = first.lessons.map { it.id }.toSet()
        assertEquals(setOf("a1-01"), SpeakingQuestions.open(all, units, done, StartLevel.A1).map { it.unitId }.toSet())
        // Whoever starts at B1 has A2 behind them already.
        val b1 = SpeakingQuestions.open(all, units, emptySet(), StartLevel.B1)
        assertTrue(b1.size > 20 && b1.all { it.unitId.startsWith("a2") || it.unitId == "sp-a2" })
    }
}
