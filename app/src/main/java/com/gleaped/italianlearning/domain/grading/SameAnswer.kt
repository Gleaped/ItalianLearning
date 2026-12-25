package com.gleaped.italianlearning.domain.grading

/** How freely an answer may differ from the stored ones and still be right. */
enum class Freedom {
    /** Word for word: dictation. */
    NONE,

    /** The form is what is practised (gaps, transformations): only spellings, pronouns and the place of a time word that are equally right. */
    FORM,

    /** Any wording with the same meaning (translation into Italian): common synonyms and a moved time word too. */
    MEANING,

    /** A translation into English: contractions, British or American spelling. */
    ENGLISH,
}

/**
 * Answers that are right although nobody listed them. The course stores a few wordings per
 * question, but "io vado" is as right as "vado", "ad agosto" as "a agosto" and "I'm" as "I am".
 * Everything here is a difference that never matters for grammar; anything else stays wrong.
 * Pure Kotlin.
 */
object SameAnswer {
    /** What was different, for the note under a right answer. */
    data class Match(val note: String? = null, val accentsOff: Boolean = false)

    /** Null when [input] is not simply another way to write [answer]. */
    fun match(input: String, answer: String, freedom: Freedom): Match? {
        if (freedom == Freedom.NONE) return null
        if (freedom == Freedom.ENGLISH) return if (sameEnglish(input, answer)) Match() else null
        return same(input, answer, freedom) ?: turned(answer)?.let { same(input, it, freedom) }
    }

    private fun same(input: String, answer: String, freedom: Freedom): Match? {
        val a = italian(input, freedom)
        val b = italian(answer, freedom)
        if (a.isEmpty() || b.isEmpty()) return null
        compare(a, b)?.let { return it }
        val plainA = a.map { AnswerNormalizer.stripAccents(it) }
        val plainB = b.map { AnswerNormalizer.stripAccents(it) }
        return compare(plainA, plainB)?.copy(accentsOff = true)
    }

    // ---- Italian ----

    /** Words that open a clause which may stand first or last: "Quando arrivo, ti chiamo" and "Ti chiamo quando arrivo". */
    private val MOVABLE_CLAUSE = setOf("quando", "mentre", "se", "appena", "benché", "sebbene", "nonostante", "malgrado", "dopo", "prima", "qualora")
    private val CLAUSE_INSIDE = Regex("(?<!\\bda)(?<!\\bdi)(?<!\\bso)(?<!\\bsai)(?<!\\bsa)(?<!\\bchiesto)(?<!\\bdetto) (quando|mentre|benché|sebbene|nonostante|malgrado|dopo aver[e]?|dopo essere|prima di) ", RegexOption.IGNORE_CASE)

    /** [answer] with its two clauses the other way round; null when it is not made of two. */
    private fun turned(answer: String): String? {
        val text = answer.trim().trimEnd('.', '!', '?', '…')
        if (text.any { it in ".?!:;–—" }) return null
        val first = text.substringBefore(' ').lowercase()
        val halves = text.split(", ")
        if (first in MOVABLE_CLAUSE) return if (halves.size == 2) "${halves[1]} ${halves[0]}" else null
        val inside = CLAUSE_INSIDE.findAll(text).toList().singleOrNull() ?: return null
        return text.substring(inside.range.first + 1) + ", " + text.substring(0, inside.range.first).trimEnd(',')
    }

    private const val VOWELS = "aeiouàèéìòóù"
    private val EUPHONIC = mapOf("ad" to "a", "ed" to "e", "od" to "o")

    /** Full forms that may drop their vowel before another vowel; both spellings are read as the short one. */
    private val ELIDED = mapOf(
        "di" to "d'", "mi" to "m'", "ti" to "t'", "si" to "s'", "vi" to "v'",
        "questo" to "quest'", "questa" to "quest'",
    )
    private val ELIDED_BEFORE_E = mapOf("come" to "com'", "dove" to "dov'")

    private val SYNONYMS = mapOf("adesso" to "ora", "soltanto" to "solo", "solamente" to "solo")
    private val PLEASE = setOf("piacere", "cortesia")

    /** Time words and politeness that may open or close a sentence without changing it. */
    private val MOVABLE = listOf(
        listOf("per", "favore"), listOf("ogni", "giorno"), listOf("di", "solito"),
        listOf("oggi"), listOf("domani"), listOf("ieri"), listOf("stasera"), listOf("stamattina"), listOf("ora"),
        listOf("domani", "mattina"), listOf("domani", "sera"), listOf("ieri", "sera"), listOf("ieri", "mattina"),
    )

    private fun italian(text: String, freedom: Freedom): List<String> {
        val raw = AnswerDiff.words(text).map { it.key }
        var out = raw.mapIndexed { i, w ->
            val next = raw.getOrNull(i + 1)
            val vowel = next != null && next.first() in VOWELS
            when {
                vowel && w in EUPHONIC -> EUPHONIC.getValue(w)
                w == "fra" -> "tra"
                vowel && w in ELIDED -> ELIDED.getValue(w)
                w in ELIDED_BEFORE_E && next != null && next in setOf("è", "e", "era", "erano", "eri") -> ELIDED_BEFORE_E.getValue(w)
                freedom == Freedom.MEANING && w == "ora" && raw.getOrNull(i - 1)?.trimEnd('\'') in setOf("un", "l", "all", "che", "mezz", "dell") -> w
                freedom == Freedom.MEANING && w in SYNONYMS -> SYNONYMS.getValue(w)
                freedom == Freedom.MEANING && w in PLEASE && raw.getOrNull(i - 1) == "per" -> "favore"
                else -> w
            }
        }
        if (freedom == Freedom.MEANING || freedom == Freedom.FORM) {
            // The longest phrase first, so "domani mattina" moves as one.
            MOVABLE.sortedByDescending { it.size }.firstOrNull { p -> out.size > p.size + 1 && (out.takeLast(p.size) == p || out.take(p.size) == p) }
                ?.let { p -> out = if (out.take(p.size) == p) out else p + out.dropLast(p.size) }
        }
        return out
    }

