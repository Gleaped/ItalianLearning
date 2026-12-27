package com.gleaped.italianlearning.domain.coverage

import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.Flashcard
import com.gleaped.italianlearning.content.GapFill
import com.gleaped.italianlearning.content.GrammarNote
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.content.ListenTranscribe
import com.gleaped.italianlearning.content.MultipleChoice
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.domain.dictionary.WordNormalizer

/** How hard a text is for this learner, from the share of its words already met. */
enum class CoverageBand(val label: String) {
    COMFORTABLE("Comfortable"),
    RIGHT("Right level"),
    STRETCH("Stretch"),
    HARD("Hard"),
}

/**
 * What the learner is taken to know: the word forms met in lessons, plus any form of a lemma
 * whose frequency rank is at most [rankLimit] ([ranks] maps a normalised form to its best rank).
 */
data class KnownWords(
    val forms: Set<String>,
    val ranks: Map<String, Int> = emptyMap(),
    val rankLimit: Int = 0,
) {
    fun knows(token: String): Boolean = token in forms || ranks[token]?.let { it <= rankLimit } == true
}

/** Share of a text's words the learner has already met. */
data class Coverage(val known: Int, val total: Int) {
    val share: Double get() = if (total == 0) 1.0 else known.toDouble() / total
    val percent: Int get() = Math.round(share * 100).toInt()
    val band: CoverageBand
        get() = when {
            share >= 0.98 -> CoverageBand.COMFORTABLE
            share >= 0.95 -> CoverageBand.RIGHT
            share >= 0.90 -> CoverageBand.STRETCH
            else -> CoverageBand.HARD
        }
}

/**
 * Text coverage. Research on listening and reading finds that learners need to know about
 * 95 to 98 percent of the words in a text to follow it without help, so each text in the
 * Biblioteca can be labelled for the person about to read it.
 *
 * "Known" here means: every word in the foundation levels (A1, A2 and refreshers) plus every word
 * in the lessons the learner has finished. It is a ceiling, not a test of memory.
 */
object TextCoverage {
    private val wordPattern = Regex("[\\p{L}\\p{Mn}]+")

    /** The words of [text] in the dictionary's normal form, elisions split ("dell'acqua" gives dell, acqua). */
    fun tokens(text: String): List<String> =
        wordPattern.findAll(text).map { WordNormalizer.normalize(it.value) }.filter { it.isNotEmpty() }.toList()

    /** Character ranges of the words in [text] the learner has not met, for marking them in a passage. */
    fun unknownRanges(text: String, known: KnownWords): List<IntRange> =
        wordPattern.findAll(text)
            .filter { m -> WordNormalizer.normalize(m.value).let { it.isNotEmpty() && !known.knows(it) } }
            .map { it.range }
            .toList()

    /** The distinct words of [text] the learner has not met, in order of first use. */
    fun unknownWords(text: String, known: KnownWords): List<String> =
        tokens(text).filter { !known.knows(it) }.distinct()

    fun coverage(text: String, known: Set<String>): Coverage = coverage(text, KnownWords(known))

    fun coverage(text: String, known: KnownWords): Coverage = coverage(tokens(text), known)

    fun coverage(words: List<String>, known: KnownWords): Coverage {
        return Coverage(words.count { known.knows(it) }, words.size)
    }

    /** The core levels in order, and how many of the commonest lemmas a learner who has finished each is assumed to know. */
    private val LEVEL_ORDER = listOf("A1", "A2", "B1", "B2", "C1")
    private val RANK_TIERS = listOf(600, 1500, 3000, 6000, 10000)

    /** Someone starting from zero still recognises the very commonest words after a lesson or two. */
    private const val BEGINNER_RANKS = 60

    /**
     * Frequency rank up to which words count as known without having been met in a lesson: the tier
     * of the level before the highest one started (so B1 work assumes the commonest 1,500 lemmas),
     * never below what the level the learner chose to start at assumes.
     */
    fun rankLimit(units: Map<String, CourseUnit>, completedLessonIds: Set<String>, start: StartLevel = StartLevel.DEFAULT): Int {
        val started = units.values
            .filter { u -> u.lessons.any { it.id in completedLessonIds } }
            .mapNotNull { LEVEL_ORDER.indexOf(it.level).takeIf { i -> i >= 0 } }
            .maxOrNull() ?: 0
        val level = maxOf(started, start.index)
        return if (level == 0) BEGINNER_RANKS else RANK_TIERS[level - 1]
    }

    /** All Italian-bearing text of one exercise that teaches or shows words. */
    fun textOf(e: Exercise): List<String> = when (e) {
        is Reading -> listOf(e.passage) + e.questions.flatMap { q -> listOf(q.question) + q.options }
        is ListenTranscribe -> listOf(e.audioText)
        is ListenChoose -> listOf(e.audioText, e.question) + e.options
        is Flashcard -> listOfNotNull(e.front, e.back, e.example)
        is GapFill -> listOf(e.sentence) + e.answers
        is MultipleChoice -> listOf(e.prompt) + e.options
        is GrammarNote -> listOf(e.body) + e.examples.map { it.it }
        else -> emptyList()
    }

    /** The long text the learner reads or hears in [lesson]: reading passages and listening scripts. */
    fun passageOf(lesson: Lesson): String = lesson.exercises.mapNotNull { e ->
        when (e) {
            is Reading -> e.passage
            is ListenTranscribe -> e.audioText
            is ListenChoose -> e.audioText
            else -> null
        }
    }.joinToString("\n")

    fun wordsOf(unit: CourseUnit, lessons: Collection<Lesson> = unit.lessons): Set<String> {
        val out = HashSet<String>()
        unit.vocabulary.forEach { v ->
            out.addAll(tokens(v.it))
            v.example?.let { out.addAll(tokens(it)) }
        }
        lessons.forEach { lesson -> lesson.exercises.forEach { e -> textOf(e).forEach { out.addAll(tokens(it)) } } }
        return out
    }

    /**
     * The words the learner has met: all units below the level they started at (and refreshers), plus
     * finished lessons of every other unit. Library units (reading and listening texts) only count once finished.
     */
    fun knownWords(
        course: Course,
        units: Map<String, CourseUnit>,
        completedLessonIds: Set<String>,
        start: StartLevel = StartLevel.DEFAULT,
    ): Set<String> {
        val below = StartLevel.LEVEL_ORDER.take(start.index)
        val foundation = course.levels.filter { (it.remedial && start.index >= StartLevel.B1.index) || it.id in below }.map { it.id }.toSet()
        val out = HashSet<String>()
        units.values.forEach { unit ->
            if (unit.level in foundation) {
                out.addAll(wordsOf(unit))
            } else {
                val finished = unit.lessons.filter { it.id in completedLessonIds }
                if (finished.isNotEmpty()) out.addAll(wordsOf(unit, finished))
            }
        }
        return out
    }
}
