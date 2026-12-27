package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.SpokenAnswer
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.speech.ItalianNumbers
import com.gleaped.italianlearning.domain.speech.SpokenWords
import com.gleaped.italianlearning.domain.speech.WhisperTuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenNumbersTest {
    @Test
    fun numbersAreSpelledTheItalianWay() {
        val cases = mapOf(
            0 to "zero", 3 to "tre", 17 to "diciassette", 21 to "ventuno", 23 to "ventitre", 28 to "ventotto",
            40 to "quaranta", 99 to "novantanove", 100 to "cento", 108 to "centotto", 180 to "centottanta",
            101 to "centouno", 250 to "duecentocinquanta", 1000 to "mille", 1999 to "millenovecentonovantanove",
            2024 to "duemilaventiquattro", 21000 to "ventunomila",
        )
        cases.forEach { (n, words) -> assertEquals("$n", words, ItalianNumbers.toWords(n)) }
    }

    @Test
    fun digitsCountAsTheWordsOfTheSentence() {
        assertTrue(SpokenWords.allHeard(SpokenWords.mark("ho 3 gatti", "Ho tre gatti.")))
        assertTrue(SpokenWords.allHeard(SpokenWords.mark("ho 23 anni", "Ho ventitré anni.")))
        assertTrue(SpokenWords.allHeard(SpokenWords.mark("ho 1 fratello", "Ho un fratello.")))
        assertTrue(SpokenWords.allHeard(SpokenWords.mark("1 caffè e 2 cornetti", "Una caffè e due cornetti")))
        // A wrong number is still wrong.
        assertFalse(SpokenWords.allHeard(SpokenWords.mark("ho 4 gatti", "Ho tre gatti.")))
        // "1" stands for one word only.
        assertEquals(listOf(true, true, false), SpokenWords.mark("un 1", "un uno una").map { it.heard }.let { listOf(it[0], it[1], it[2]) })
    }

    @Test
    fun aSpokenAnswerWithDigitsIsGradedLikeTyping() {
        val accepted = listOf("Ho tre fratelli.")
        val picked = SpokenAnswer.pick(listOf("ho 3 fratelli"), accepted)!!
        assertEquals(Verdict.CORRECT, Grader.gradeTyped(picked, accepted).verdict)
        val one = SpokenAnswer.pick(listOf("vorrei 1 caffè"), listOf("Vorrei un caffè."))!!
        assertEquals("vorrei un caffè", one)
        // A time is read in each way it is said, and a wrong answer is shown as heard.
        assertEquals(listOf("alle otto e trenta", "alle otto e mezza"), ItalianNumbers.spellOut("alle 8:30"))
        assertEquals("ho 4 fratelli", SpokenAnswer.pick(listOf("ho 4 fratelli"), accepted))
    }

    @Test
    fun theEncoderWindowFollowsTheLengthOfTheAnswer() {
        assertEquals(512, WhisperTuning.audioCtx(16_000 * 3)) // 3 s answer: a third of the full window
        assertEquals(704, WhisperTuning.audioCtx(16_000 * 11)) // 11 s: 550 frames + margin
        assertEquals(0, WhisperTuning.audioCtx(16_000 * 29)) // close to 30 s: the full window
    }

    @Test
    fun onlyTheBigCoresRunWhisper() {
        val realme7 = listOf(2_000_000L, 2_000_000, 2_000_000, 2_000_000, 2_000_000, 2_000_000, 2_050_000, 2_050_000)
        assertEquals(2, WhisperTuning.threads(realme7, 8))
        assertEquals(4, WhisperTuning.threads(listOf(1_800_000L, 1_800_000, 1_800_000, 1_800_000, 2_400_000, 2_400_000, 2_400_000, 3_000_000), 8))
        assertEquals(4, WhisperTuning.threads(emptyList(), 8))
        assertEquals(4, WhisperTuning.threads(List(4) { 1_400_000L }, 4))
    }

    @Test
    fun theCpuMustHaveDotProductAndHalfPrecision() {
        val a76 = "processor\t: 0\nFeatures\t: fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics fphp asimdhp cpuid asimdrdm lrcpc dcpop asimddp\n" +
            "processor\t: 7\nFeatures\t: fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics fphp asimdhp cpuid asimdrdm lrcpc dcpop asimddp\n"
        assertTrue(WhisperTuning.cpuSupported(a76))
        val a53 = "processor\t: 0\nFeatures\t: fp asimd evtstrm aes pmull sha1 sha2 crc32 cpuid\n"
        assertFalse(WhisperTuning.cpuSupported(a53))
        assertFalse(WhisperTuning.cpuSupported(""))
    }

    @Test
    fun listeningEndsOnlyOnceTheWholeSentenceIsIn() {
        assertTrue(SpokenWords.coversAll("vorrei un caffè per favore", "Vorrei un caffè, per favore."))
        assertFalse(SpokenWords.coversAll("vorrei un caffè", "Vorrei un caffè, per favore."))
        assertTrue(SpokenWords.coversAll("ho 3 gatti", "Ho tre gatti."))
        assertFalse(SpokenWords.coversAll("", "Ciao"))
        assertFalse(SpokenWords.coversAll("ciao", ""))
    }
}
