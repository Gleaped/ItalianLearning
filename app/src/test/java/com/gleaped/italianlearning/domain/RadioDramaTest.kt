package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.DayInput
import com.gleaped.italianlearning.domain.practice.DayPlan
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.PlanItem
import com.gleaped.italianlearning.domain.practice.RadioDrama
import com.gleaped.italianlearning.domain.practice.SessionLength
import com.gleaped.italianlearning.domain.practice.TableTalks
import com.gleaped.italianlearning.domain.speech.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RadioDramaTest {
    private val text = File("src/main/assets/practice/radiodramma.txt").readText()
    private val all = TableTalks.parse(text)

    @Test
    fun everyEpisodeIsReadWhole() {
        assertEquals((1..20).map { "radio-%02d".format(it) }, all.map { it.id })
        assertEquals(text.lines().count { Regex("[a-f]:.*").matches(it) }, all.sumOf { it.turns.size })
        for (t in all) {
            val place = text.lines().first { it.startsWith("@ ${t.id} ") }.substringAfterLast('|').trim()
            assertEquals(t.id, Place.of(place), t.place)
            assertTrue(t.id, t.before.length > 60 && t.turns.size in 14..20 && t.present.size in 2..5)
            assertTrue(t.id, t.questions.size == 3 && t.questions.all { it.wrong.size == 2 && it.text.endsWith("?") } && t.answers.size == 2)
            assertTrue(t.id, t.asked.text.endsWith("?") && t.asked.voice in t.present)
            assertTrue(t.id, t.turns.zipWithNext().none { (x, y) -> x.voice == y.voice })
        }
        assertEquals(TableTalks.CAST.keys, all.flatMap { it.present }.toSet())
    }

    @Test
    fun womenAndMenAreHeardAboutEqually() {
        fun size(men: Boolean) = all.sumOf { t -> t.turns.filter { (it.voice in LiveListening.MEN) == men }.sumOf { it.text.length } } +
            all.filter { it.manTells == men }.sumOf { it.before.length }
        val men = size(true)
        val women = size(false)
        assertTrue("$women women, $men men", men - women in -women / 8..women / 8)
    }

    @Test
    fun theRightAnswerIsNotTheLongest() {
        val questions = all.flatMap { it.questions }
        val longest = questions.count { q -> q.wrong.all { it.length < q.right.length } }
        assertTrue("$longest of ${questions.size}", longest <= questions.size * 0.4)
    }

    @Test
    fun hasItsOwnStepInThePlan() {
        val episode = all.first().let { PlanItem(it.id, it.title, 6) }
        val step = DayPlan.plan(SessionLength.NORMAL, DayInput(level = "B1", round = 0, sundayTable = episode)).last()
        assertEquals(DayPlan.DRAMA_ROUTE, step.route)
        assertEquals("Radiodramma: Non è la mia", step.label)
    }

    @Test
    fun nothingIsGivenAway() {
        assertEquals("radio-01", RadioDrama.next(all, emptySet())?.id)
        assertEquals("radio-03", RadioDrama.next(all, setOf("radio-01", "radio-02"))?.id)
        assertEquals(listOf("radio-01"), RadioDrama.open(all, setOf("radio-01")).map { it.id })
        assertNull(RadioDrama.next(all, all.map { it.id }.toSet()))
        assertEquals(20, RadioDrama.number(all, all.last()))
        assertEquals("La valigia sbagliata", RadioDrama.title(all, all[11]))
        assertEquals("Il quadro che non c'era", RadioDrama.title(all, all[12]))
    }
}
