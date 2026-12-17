package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.FormalDrill
import com.gleaped.italianlearning.domain.practice.FormalMode
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormalTest {
    private val pairs = FormalDrill.parse(File("src/main/assets/practice/lei.json").readText())

    @Test
    fun bankIsWellFormed() {
        assertTrue(pairs.size >= 60)
        assertEquals(pairs.size, pairs.map { it.id }.toSet().size)
        pairs.forEach { assertTrue(it.id, it.lei.isNotEmpty() && it.tu !in it.lei && it.why.isNotBlank()) }
    }

    @Test
    fun checksAcceptAlternativesAndCase() {
        val pair = pairs.first { it.tu == "È il tuo cappotto?" }
        val q = FormalDrill.question(pair, toLei = true)
        assertEquals(Verdict.CORRECT, FormalDrill.check("è il suo cappotto?", q).first)
        assertEquals(Verdict.CORRECT, FormalDrill.check("È il Suo cappotto", q).first)
        assertEquals(Verdict.WRONG, FormalDrill.check("È il tuo cappotto?", q).first)
        val imp = FormalDrill.question(pairs.first { it.tu == "Siediti!" }, toLei = true)
        assertEquals(Verdict.CORRECT, FormalDrill.check("Si sieda", imp).first)
        val back = FormalDrill.question(pairs.first { it.tu == "Siediti!" }, toLei = false)
        assertEquals("Si sieda!", back.prompt)
        assertEquals(Verdict.CORRECT, FormalDrill.check("siediti", back).first)
    }

    @Test
    fun roundsFollowTheMode() {
        assertTrue(FormalDrill.round(pairs, FormalMode.TO_LEI, Random(1)).all { it.toLei })
        assertTrue(FormalDrill.round(pairs, FormalMode.TO_TU, Random(1)).none { it.toLei })
        val mixed = FormalDrill.round(pairs, FormalMode.MIX, Random(4))
        assertEquals(FormalDrill.ROUND, mixed.size)
        pairs.forEach { p -> p.lei.forEach { assertEquals(it, Verdict.CORRECT, FormalDrill.check(it, FormalDrill.question(p, true)).first) } }
    }
}
