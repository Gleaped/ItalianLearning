package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.ItalianNumbers
import com.gleaped.italianlearning.domain.practice.NumberDrill
import com.gleaped.italianlearning.domain.practice.NumberKind
import com.gleaped.italianlearning.domain.practice.NumberLevel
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
}
