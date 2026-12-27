package com.gleaped.italianlearning.domain.speech

/**
 * Recognisers write what was said in figures: "alle 7:30" for "alle sette e mezza", "3,50 €" for
 * "tre euro e cinquanta", "1.200" for "milleduecento". Here they are read out again, in every way
 * they may have been said. Whole numbers are left as digits. Pure Kotlin.
 */
object FiguresHeard {
    private val CLOCK = Regex("""(?<![\d.,:])([01]?\d|2[0-3])[:.]([0-5]\d)(?![\d]|[.,:]\d)""")
    private val PRICE = Regex("""(?<![\d.,])(\d{1,6}),(\d{2})\s*(?:€|euro\b)|€\s*(\d{1,6}),(\d{2})(?!\d)""")
    private val THOUSANDS = Regex("""(?<![\d.,])(\d{1,3})\.(\d{3})(?![\d]|[.,]\d)""")

    /** [text] as it may have been said; [text] itself, with prices and thousands read, comes first. */
    fun readings(text: String): List<String> {
        if (text.none { it in '0'..'9' }) return listOf(text)
        val plain = THOUSANDS.replace(
            PRICE.replace(text) { m ->
                val (a, b, c, d) = m.destructured
                val cents = (b + d).trimStart('0')
                (a + c) + " euro" + if (cents.isEmpty()) "" else " e $cents"
            },
        ) { m -> m.groupValues[1] + m.groupValues[2] }
        if (!CLOCK.containsMatchIn(plain)) return listOf(plain)
        // One way of telling the time for the whole sentence: people do not mix them.
        return Way.entries.map { way ->
            CLOCK.replace(plain) { m -> say(m.groupValues[1].toInt(), m.groupValues[2].toInt(), way) }
        }.distinct()
    }

    /** [text] with its times as people mostly say them: "8:30" and "20:30" are "8 e mezza", "12:15" is "mezzogiorno e un quarto". */
    fun everyday(text: String): String = CLOCK.replace(text) { m ->
        val h = m.groupValues[1].toInt()
        val minutes = m.groupValues[2].toInt()
        when {
            minutes == 0 -> "$h"
            h == 12 -> say(h, minutes, Way.EVERYDAY).replaceFirst("12", "mezzogiorno")
            // The station's "16:20" keeps its sixteen; nobody says "sixteen and a half".
            minutes % 15 == 0 -> say(h, minutes, Way.EVERYDAY_12)
            else -> say(h, minutes, Way.NUMBERS)
        }
    }

    /** By the numbers, in quarters and halves, and counted back from the next hour; the evening on either clock. */
    private enum class Way(val everyday: Boolean, val back: Boolean, val twelve: Boolean) {
        NUMBERS(false, false, false), EVERYDAY(true, false, false), BACK(true, true, false),
        NUMBERS_12(false, false, true), EVERYDAY_12(true, false, true), BACK_12(true, true, true),
    }

    private fun say(h: Int, m: Int, way: Way): String {
        val back = way.back && m > 30
        val next = if (back) h + 1 else h
        val hour = when {
            way.twelve && next > 12 -> next - 12
            else -> next
        }
        val minutes = if (back) 60 - m else m
        val rest = when {
            minutes == 0 -> ""
            way.everyday && minutes == 15 -> if (back) " meno un quarto" else " e un quarto"
            way.everyday && minutes == 30 -> " e mezza"
            way.everyday && minutes == 45 -> " e tre quarti"
            else -> (if (back) " meno " else " e ") + minutes
        }
        return (if (hour == 1) "una" else "$hour") + rest
    }
}
