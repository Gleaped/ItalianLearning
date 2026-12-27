package com.gleaped.italianlearning.domain.practice

import kotlin.random.Random

/** Italian number words, written the way they are said (ventitré, centottanta, duemilaventisei). */
object ItalianNumbers {
    private val UNITS = listOf(
        "zero", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove",
        "dieci", "undici", "dodici", "tredici", "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove",
    )
    private val TENS = listOf("", "", "venti", "trenta", "quaranta", "cinquanta", "sessanta", "settanta", "ottanta", "novanta")

    fun words(n: Long): String {
        require(n >= 0) { "negative" }
        if (n == 0L) return "zero"
        val millions = n / 1_000_000
        val rest = n % 1_000_000
        val parts = mutableListOf<String>()
        if (millions > 0) parts += if (millions == 1L) "un milione" else "${apocope(upTo999k(millions))} milioni"
        if (rest > 0) parts += upTo999k(rest)
        // Millions are a separate word: "un milione duecentomila".
        return parts.joinToString(" ")
    }

    private fun upTo999k(n: Long): String {
        val thousands = n / 1000
        val rest = (n % 1000).toInt()
        val head = when {
            thousands == 0L -> ""
            thousands == 1L -> "mille"
            else -> apocope(upTo999(thousands.toInt())) + "mila"
        }
        return head + if (rest > 0) upTo999(rest) else ""
    }

    /** ventuno + mila is ventunmila, trentuno milioni is trentun milioni. */
    private fun apocope(words: String): String =
        if (words.length > 3 && words.endsWith("uno") && words != "uno" && !words.endsWith("centouno")) words.dropLast(1) else words

    private fun upTo999(n: Int): String {
        val hundreds = n / 100
        val rest = n % 100
        val head = when (hundreds) {
            0 -> ""
            1 -> "cento"
            else -> UNITS[hundreds] + "cento"
        }
        if (rest == 0) return head
        val tail = upTo99(rest)
        // cento + otto / ottanta drop the o: centotto, centottanta.
        return if (head.isNotEmpty() && tail.startsWith("ott")) head.dropLast(1) + tail else head + tail
    }

    private fun upTo99(n: Int): String {
        if (n < 20) return UNITS[n]
        val ten = TENS[n / 10]
        return when (val unit = n % 10) {
            0 -> ten
            1, 8 -> ten.dropLast(1) + UNITS[unit]
            3 -> ten + "tré"
            else -> ten + UNITS[unit]
        }
    }
}

/** What the drill reads out. */
enum class NumberKind(val label: String, val hint: String) {
    NUMBER("Numeri", "Type the digits: 47"),
    PRICE("Prezzi", "Type the price: 3,50"),
    TIME("Orari", "Type the time: 15.45 or 3.45"),
    DATE("Date", "Type day and month: 21.3"),
    YEAR("Anni", "Type the year: 1987"),
    PHONE("Telefono", "Type the digits: 347 22 58 913"),
}

enum class NumberLevel(val label: String, val description: String, val kinds: List<NumberKind>) {
    EASY("Facile", "Numbers to 100, prices, the hour", listOf(NumberKind.NUMBER, NumberKind.PRICE, NumberKind.TIME)),
    MEDIUM("Medio", "Numbers to 2000, prices, times, dates", listOf(NumberKind.NUMBER, NumberKind.PRICE, NumberKind.TIME, NumberKind.DATE)),
    HARD("Difficile", "Big numbers, years, phone numbers, at full speed", NumberKind.entries),
}

/** An item that has a recording, and the levels it belongs to. */
data class RecordedNumber(val item: NumberItem, val levels: Set<NumberLevel>)

/** One item: what is said, and the answers accepted (compared after [NumberDrill.clean]). */
data class NumberItem(val kind: NumberKind, val spoken: String, val shown: String, val accepted: Set<String>)

/**
 * "Numeri al volo": numbers, prices, times, dates, years and phone numbers read out in Italian,
 * typed as digits. Numbers in running speech are one of the hardest things to catch; this
 * drill never runs out of them.
 */
object NumberDrill {
    const val ROUND = 10

    private val MONTHS = listOf(
        "gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno",
        "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre",
    )
    private val DAYS_IN = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    /** Fewer recorded items of a kind than this, and the round makes its own up. */
    private const val ENOUGH = 20

