package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.PrepMode
import com.gleaped.italianlearning.domain.practice.PrepositionDrill
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrepositionsTest {
    private val gaps = PrepositionDrill.parse(File("src/main/assets/practice/prepositions.json").readText())

    @Test
    fun bankIsWellFormed() {
        assertTrue(gaps.size >= 100)
        assertEquals(gaps.size, gaps.map { it.id }.toSet().size)
        gaps.forEach { g ->
            assertEquals(g.s, g.s.split("___").size - 1, g.blanks.size)
            assertTrue(g.s, g.blanks.all { it.isNotEmpty() } && g.why.isNotBlank())
        }
    }

    @Test
    fun joinedForms() {
        assertEquals("degli studenti", PrepositionDrill.joined("di", "gli studenti"))
        assertEquals("sull'albero", PrepositionDrill.joined("su", "l'albero"))
        assertEquals("nello zaino", PrepositionDrill.joined("in", "lo zaino"))
        assertEquals("ai ragazzi", PrepositionDrill.joined("a", "i ragazzi"))
        assertEquals("dalle chiavi", PrepositionDrill.joined("da", "le chiavi"))
    }

    @Test
    fun modelsAndChecks() {
        val q = PrepositionDrill.gapQuestion(gaps.first { it.s == "Ci vediamo ___ una." })
        assertEquals("Ci vediamo all'una.", q.model)
        assertEquals(listOf(true), PrepositionDrill.check(listOf("all'"), q))
        assertEquals(listOf(true), PrepositionDrill.check(listOf("all’"), q))
        val two = PrepositionDrill.gapQuestion(gaps.first { it.s.startsWith("Il negozio") })
        assertEquals(listOf(true, false), PrepositionDrill.check(listOf("Dalle", "a"), two))
        val alt = PrepositionDrill.gapQuestion(gaps.first { it.s.startsWith("Ti aspetto") })
        assertEquals(listOf(true), PrepositionDrill.check(listOf("alla"), alt))
    }

    @Test
    fun aBeginnerGetsTheEasyOnesFirst() {
        val level = gaps.associate { it.id to it.level }
        val a1 = PrepositionDrill.round(gaps, PrepMode.USE, Random(4), maxLevel = "A1")
        assertTrue(a1.all { level[it.id] == "A1" })
        assertTrue(gaps.count { it.level == "B2" } >= 14)
        assertEquals("Mi sono accorto dell'errore troppo tardi.", PrepositionDrill.gapQuestion(gaps.first { it.s.startsWith("Mi sono accorto") }).model)
    }

    @Test
    fun roundsHaveTheRightMix() {
        PrepMode.entries.forEach { mode ->
            val round = PrepositionDrill.round(gaps, mode, Random(3))
            assertEquals(PrepositionDrill.ROUND, round.size)
            round.forEach { q -> assertTrue(PrepositionDrill.check(q.blanks.map { it.first() }, q).all { it }) }
        }
        assertEquals(10, PrepositionDrill.round(gaps, PrepMode.JOIN, Random(1)).count { it.sentence.contains(" + ") })
        assertEquals(0, PrepositionDrill.round(gaps, PrepMode.USE, Random(1)).count { it.sentence.contains(" + ") })
    }

    @Test
    fun theJoinedFormAloneIsEnough() {
        val q = PrepositionDrill.joinQuestion(Random(2))
        assertEquals(2, q.blanks[0].size)
        q.blanks[0].forEach { assertTrue(it, PrepositionDrill.check(listOf(it), q)[0]) }
    }
}
