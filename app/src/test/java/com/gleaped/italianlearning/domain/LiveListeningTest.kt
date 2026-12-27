package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.LiveSound
import com.gleaped.italianlearning.domain.speech.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class LiveListeningTest {
    private val text = File("src/main/assets/practice/dalvivo.txt").readText()
    private val pieces = LiveListening.parse(text)

    @Test
    fun everyPieceIsReadWhole() {
        assertEquals(text.lines().count { it.startsWith("@") }, pieces.size)
        assertEquals(text.lines().count { Regex("[a-f]:.*").matches(it) }, pieces.sumOf { it.turns.size })
        assertEquals(pieces.size, pieces.map { it.id }.distinct().size)
        for (p in pieces) {
            assertTrue(p.id, p.id.startsWith(p.level.lowercase()) && p.level in StartLevel.LEVEL_ORDER)
            assertTrue(p.id, p.turns.isNotEmpty() && p.question.endsWith("?") && p.right.isNotBlank() && p.note.isNotBlank())
            assertTrue(p.id, p.wrong.size in 2..3 && (p.wrong + p.right).distinct().size == p.wrong.size + 1)
            assertTrue("${p.id}: nothing marked", p.turns.any { it.marked.isNotEmpty() })
            assertTrue(p.id, p.turns.none { '*' in it.text } && '*' !in p.note)
        }
        assertEquals(StartLevel.LEVEL_ORDER.toSet(), pieces.map { it.level }.toSet())
        // The quiet room belongs to the radio play.
        assertEquals(Place.entries.toSet() - Place.HOME, pieces.map { it.place }.toSet())
    }

    @Test
    fun womenAndMenSpeakAboutEqually() {
        val (men, women) = pieces.flatMap { it.turns }.partition { it.voice in LiveListening.MEN }
        assertTrue("${women.size} lines by women, ${men.size} by men", abs(women.size - men.size) <= pieces.size / 10)
        val (menFirst, womenFirst) = pieces.map { it.turns.first() }.partition { it.voice in LiveListening.MEN }
        assertTrue("${womenFirst.size} begun by women, ${menFirst.size} by men", abs(womenFirst.size - menFirst.size) <= pieces.size / 6)
    }

    @Test
    fun theRightAnswerIsNotTheLongestOne() {
        val longest = pieces.count { p -> p.wrong.all { it.length < p.right.length } }
        assertTrue("$longest of ${pieces.size}", longest <= pieces.size / 2)
    }

    @Test
    fun marksPointAtTheirWords() {
        val piece = LiveListening.parse("@ x | B1 | bar | T\nb: Ragazzi, *c'ho una fame*!\n? Che cosa?\n= sì\n- no\n- boh\n! *C'ho* is ho.").single()
        val turn = piece.turns.single()
        assertEquals("Ragazzi, c'ho una fame!", turn.text)
        assertEquals("c'ho una fame", turn.text.substring(turn.marked.single()))
        assertEquals("«C'ho» is ho.", piece.note)
    }

    @Test
    fun theLadderGoesUpWithTheEar() {
        var l = LiveLadder()
        repeat(LiveListening.STEP_UP) { l = LiveListening.next(l, right = true, hearings = 1) }
        assertEquals(LiveLadder(2), l)
        assertEquals("a second hearing changes nothing", l, LiveListening.next(l, right = true, hearings = 2))
        assertEquals(LiveLadder(1), LiveListening.next(l, right = false, hearings = 1))
        repeat(50) { l = LiveListening.next(l, right = true, hearings = 1) }
        assertEquals(LiveListening.STAGES.size, l.stage)
        assertEquals(l, LiveLadder.decode(l.encode()))
        assertEquals(LiveLadder(), LiveLadder.decode("nonsense"))
        LiveListening.STAGES.zipWithNext { a, b -> assertTrue(a.speed < b.speed && a.snr > b.snr && a.gapMs > b.gapMs) }
    }

    @Test
    fun roundsStayNearTheLearner() {
        for (seed in 1..20) {
            assertTrue(LiveListening.round(pieces, "A1", random = Random(seed)).all { it.level == "A1" })
            val memory = pieces.filter { it.level == "B1" }.associate { it.id to DrillMemory.answer(null, true, 100) }
            assertTrue("B1 all met: on to B2", LiveListening.round(pieces, "B1", memory, today = 100, random = Random(seed)).all { it.level == "B2" })
        }
    }

    private fun voice(seconds: Float, hertz: Float) =
        FloatArray((LiveSound.RATE * seconds).toInt()) { (0.3 * sin(2 * PI * hertz * it / LiveSound.RATE) * (0.6 + 0.4 * sin(2 * PI * 4 * it / LiveSound.RATE))).toFloat() }

    @Test
    fun everyPlaceGivesSoundThatFits() {
        val turns = listOf(voice(1f, 200f), voice(1.5f, 900f))
        for (place in Place.entries) for (stage in LiveListening.STAGES) for (crowd in listOf(emptyList(), listOf(voice(2f, 300f), voice(3f, 500f)))) {
            val x = LiveSound.mix(turns, place, stage.snr, stage.gapMs, crowd, Random(1))
            assertTrue("$place", x.none { it.isNaN() } && x.maxOf { abs(it) } in 0.05f..0.96f)
            val seconds = x.size.toFloat() / LiveSound.RATE
            assertTrue("$place ${stage.number}: $seconds", seconds in 3.2f..4.3f)
        }
    }

    @Test
    fun noiseGrowsAsAsked() {
        val turns = listOf(voice(2f, 700f))
        fun noise(snr: Float): Float {
            val x = LiveSound.mix(turns, Place.STREET, snr, 0, emptyList(), Random(3))
            // Before anybody speaks there is only the street.
            return LiveSound.level(x.copyOfRange(LiveSound.RATE / 4, LiveSound.RATE / 2))
        }
        val ratio = noise(0f) / noise(20f)
        assertTrue("$ratio", ratio in 6f..14f)
    }

    @Test
    fun aPhoneLineCutsTheLowAndTheHigh() {
        fun kept(hertz: Float) = voice(1f, hertz).let { LiveSound.level(LiveSound.band(it, 320f, 3_300f)) / LiveSound.level(it) }
        assertTrue(kept(1_000f) > 0.9f)
        assertTrue(kept(90f) < 0.1f)
        assertTrue(kept(9_000f) < 0.1f)
    }

    @Test
    fun theFileIsAWavFile() {
        val bytes = LiveSound.wav(floatArrayOf(0f, 1f, -1f))
        assertEquals("RIFF", String(bytes, 0, 4))
        assertEquals(44 + 6, bytes.size)
        assertEquals(32_767, (bytes[46].toInt() and 255) or (bytes[47].toInt() shl 8))
    }

    @Test
    fun theBackdropStaysBehindTheVoices() {
        val crowd = List(4) { k -> FloatArray(LiveSound.RATE) { sin(it * (0.05 + k * 0.01)).toFloat() * 0.3f } }
        val near = LiveSound.backdrop(Place.BAR, 3, 4f, crowd, Random(1))
        val far = LiveSound.backdrop(Place.BAR, 3, 14f, crowd, Random(1))
        assertEquals(3 * LiveSound.RATE, near.size)
        assertTrue(LiveSound.level(near) > 2 * LiveSound.level(far) && LiveSound.level(far) > 0f)
        assertTrue(near.all { abs(it) <= 1f } && near.first() == 0f)
    }
}