    /**
     * [size] items of the level. [recorded] holds the ones that have a recording: a kind with enough of them
     * is drawn from there, without repeating one in the round.
     */
    fun round(
        level: NumberLevel,
        random: Random = Random.Default,
        size: Int = ROUND,
        recorded: List<RecordedNumber> = emptyList(),
    ): List<NumberItem> {
        val pools = recorded.filter { level in it.levels }.groupBy({ it.item.kind }, { it.item })
            .filterValues { it.size >= ENOUGH }
            .mapValues { ArrayDeque(it.value.shuffled(random)) }
        return List(size) { i ->
            val kind = level.kinds[(i + random.nextInt(level.kinds.size)) % level.kinds.size]
            pools[kind]?.removeFirstOrNull() ?: item(kind, level, random)
        }
    }

    /** Reads assets/practice/numbers.txt (written by tools/authoring/numeri.py): kind|levels|value|what is said. */
    fun parseRecorded(text: String): List<RecordedNumber> = text.lineSequence().mapNotNull { line ->
        val (kind, levels, value, said) = line.split('|').takeIf { it.size == 4 } ?: return@mapNotNull null
        val item = when (NumberKind.valueOf(kind)) {
            NumberKind.NUMBER -> numberItem(value.toLong())
            NumberKind.PRICE -> priceItem(value.substringBefore('.').toLong(), value.substringAfter('.').toInt())
            NumberKind.TIME -> timeItem(value.substringBefore(':').toInt(), value.substringAfter(':').toInt(), said)
            NumberKind.DATE -> dateItem(value.substringBefore('/').toInt(), value.substringAfter('/').toInt() - 1)
            NumberKind.YEAR -> yearItem(value.toLong())
            NumberKind.PHONE -> value.split(' ').let { p -> phoneItem(p[0], p.subList(1, 3).map { it.toInt() }, p[3].toInt()) }
        }
        RecordedNumber(item.copy(spoken = said), NumberLevel.entries.filter { it.name[0] in levels }.toSet())
    }.toList()

    fun item(kind: NumberKind, level: NumberLevel, random: Random = Random.Default): NumberItem = when (kind) {
        NumberKind.NUMBER -> number(level, random)
        NumberKind.PRICE -> price(level, random)
        NumberKind.TIME -> time(level, random)
        NumberKind.DATE -> date(random)
        NumberKind.YEAR -> year(random)
        NumberKind.PHONE -> phone(random)
    }

    private fun number(level: NumberLevel, random: Random): NumberItem {
        val n = when (level) {
            NumberLevel.EASY -> random.nextLong(0, 101)
            NumberLevel.MEDIUM -> if (random.nextBoolean()) random.nextLong(11, 100) else random.nextLong(100, 2001)
            NumberLevel.HARD -> when (random.nextInt(3)) {
                0 -> random.nextLong(1000, 100_000)
                1 -> random.nextLong(100_000, 1_000_000)
                else -> random.nextLong(1, 10) * 1_000_000 + random.nextLong(0, 1000) * 1000
            }
        }
        return numberItem(n)
    }

    internal fun numberItem(n: Long) = NumberItem(NumberKind.NUMBER, ItalianNumbers.words(n), grouped(n), setOf(n.toString()))

    private fun price(level: NumberLevel, random: Random): NumberItem {
        val euros = when (level) {
            NumberLevel.EASY -> random.nextLong(1, 21)
            NumberLevel.MEDIUM -> random.nextLong(1, 100)
            NumberLevel.HARD -> random.nextLong(1, 2000)
        }
        val cents = if (random.nextInt(4) == 0) 0 else listOf(5, 10, 20, 25, 30, 40, 50, 60, 70, 75, 80, 90, 95, 99).random(random)
        return priceItem(euros, cents)
    }

    internal fun priceItem(euros: Long, cents: Int): NumberItem {
        val euroWords = if (euros == 1L) "un euro" else "${ItalianNumbers.words(euros)} euro"
        val spoken = if (cents == 0) euroWords else "$euroWords e ${ItalianNumbers.words(cents.toLong())}"
        val shown = "%d,%02d €".format(euros, cents)
        val accepted = mutableSetOf("$euros.%02d".format(cents))
        if (cents == 0) accepted += "$euros"
        if (cents % 10 == 0 && cents != 0) accepted += "$euros.${cents / 10}"
        return NumberItem(NumberKind.PRICE, spoken, shown, accepted)
    }

