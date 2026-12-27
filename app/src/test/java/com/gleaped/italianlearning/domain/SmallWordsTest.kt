package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.SmallGap
import com.gleaped.italianlearning.domain.practice.SmallVerdict
import com.gleaped.italianlearning.domain.practice.SmallWords
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.srs.CoreWord
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class SmallWordsTest {
    private val file = File("src/main/assets/practice/piccole.txt").readText()
    private val written = SmallWords.parse(file)
    private val core = SmallWords.gaps(Json { ignoreUnknownKeys = true }.decodeFromString<List<CoreWord>>(File("src/main/assets/practice/core_words.json").readText()))

    private fun gap(marked: String) = SmallWords.parse("B1 | $marked").single()

    @Test
    fun everySentenceIsReadWhole() {
        val lines = file.lines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(lines.size, written.size)
        for ((line, g) in lines.zip(written)) {
            assertEquals(line, 1, line.count { it == '[' })
            assertEquals(line.substringAfter("| "), "${g.before}[${g.answer}]${g.after}")
            assertTrue(line, g.level in StartLevel.LEVEL_ORDER)
            // One person says it, so the recording is one file.
            assertEquals(line, 1, SpeakableText.quickTurns(g.text).size)
        }
        assertEquals(written.size, written.map { it.id }.distinct().size)
        for (l in StartLevel.LEVEL_ORDER.take(5)) assertTrue(l, written.count { it.level == l } >= 12)
    }

    @Test
    fun theCoreWordsGiveSentencesForEveryLevel() {
        for (l in listOf("A1", "A2", "B1", "B2", "C1")) assertTrue(l, core.count { it.level == l } >= 100)
        assertEquals(core.size, core.map { it.id }.distinct().size)
        for (g in core) {
            assertTrue(g.text, g.answer.isNotBlank() && g.before.isNotBlank())
            // A gap never begins or ends inside what is said in one breath.
            assertTrue(g.text, g.before.last() == ' ')
            assertEquals(g.text, SmallVerdict.RIGHT, SmallWords.judge(g.answer, g))
        }
    }

    @Test
    fun theHardestStretchIsChosen() {
        fun at(text: String, longest: Int) = SmallWords.stretch(text, longest)?.let { text.substring(it) }
        assertEquals("me ne", at("Tranquillo, me ne occupo io.", 4))
        assertEquals("con i", at("Dormo sempre con i piedi scoperti.", 4))
        assertEquals("a", at("Torniamo spesso a piedi.", 1))
        assertNull(at("Mangiamo volentieri insieme stasera.", 4))
    }

    @Test
    fun whatSoundsTheSameWasHeard() {
        val l = gap("[L'ho] visto ieri.")
        assertEquals(SmallVerdict.RIGHT, SmallWords.judge(" l’ho ", l))
        assertEquals(SmallVerdict.RIGHT, SmallWords.judge("L' ho", l))
        assertEquals(SmallVerdict.SAME_SOUND, SmallWords.judge("lo", l))
        assertEquals(SmallVerdict.WRONG, SmallWords.judge("la", l))
        assertEquals(SmallVerdict.WRONG, SmallWords.judge("", l))
        val c = gap("[C'è un] bar?")
        assertEquals(SmallVerdict.SAME_SOUND, SmallWords.judge("ce un", c))
        // The h of che is not silent.
        assertEquals(SmallVerdict.WRONG, SmallWords.judge("ce ne", gap("[Che ne] dici?")))
        // A long consonant is another word.
        assertEquals(SmallVerdict.WRONG, SmallWords.judge("dela", gap("Parlo [della] casa.")))
    }

    @Test
    fun getsQuickerAsTheEarFollows() {
        var l = LiveLadder()
        repeat(SmallWords.STEP_UP) { l = SmallWords.next(l, right = true, hearings = 1) }
        assertEquals(LiveLadder(2), l)
        assertEquals(l, SmallWords.next(l, right = true, hearings = 3))
        assertEquals(LiveLadder(1), SmallWords.next(l, right = false, hearings = 1))
        repeat(100) { l = SmallWords.next(l, right = true, hearings = 1) }
        assertEquals(SmallWords.SPEEDS.size, l.stage)
    }

    @Test
    fun aRoundMixesBothSourcesAndBringsBackMisses() {
        for (level in listOf("A1", "A2", "B1", "B2", "C1")) {
            val round = SmallWords.round(written, core, level, emptyMap(), 100, Random(3))
            assertEquals(SmallWords.ROUND, round.size)
            assertEquals(level, SmallWords.ROUND / 2, round.count { it in written })
        }
        val missed = written.first { it.level == "A1" }
        val states = mapOf(missed.id to DrillMemory.answer(null, false, 100))
        assertTrue(missed in SmallWords.round(written, core, "C1", states, 101, Random(3)))
        // With everything written known, the core words fill the round.
        val known = written.associate { it.id to ItemMemory(5, 900, 0) }
        val later = SmallWords.round(written, core, "B1", known, 101, Random(3))
        assertEquals(SmallWords.ROUND, later.size)
        assertTrue(later.none { it in written })
    }

    @Test
    fun realPeopleSpeakInARoundFromB1() {
        val real = SmallWords.parse(File("src/main/assets/practice/voci.txt").readText())
        for (g in real) assertTrue("${g.clip}", File("src/main/assets/voices/real/${g.clip}.ogg").length() > 1000)
        assertEquals(real.size, real.map { it.clip }.distinct().size)
        // As many women as men.
        assertEquals(real.count { it.clip!!.startsWith("w") }, real.count { it.clip!!.startsWith("m") })
        for (level in listOf("B1", "B2", "C1")) {
            val clips = SmallWords.round(written, core, level, emptyMap(), 100, Random(3), real).mapNotNull { it.clip }
            assertEquals(level, SmallWords.REAL, clips.size)
            assertEquals(level, 2, clips.map { it.first() }.distinct().size)
        }
        assertTrue(SmallWords.round(written, core, "A2", emptyMap(), 100, Random(3), real).none { it.clip != null })
        // The drill's own sentences and the core words' name no clip.
        assertTrue((written + core).none { it.clip != null })
    }

    @Test
    fun explainsWhatHides() {
        assertNotNull(SmallWords.note(gap("[Gliel'ho] detto.")))
        assertTrue(SmallWords.note(gap("[Non ce n'è] più."))!!.contains("become me, te, ce"))
        assertNull(SmallWords.note(SmallGap("x", "A1", "Prendo un caffè.", 7..8)))
        // Nearly every sentence of the drill's own hides something the learner can be told.
        val silent = written.filter { it.level != "A1" && SmallWords.note(it) == null }
        assertTrue("$silent", silent.size < written.size / 10)
    }
}
