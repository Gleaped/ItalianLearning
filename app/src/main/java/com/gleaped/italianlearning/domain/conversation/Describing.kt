package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlin.random.Random

/**
 * What kind of word is being described: how a description of it begins ([frame], written; [tip] in English) and what
 * the other person asks to get further.
 */
enum class WordKind(val id: String, val frame: String, val tip: String, val questions: List<String>) {
    THING(
        "thing", "È una cosa che serve per…", "Say what it is for, where one keeps it, or what it looks like.",
        listOf("E a che cosa serve?", "Dove si trova, di solito?", "Com'è fatto?"),
    ),
    FOOD(
        "food", "È una cosa che si mangia con…", "Say what it is made of, what it tastes like, or when people have it.",
        listOf("Di che cosa è fatto?", "Che sapore ha?", "E come si usa?"),
    ),
    PERSON(
        "person", "È una persona che…", "Say what this person does.",
        listOf("E che cosa fa questa persona?", "Fammi un esempio.", "In che situazione la incontri?"),
    ),
    PLACE(
        "place", "È il posto dove…", "Say what people do there, or where it is.",
        listOf("E che cosa ci si fa?", "Dove si trova, di solito?", "Com'è fatto?"),
    ),
    ANIMAL(
        "animal", "È un animale che…", "Say what it looks like, where it lives, or what it does.",
        listOf("E com'è?", "Dove vive?", "Che cosa fa di speciale?"),
    ),
    WHEN(
        "when", "È quando…", "Say when it happens, or what people do then.",
        listOf("Quando succede, per esempio?", "Fammi un esempio.", "E che cosa si fa?"),
    );

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id }
    }
}

/** A word to describe: the learner sees only [english]. */
data class DescribeWord(
    val word: String,
    val english: String,
    val level: String,
    val kind: WordKind,
    /** Groups of beginnings of words; a group says one thing about the word. A word after = counts only whole. */
    val clues: List<List<String>>,
    /** What the other person guesses, wrongly, when they have heard only half. */
    val near: String,
    /** A good description. */
    val model: String,
    /** Who is guessing: the words take turns between a woman and a man. */
    val toMan: Boolean,
) {
    /** What the other person says once they have it. */
    val guess: String get() = (if (word.length % 2 == 0) "Ah, " else "Ho capito: ") + word + "!"
}

/** What the other person says to one turn of the learner. */
data class DescribeReply(val lines: List<String>, val kind: Kind, val slow: Boolean = false) {
    enum class Kind { GUESSED, KNEW, WRONG_GUESS, QUESTION, GAVE_UP, ASIDE }
}

/**
 * "Dillo con altre parole": a word the learner lacks, told so that somebody else finds it. It is what keeps a real
 * talk going when a word is missing. Everything said about the word adds up, over as many turns as it takes.
 */
class DescribingEngine(val word: DescribeWord, private val lines: PartnerLines = PartnerLines(), private val random: Random = Random.Default) {
    private val heardClues = HashSet<Int>()
    private var guessedWrong = false
    private var asked = 0
    private var last = ""

    fun respond(alternatives: List<String>): DescribeReply {
        val guesses = alternatives.map { Heard.of(it) }.filterNot { it.isEmpty }.take(MAX_GUESSES)
        val first = guesses.firstOrNull() ?: return DescribeReply(listOf("Come, scusa?"), DescribeReply.Kind.ASIDE)
        if (guesses.any { says(it.tokens) }) return DescribeReply(listOf(KNEW), DescribeReply.Kind.KNEW)
        val before = heardClues.size
        // One guess of the recogniser counts, the one that says most; two of them together may be a sentence nobody said.
        heardClues += guesses.map { cluesIn(it.tokens) }.maxBy { (it - heardClues).size }
        if (heardClues.size >= ENOUGH) return DescribeReply(listOf(word.guess), DescribeReply.Kind.GUESSED)
        if (heardClues.size == before) {
            if (Asides.asksToRepeat(first)) return DescribeReply(listOf(last.ifEmpty { OPEN }), DescribeReply.Kind.ASIDE, slow = true)
            if (Asides.askedAbout(alternatives.first()) != null) return DescribeReply(listOf(OTHER_WORDS), DescribeReply.Kind.ASIDE)
            if (first.tokens.size <= Asides.SHORT && Asides.says(first, Asides.WAIT_REQUESTS)) return DescribeReply(listOf(lines.wait.random(random)), DescribeReply.Kind.ASIDE)
            if (first.isEnglish) return DescribeReply(listOf(lines.inItalian.random(random)), DescribeReply.Kind.ASIDE)
        } else if (!guessedWrong) {
            guessedWrong = true
            return said(word.near, DescribeReply.Kind.WRONG_GUESS)
        }
        val question = word.kind.questions.getOrNull(asked++) ?: return DescribeReply(listOf(GIVE_UP), DescribeReply.Kind.GAVE_UP)
        return said(question, DescribeReply.Kind.QUESTION)
    }

