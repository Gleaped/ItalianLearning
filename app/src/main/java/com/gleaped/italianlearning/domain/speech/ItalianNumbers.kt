package com.gleaped.italianlearning.domain.speech

/**
 * Italian number words, without accents ("ventitre"), for comparing what a recogniser heard with
 * the sentence to say: recognisers often write "ho 3 gatti" for "ho tre gatti".
 */
object ItalianNumbers {
    private val UNITS = listOf(
        "zero", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove",
        "dieci", "undici", "dodici", "tredici", "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove",
    )
    private val TENS = listOf("", "", "venti", "trenta", "quaranta", "cinquanta", "sessanta", "settanta", "ottanta", "novanta")

    /** The number written as one word, for 0 to 999 999; null for anything else. */
    fun toWords(n: Int): String? = when {
        n < 0 || n > 999_999 -> null
        n < 1000 -> below1000(n)
        else -> {
            val thousands = n / 1000
            val head = if (thousands == 1) "mille" else below1000(thousands) + "mila"
            head + (if (n % 1000 == 0) "" else below1000(n % 1000))
        }
    }

    /** [token] spelled out if it is all digits and in range; otherwise null. */
    fun spell(token: String): String? =
        if (token.isNotEmpty() && token.length <= 6 && token.all { it in '0'..'9' }) toWords(token.toInt()) else null

    private fun below100(n: Int): String {
        if (n < 20) return UNITS[n]
        val tens = TENS[n / 10]
        val unit = n % 10
        return when (unit) {
            0 -> tens
            // "venti" + "uno" = "ventuno", "trenta" + "otto" = "trentotto".
            1, 8 -> tens.dropLast(1) + UNITS[unit]
            else -> tens + UNITS[unit]
        }
    }

    private fun below1000(n: Int): String {
        if (n < 100) return below100(n)
        val hundreds = n / 100
        val head = if (hundreds == 1) "cento" else UNITS[hundreds] + "cento"
        val rest = n % 100
        return when {
            rest == 0 -> head
            // "centotto", "duecentottanta": the o of cento meets the o of otto/ottanta.
            rest == 8 || rest / 10 == 8 -> head.dropLast(1) + below100(rest)
            else -> head + below100(rest)
        }
    }

    private val DIGITS = Regex("""(?<![\p{L}\p{N}.,:])\d{1,6}(?![\p{L}\p{N}]|[.,:]\d)""")
    private val STANDALONE_ONE = Regex("""(?<![\p{L}\p{N}.,:])1(?![\p{L}\p{N}]|[.,:]\d)""")

    /**
     * [text] with whole numbers spelled out, as a learner's answer is written ("ho 3 gatti" becomes
     * "ho tre gatti"). A lone "1" could be un, una or uno, so each is offered, and so is
     * each way of telling a time ("7:30"). Numbers inside words are left alone. Returns just [text]
     * when it has no number.
     */
    fun spellOut(text: String): List<String> {
        if (text.none { it in '0'..'9' }) return listOf(text)
        return FiguresHeard.readings(text).flatMap(::spellWhole).distinct()
    }

    private fun spellWhole(text: String): List<String> {
        val others = DIGITS.replace(text) { m -> if (m.value == "1") m.value else spell(m.value) ?: m.value }
        if (!STANDALONE_ONE.containsMatchIn(others)) return listOf(others)
        return listOf("uno", "un", "una").map { one -> STANDALONE_ONE.replace(others, one) }
    }
}
