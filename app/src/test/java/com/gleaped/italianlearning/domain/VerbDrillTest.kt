package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.TenseSet
import com.gleaped.italianlearning.domain.practice.VerbDrill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerbDrillTest {
    private val persons = listOf("io", "tu", "lui/lei", "noi", "voi", "loro")

    private fun table(title: String, forms: String, who: List<String> = persons): String {
        val rows = who.zip(forms.split('|')).joinToString(",") { (p, f) -> """["$p","$f"]""" }
        return """{"title":"$title","columns":["",""],"rows":[$rows]}"""
    }

    private fun verb(lemma: String, vararg tables: String) =
        LemmaRow(1, lemma, "verb", null, "x", null, null, null, 10, null, """{"tables":[${tables.joinToString(",")}]}""")

    private val finire = verb(
        "finire",
        table("Indicativo passato prossimo", "ho finito|hai finito|ha finito|abbiamo finito|avete finito|hanno finito"),
        table("Congiuntivo trapassato", "avessi finito|avessi finito|avesse finito|avessimo finito|aveste finito|avessero finito"),
        table("Indicativo passato prossimo (con essere)", "sono finito/a|sei finito/a|è finito/a|siamo finiti/e|siete finiti/e|sono finiti/e"),
    )

    @Test
    fun aVerbWithBothAuxiliariesAcceptsBoth() {
        val all = VerbDrill.questionsFor(finire, TenseSet.ALL.titles)
        assertEquals("the second passato prossimo is not a question of its own", 12, all.size)
        val they = all.first { it.tense == "Indicativo passato prossimo" && it.person == "loro" }
        assertEquals(Verdict.CORRECT, VerbDrill.grade("hanno finito", they))
        assertEquals(Verdict.CORRECT, VerbDrill.grade("sono finite", they))
        assertEquals(Verdict.WRONG, VerbDrill.grade("sono finita", they))
        assertEquals(Verdict.CORRECT, VerbDrill.grade("fosse finita", all.first { it.tense == "Congiuntivo trapassato" && it.person == "lui/lei" }))
    }

    @Test
    fun oneAuxiliaryStaysOne() {
        val vedere = verb("vedere", table("Indicativo passato prossimo", "ho visto|hai visto|ha visto|abbiamo visto|avete visto|hanno visto"))
        assertEquals(Verdict.WRONG, VerbDrill.grade("sono visto", VerbDrill.questionsFor(vedere, TenseSet.EVERYDAY.titles).first()))
        assertEquals("avrei finito", VerbDrill.otherAuxiliary("sarei finito/a", "io"))
        assertNull(VerbDrill.otherAuxiliary("mi sono alzato/a", "io"))
    }

    @Test
    fun bothImperativesOfFareCount() {
        val fare = verb("fare", table("Imperativo", "fa' / fai|faccia", listOf("tu", "Lei")))
        val q = VerbDrill.questionsFor(fare, TenseSet.CONDITIONAL.titles).first()
        listOf("fai", "fa'").forEach { assertEquals(it, Verdict.CORRECT, VerbDrill.grade(it, q)) }
    }

    @Test
    fun thingsThatHappenAreAskedInTheThirdPersonOnly() {
        val succedere = verb(
            "succedere",
            table("Indicativo presente", "succedo|succedi|succede|succediamo|succedete|succedono"),
            table("Imperativo", "succedi|succeda", listOf("tu", "Lei")),
        )
        assertEquals(listOf("succede", "succedono"), VerbDrill.questionsFor(succedere, TenseSet.ALL.titles).map { it.form })
        assertTrue(VerbDrill.questionsFor(verb("militare", table("Indicativo presente", "milito")), TenseSet.ALL.titles).isEmpty())
    }

    @Test
    fun theOtherRightFormsCount() {
        val ricevere = verb("ricevere", table("Indicativo passato remoto", "ricevei|ricevesti|ricevé|ricevemmo|riceveste|riceverono"), table("Congiuntivo presente", "riceva|riceva|riceva|riceviamo|riceviate|ricevano"))
        val all = VerbDrill.questionsFor(ricevere, TenseSet.ALL.titles)
        listOf("ricevetti", "tu ricevesti", "ricevette", "ricevemmo", "riceveste", "ricevettero").forEachIndexed { i, said -> assertEquals(said, Verdict.CORRECT, VerbDrill.grade(said, all.filter { "remoto" in it.tense }[i])) }
        assertEquals(Verdict.CORRECT, VerbDrill.grade("che io riceva", all.first { "Cong" in it.tense }))
        val dare = verb("dare", table("Indicativo passato remoto", "diedi|desti|diede|demmo|deste|diedero"))
        assertEquals(Verdict.CORRECT, VerbDrill.grade("dettero", VerbDrill.questionsFor(dare, TenseSet.PAST.titles).last()))
        val vedere = verb("vedere", table("Indicativo passato prossimo", "ho visto|hai visto|ha visto|abbiamo visto|avete visto|hanno visto"))
        assertEquals(Verdict.CORRECT, VerbDrill.grade("ho veduto", VerbDrill.questionsFor(vedere, TenseSet.EVERYDAY.titles).first()))
    }
}