    private val SUBJECTS = setOf("io", "tu", "lui", "lei", "noi", "voi", "loro")

    /** Words a clause may start after; elsewhere "lui" or "noi" is an object ("con noi") or stressed ("anche io"). */
    private val CLAUSE_STARTERS = setOf(
        "che", "e", "ma", "se", "quando", "perché", "perche", "mentre", "siccome", "poi", "però", "pero", "quindi",
    )
    private val BEFORE_VERB = setOf("non", "mi", "m'", "ti", "t'", "ci", "c'", "vi", "v'", "si", "s'", "lo", "la", "l'", "li", "le", "gli", "ne", "n'", "me", "te", "ce", "ve", "se", "glielo", "gliela", "glieli", "gliele", "gliene")

    private fun compare(a: List<String>, b: List<String>): Match? {
        if (a == b) return Match()
        // A sentence that sets two people against each other needs its pronouns.
        val contrast = b.filterIndexed { i, _ -> opensClause(b, i) }.distinct().size > 1
        var i = 0
        var j = 0
        var added: String? = null
        while (i < a.size || j < b.size) {
            when {
                i < a.size && j < b.size && a[i] == b[j] -> { i++; j++ }
                i < a.size && a[i] !in THIRD && opensClause(a, i) && agrees(a, i) -> { added = a[i]; i++ }
                j < b.size && !contrast && opensClause(b, j) && b.getOrNull(j - 1) != "che" -> j++
                else -> return null
            }
        }
        return Match(added?.let { "Right. Italian usually leaves out “$it”: the verb already says who." })
    }

    /** "lui" or "lei" cannot be added on trust: the sentence may be about the other one. */
    private val THIRD = setOf("lui", "lei")

    private fun opensClause(words: List<String>, i: Int): Boolean =
        words[i] in SUBJECTS && i < words.lastIndex && (i == 0 || words[i - 1] in CLAUSE_STARTERS) && words[i + 1] !in SUBJECTS

    /** Whether the verb after the pronoun at [i] can go with it, by its ending; "io andiamo" stays wrong. */
    private fun agrees(words: List<String>, i: Int): Boolean {
        var k = i + 1
        while (k < words.size && words[k] in BEFORE_VERB) k++
        val verb = words.getOrNull(k) ?: return false
        return when (words[i]) {
            "io" -> verb == "sono" || (!verb.endsWith("mo") && !verb.endsWith("te") && !verb.endsWith("no") && (verb.last() in "oiaòe"))
            "tu" -> verb.last() in "ia" && !verb.endsWith("mo")
            "noi" -> verb.endsWith("mo")
            "voi" -> verb.endsWith("te")
            "loro" -> verb.endsWith("no")
            else -> false
        }
    }

    // ---- English ----

    private val SPELLING = mapOf(
        "color" to "colour", "favorite" to "favourite", "neighbor" to "neighbour", "neighbors" to "neighbours", "theater" to "theatre",
        "center" to "centre", "gray" to "grey", "traveled" to "travelled", "traveling" to "travelling", "apartment" to "flat",
        "realize" to "realise", "realized" to "realised", "organize" to "organise", "organized" to "organised",
        "mom" to "mum", "shall" to "will", "ok" to "okay",
    )
    private val THAT_AFTER = setOf(
        "think", "thinks", "thought", "believe", "believes", "believed", "say", "says", "said", "know", "knows", "knew",
        "hope", "hopes", "hoped", "suppose", "guess", "sure", "glad", "afraid", "me", "him", "her", "us", "them", "seems",
    )

    private fun english(text: String): List<String> {
        val s = AnswerNormalizer.normalize(text)
            .replace(Regex("\\bcan't\\b|\\bcannot\\b"), "can not")
            .replace(Regex("\\bwon't\\b|\\bshan't\\b"), "will not")
            .replace(Regex("n't\\b"), " not")
            .replace(Regex("\\blet's\\b"), "let us")
            .replace(Regex("'m\\b"), " am").replace(Regex("'re\\b"), " are").replace(Regex("'ve\\b"), " have").replace(Regex("'ll\\b"), " will")
            .replace(Regex("'s\\b"), " @s").replace(Regex("'d\\b"), " @d")
        return s.split(Regex("[^\\p{L}\\p{N}@]+")).filter { it.isNotEmpty() }.map { SPELLING[it] ?: it }
    }

    private fun sameWord(x: String, y: String): Boolean = x == y ||
        (x == "@s" && (y == "is" || y == "has")) || (y == "@s" && (x == "is" || x == "has")) ||
        (x == "@d" && (y == "would" || y == "had")) || (y == "@d" && (x == "would" || x == "had"))

    private fun sameEnglish(input: String, answer: String): Boolean {
        val a = english(input)
        val b = english(answer)
        var i = 0
        var j = 0
        while (i < a.size || j < b.size) {
            when {
                i < a.size && j < b.size && sameWord(a[i], b[j]) -> { i++; j++ }
                i in 1 until a.size && a[i] == "that" && a[i - 1] in THAT_AFTER -> i++
                j in 1 until b.size && b[j] == "that" && b[j - 1] in THAT_AFTER -> j++
                else -> return false
            }
        }
        return a.isNotEmpty()
    }
}
