package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.Trap
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.TrapKind
import com.gleaped.italianlearning.domain.practice.TrapMode
import com.gleaped.italianlearning.domain.practice.TrapState
import com.gleaped.italianlearning.domain.practice.Traps
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrapsTest {
    private val bank = Traps.parse(File("src/main/assets/traps/traps.json").readText())

    @Test
    fun bankIsWellFormed() {
        assertTrue(bank.size >= 100)
        assertEquals(bank.size, bank.map { it.id }.toSet().size)
        bank.forEach { t ->
            assertTrue(t.id, TrapKind.entries.any { it.name == t.kind })
            assertTrue(t.id, t.wrong.isNotEmpty() && t.right !in t.wrong)
            assertTrue(t.id, t.en.isNotBlank() && t.why.isNotBlank())
        }
    }

    @Test
    fun firstRoundIsNewEasyChoices() {
        val round = Traps.round(bank, emptyMap(), today = 100, random = Random(1))
        assertEquals(Traps.ROUND, round.size)
        assertTrue(round.all { it.mode == TrapMode.CHOOSE && it.options.size == 2 && it.trap.right in it.options })
        assertTrue(round.all { it.trap.level == "A1" })
    }

    @Test
    fun dueTrapsComeFirstAndLaterOnesWait() {
        val a = bank[0].id
        val b = bank[1].id
        val states = mapOf(a to TrapState(0, 100, 1), b to TrapState(3, 200, 0))
        val round = Traps.round(bank, states, today = 100, random = Random(2)).map { it.trap.id }
        assertTrue(a in round)
        assertTrue(b !in round)
    }

    @Test
    fun avoidedTwiceIsWrittenAndAMissStartsOver() {
        var s = Traps.answer(null, true, 10)
        assertEquals(1, s.box)
        assertEquals(11, s.due)
        s = Traps.answer(s, true, 11)
        assertEquals(TrapMode.WRITE, Traps.question(bank[0], s).mode)
        s = Traps.answer(s, false, 14)
        assertEquals(TrapState(0, 14, 1), s)
    }

    @Test
    fun writtenAnswers() {
        val t = bank.first { it.id == "c-anni" }
        assertEquals(Verdict.CORRECT, Traps.gradeWritten("ho trent'anni", t))
        assertEquals(Verdict.WRONG, Traps.gradeWritten("Sono trent'anni", t))
        assertNull(Traps.gradeWritten("Ho 30 anni", t))
    }

    @Test
    fun storeRoundTrips() {
        val states = mapOf("x" to TrapState(2, 55, 1), "y" to TrapState(0, 50, 3))
        assertEquals(states, Traps.deserialize(Traps.serialize(states)))
        assertEquals(emptyMap<String, TrapState>(), Traps.deserialize("junk\nline"))
    }

    @Test
    fun newTrapsStartAtTheLearnersLevel() {
        val bank = listOf("A1", "A2", "B1", "B2", "C1").flatMap { l -> (1..4).map { Trap(id = "$l$it", kind = "SAYING", level = l, en = "e", right = "r$l$it", wrong = listOf("w"), why = "y") } }
        val levels = Traps.round(bank, emptyMap(), today = 100, size = 8, random = Random(3), level = "C1").map { it.trap.level }
        assertEquals(setOf("C1", "B2"), levels.toSet())
        assertEquals(setOf("A1", "A2"), Traps.round(bank, emptyMap(), today = 100, size = 8, random = Random(3), level = "A2").map { it.trap.level }.toSet())
    }

    @Test
    fun anotherEverydayWordIsRightButNeverTheTrap() {
        bank.forEach { t ->
            assertEquals(t.id, Verdict.CORRECT, Traps.gradeWritten(t.right, t))
            t.wrong.forEach { w -> assertTrue("${t.id}: $w", Traps.gradeWritten(w, t) != Verdict.CORRECT) }
        }
        val trap = Trap(id = "x", kind = "SAYING", level = "A1", en = "I'm cold now.", right = "Adesso ho freddo.", wrong = listOf("Adesso sono freddo."), why = "y")
        assertEquals(Verdict.CORRECT, Traps.gradeWritten("Io ora ho freddo", trap) ?: Traps.gradeWritten("Ora ho freddo", trap))
        assertEquals(Verdict.WRONG, Traps.gradeWritten("Adesso sono freddo", trap))
    }
}
