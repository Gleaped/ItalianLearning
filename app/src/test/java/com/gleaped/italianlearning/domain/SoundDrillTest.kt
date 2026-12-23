package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.SoundContrast
import com.gleaped.italianlearning.domain.practice.SoundDrill
import com.gleaped.italianlearning.domain.practice.SoundScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class SoundDrillTest {
    private val contrasts = listOf(
        SoundContrast("n-nn", "n / nn", pairs = listOf(listOf("nono", "nonno"), listOf("pena", "penna"))),
        SoundContrast("t-tt", "t / tt", pairs = listOf(listOf("sete", "sette"), listOf("fato", "fatto"))),
    )

    @Test
    fun roundVariesWordsAndTalkers() {
        val round = SoundDrill.round(contrasts, emptyMap(), Random(3))
        assertEquals(SoundDrill.ROUND, round.size)
        assertTrue(round.map { it.talker }.toSet().size >= 3)
        assertTrue(round.zipWithNext().none { (a, b) -> a.word == b.word })
        round.forEach { assertTrue(it.word in it.options) }
    }

    @Test
    fun weakContrastsComeUpMore() {
        val scores = mapOf("n-nn" to SoundScore(2, 20), "t-tt" to SoundScore(20, 20))
        val round = SoundDrill.round(contrasts, scores, Random(7), size = 400)
        assertTrue(round.count { it.contrastId == "n-nn" } > round.count { it.contrastId == "t-tt" } * 2)
        assertTrue(SoundDrill.round(contrasts, scores, Random(1), focus = "t-tt").all { it.contrastId == "t-tt" })
    }

    @Test
    fun aMelodyPairNeedsATalkerWhoSaysItRight() {
        val pairs = listOf(listOf("Parte domani.", "Parte domani?"), listOf("Hai finito.", "Hai finito?"))
        val measured = SoundContrast("domanda", "Frase o domanda", pairs = pairs, talkers = listOf("bd", ""))
        val round = SoundDrill.round(listOf(measured), emptyMap(), Random(5), size = 60)
        assertTrue(round.all { it.options == pairs[0] })
        assertEquals(setOf(1, 3), round.map { it.talker }.toSet())
        assertTrue(SoundDrill.round(listOf(measured.copy(talkers = listOf("", ""))), emptyMap(), Random(5)).isEmpty())
    }

    @Test
    fun scoresRoundTrip() {
        var s = SoundDrill.record(emptyMap(), "n-nn", true)
        s = SoundDrill.record(s, "n-nn", false)
        s = SoundDrill.record(s, "gli-l", true)
        assertEquals(s, SoundDrill.parseScores(SoundDrill.serializeScores(s)))
        assertEquals(SoundScore(1, 2), s["n-nn"])
        assertEquals(null, s["n-nn"]!!.percent)
    }

    @Test
    fun bundledPairsParse() {
        val file = listOf(File("src/main/assets/sounds/pairs.json"), File("app/src/main/assets/sounds/pairs.json")).first { it.exists() }
        val all = SoundDrill.parse(file.readText())
        assertTrue(all.size >= 10)
        all.forEach { c -> assertTrue(c.id, c.pairs.all { it.size == 2 && it[0] != it[1] }) }
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }
}