    private fun said(line: String, kind: DescribeReply.Kind): DescribeReply {
        last = line
        return DescribeReply(listOf(line), kind)
    }

    /** The learner said the very word: alone or after an article, since "mi sveglia" is no alarm clock. */
    private fun says(tokens: List<String>): Boolean {
        val wanted = AnswerNormalizer.tokens(word.word)
        val bare = if (wanted.size > 1 && wanted.first() in ARTICLES) wanted.drop(1) else wanted
        return (0..tokens.size - bare.size).any { at ->
            tokens.subList(at, at + bare.size) == bare && (bare == wanted || bare.size > 1 || tokens.size <= 2 || tokens.getOrNull(at - 1) in ARTICLES)
        }
    }

    private fun cluesIn(tokens: List<String>): Set<Int> = word.clues.indices.filter { i ->
        word.clues[i].any { clue ->
            val plain = AnswerNormalizer.tokens(clue.removePrefix("=")).joinToString("")
            tokens.any { if (clue.startsWith("=")) it == plain else it.startsWith(plain) }
        }
    }.toSet()

    companion object {
        const val ROUND = 5
        private const val MAX_GUESSES = 3
        private const val ENOUGH = 2
        private val ARTICLES = setOf("il", "lo", "la", "l", "i", "gli", "le", "un", "uno", "una")

        const val OPEN = "Dimmi, che cosa cerchi?"
        const val NEXT = "E adesso, che cosa cerchi?"
        const val KNEW = "Ma allora lo sai già!"
        const val OTHER_WORDS = "Prova a dirmelo con altre parole."
        const val GIVE_UP = "Mi arrendo! Che cos'è?"

        /** What either partner may say, whatever the word. */
        val common: List<String> = (listOf(OPEN, NEXT, KNEW, OTHER_WORDS, GIVE_UP, "Come, scusa?") + WordKind.entries.flatMap { it.questions }).distinct()

        fun parse(raw: String): List<DescribeWord> = raw.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.mapIndexedNotNull { i, line ->
            val f = line.split('|').map { it.trim() }
            val kind = f.getOrNull(1)?.let(WordKind::of)
            if (f.size != 7 || kind == null) null
            else DescribeWord(f[2], f[3], f[0], kind, f[4].split(';').map { g -> g.trim().split(' ').filter { it.isNotEmpty() } }, f[5], f[6], toMan = i % 2 == 1)
        }.toList()

        /** The next words, all for one partner: the one who has guessed fewer so far. At the learner's level or near it first. */
        fun round(words: List<DescribeWord>, level: String, memory: Map<String, ItemMemory>, today: Long, random: Random = Random.Default): List<DescribeWord> {
            val met = words.groupBy { it.toMan }.mapValues { (_, w) -> w.count { it.word in memory } }
            val man = (met[true] ?: 0) < (met[false] ?: 0)
            val open = words.filter { it.toMan == man }.shuffled(random).sortedBy { StartLevel.distance(it.level, level) }
            return DrillMemory.pick(open, { it.word }, memory, today, ROUND, random)
        }
    }
}
