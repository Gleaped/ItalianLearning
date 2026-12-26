package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ItalianNumbers
import com.gleaped.italianlearning.domain.practice.NumberDrill
import com.gleaped.italianlearning.domain.practice.NumberKind
import com.gleaped.italianlearning.domain.practice.NumberLevel
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NumbersTest {
    @Test
    fun numberWords() {
        mapOf(
            0L to "zero", 1L to "uno", 17L to "diciassette", 21L to "ventuno", 23L to "ventitré", 28L to "ventotto",
            40L to "quaranta", 99L to "novantanove", 100L to "cento", 101L to "centouno", 108L to "centotto",
            181L to "centottantuno", 333L to "trecentotrentatré", 1000L to "mille", 1001L to "milleuno",
            1987L to "millenovecentottantasette", 2026L to "duemilaventisei", 21000L to "ventunmila", 31_000_000L to "trentun milioni",
            100000L to "centomila", 1_000_000L to "un milione", 2_500_000L to "due milioni cinquecentomila",
        ).forEach { (n, w) -> assertEquals("$n", w, ItalianNumbers.words(n)) }
    }

    @Test
    fun everyGeneratedItemAcceptsItsOwnAnswer() {
        val r = Random(7)
        NumberLevel.entries.forEach { level ->
            repeat(300) {
                NumberDrill.round(level, r, 1).forEach { item ->
                    assertTrue("${item.spoken} / ${item.shown}", NumberDrill.check(item.shown, item))
                    assertTrue(item.spoken.isNotBlank())
                }
            }
        }
    }

    @Test
    fun recordedNumbersSayWhatTheAppWouldSay() {
        val recorded = NumberDrill.parseRecorded(File("src/main/assets/practice/numbers.txt").readText())
        assertTrue("${recorded.size}", recorded.size > 900)
        assertEquals("each is said once", recorded.size, recorded.map { it.item.spoken }.toSet().size)
        val r = Random(5)
        // Every way of saying a time that the drill can come up with.
        val times = List(40_000) { NumberDrill.item(NumberKind.TIME, NumberLevel.HARD, r) }.groupBy({ it.shown }, { it.spoken })
        recorded.forEach { (item, _) ->
            assertTrue(item.spoken, NumberDrill.check(item.shown, item))
            val said = when (item.kind) {
                NumberKind.NUMBER, NumberKind.YEAR -> listOf((if (item.kind == NumberKind.YEAR) "nel " else "") + ItalianNumbers.words(item.accepted.first().toLong()))
                NumberKind.PRICE -> item.accepted.first().split('.').let { listOf(NumberDrill.priceItem(it[0].toLong(), it[1].toInt()).spoken) }
                NumberKind.TIME -> times.getValue(item.shown)
                NumberKind.DATE -> item.shown.split('/').let { listOf(NumberDrill.dateItem(it[0].toInt(), it[1].toInt() - 1).spoken) }
                NumberKind.PHONE -> item.shown.split(' ').let { listOf(NumberDrill.phoneItem(it[0], listOf(it[1].toInt(), it[2].toInt()), it[3].toInt()).spoken) }
            }
            assertTrue("${item.shown}: ${item.spoken}", item.spoken in said)
        }
    }

    @Test
    fun aRoundUsesTheRecordings() {
        val recorded = NumberDrill.parseRecorded(File("src/main/assets/practice/numbers.txt").readText())
        val known = recorded.map { it.item.spoken }.toSet()
        val r = Random(9)
        NumberLevel.entries.forEach { level ->
            repeat(100) {
                val round = NumberDrill.round(level, r, recorded = recorded)
                assertTrue(round.all { it.spoken in known && it.kind in level.kinds })
                assertEquals(round.size, round.toSet().size)
            }
        }
    }

    @Test
    fun typedForms() {
        val r = Random(3)
        val price = generateSequence { NumberDrill.item(NumberKind.PRICE, NumberLevel.EASY, r) }.first { it.shown.endsWith(",50 €") }
        val euros = price.shown.substringBefore(',')
        assertTrue(NumberDrill.check("$euros.50", price))
        assertTrue(NumberDrill.check("$euros,5", price))
        assertTrue(NumberDrill.check("€ $euros,50", price))
        assertFalse(NumberDrill.check("$euros,15", price))
        val time = generateSequence { NumberDrill.item(NumberKind.TIME, NumberLevel.EASY, r) }.first { it.spoken.endsWith("meno un quarto") && !it.spoken.contains("una") && !it.spoken.contains("mezzogiorno") && !it.spoken.contains("dodici") }
        val h = time.shown.substringBefore(':').toInt()
        assertTrue(NumberDrill.check("$h.45", time))
        assertTrue(NumberDrill.check("${h + 12}:45", time))
        val phone = NumberDrill.item(NumberKind.PHONE, NumberLevel.HARD, r)
        assertTrue(NumberDrill.check(phone.shown.replace(" ", ""), phone))
        assertTrue(NumberDrill.check(phone.shown, phone))
    }

    @Test
    fun timesAreSaidTheItalianWay() {
        val r = Random(11)
        val items = List(400) { NumberDrill.item(NumberKind.TIME, NumberLevel.MEDIUM, r) }
        items.filter { it.shown == "2:45" }.forEach { assertEquals("le tre meno un quarto", it.spoken) }
        items.filter { it.shown == "1:30" }.forEach { assertEquals("l'una e mezza", it.spoken) }
        items.filter { it.shown == "12:50" }.forEach { assertEquals("l'una meno dieci", it.spoken) }
    }

    @Test
    fun aBigPriceMayBeWrittenWithThePointOfTheThousands() {
        val price = NumberDrill.priceItem(1200, 50)
        listOf("1.200,50", "1200,50", "1200.50", "1200,5 €").forEach { assertTrue(it, NumberDrill.check(it, price)) }
        assertTrue(NumberDrill.check("1.200", NumberDrill.priceItem(1200, 0)))
        assertTrue(NumberDrill.check("3.50", NumberDrill.priceItem(3, 50)))
    }
}