    private fun time(level: NumberLevel, random: Random): NumberItem {
        // The official 24-hour way: "le diciassette e trenta".
        if (level != NumberLevel.EASY && random.nextInt(3) == 0) {
            val h = random.nextInt(13, 24)
            val m = random.nextInt(1, 12) * 5
            val spoken = "alle ${ItalianNumbers.words(h.toLong())} e ${ItalianNumbers.words(m.toLong())}"
            return timeItem(h, m, spoken)
        }
        val h = random.nextInt(1, 13)
        val minutes = if (level == NumberLevel.EASY) listOf(0, 15, 30, 45) else listOf(0, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55)
        val m = minutes.random(random)
        fun hourWords(hour: Int) = when (hour) {
            1, 13 -> "l'una"
            12 -> if (random.nextBoolean()) "mezzogiorno" else "le dodici"
            else -> "le " + ItalianNumbers.words(hour.toLong())
        }
        val spoken = when {
            m == 0 -> hourWords(h)
            m == 15 -> hourWords(h) + " e un quarto"
            m == 30 -> hourWords(h) + " e mezza"
            m == 45 -> hourWords(h % 12 + 1) + " meno un quarto"
            m > 30 -> hourWords(h % 12 + 1) + " meno " + ItalianNumbers.words((60 - m).toLong())
            else -> hourWords(h) + " e " + ItalianNumbers.words(m.toLong())
        }
        return timeItem(h, m, spoken)
    }

    internal fun timeItem(h: Int, m: Int, spoken: String): NumberItem {
        val shown = "%d:%02d".format(h, m)
        // On the twelve-hour clock both halves of the day are right.
        val accepted = if (h > 12) setOf(shown) else setOf(shown, "%d:%02d".format(h % 12 + 12, m), "%02d:%02d".format(h, m))
        return NumberItem(NumberKind.TIME, spoken, shown, accepted)
    }

    private fun date(random: Random): NumberItem {
        val month = random.nextInt(12)
        return dateItem(random.nextInt(1, DAYS_IN[month] + 1), month)
    }

    internal fun dateItem(day: Int, month: Int): NumberItem {
        val dayWords = if (day == 1) "primo" else ItalianNumbers.words(day.toLong())
        val spoken = (if (day == 8 || day == 11) "l'" else "il ") + dayWords + " " + MONTHS[month]
        val shown = "$day/${month + 1}"
        return NumberItem(NumberKind.DATE, spoken, shown, setOf(shown, "%02d/%02d".format(day, month + 1), "$day/%02d".format(month + 1)))
    }

    private fun year(random: Random): NumberItem = yearItem(random.nextLong(1800, 2041))

    internal fun yearItem(y: Long): NumberItem {
        return NumberItem(NumberKind.YEAR, "nel " + ItalianNumbers.words(y), y.toString(), setOf(y.toString()))
    }

    private fun phone(random: Random): NumberItem {
        // A mobile number, read the usual way: the prefix digit by digit, then in pairs and a triplet.
        val prefix = "3" + random.nextInt(20, 100).toString()
        val pairs = List(2) { random.nextInt(10, 100) }
        return phoneItem(prefix, pairs, random.nextInt(100, 1000))
    }

    internal fun phoneItem(prefix: String, pairs: List<Int>, last: Int): NumberItem {
        val spoken = prefix.map { ItalianNumbers.words(it.digitToInt().toLong()) }.joinToString(" ") + ", " +
            pairs.joinToString(", ") { ItalianNumbers.words(it.toLong()) } + ", " + ItalianNumbers.words(last.toLong())
        val digits = prefix + pairs.joinToString("") + last
        return NumberItem(NumberKind.PHONE, spoken, "$prefix ${pairs.joinToString(" ")} $last", setOf(digits))
    }

    private fun grouped(n: Long): String = "%,d".format(n).replace(',', '.')

    private val THOUSANDS = Regex("\\d{1,3}(\\.\\d{3})+")

    /** Normalises a typed answer: spaces and euro signs go, a decimal comma becomes a point, h and . in times become a colon. */
    fun clean(input: String, kind: NumberKind): String {
        var s = input.trim().lowercase().replace("€", "").replace("euro", "").replace(" ", "")
        when (kind) {
            NumberKind.NUMBER, NumberKind.YEAR, NumberKind.PHONE -> s = s.replace(".", "").replace(",", "").replace("'", "")
            // "1.200,50" and "1.200": the point of the thousands is not the one before the cents.
            NumberKind.PRICE -> s = (if (',' in s || THOUSANDS.matches(s)) s.replace(".", "") else s).replace(',', '.')
            NumberKind.TIME -> s = s.replace('.', ':').replace('h', ':').replace(',', ':').trimEnd(':')
            NumberKind.DATE -> s = s.replace('.', '/').replace('-', '/')
        }
        if (kind == NumberKind.TIME && !s.contains(':') && s.isNotEmpty()) s += ":00"
        return s
    }

    fun check(input: String, item: NumberItem): Boolean = clean(input, item.kind) in item.accepted
}
