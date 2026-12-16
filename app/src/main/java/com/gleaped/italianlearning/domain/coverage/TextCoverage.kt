package com.gleaped.italianlearning.domain.coverage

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

    fun coverage(text: String, known: Set<String>): Coverage {
        val words = tokens(text)
        return Coverage(words.count { it in known }, words.size)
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
     * The words the learner has met: all foundation-level and refresher units, plus finished lessons
     * of every other unit. Library units (reading and listening texts) only count once finished.
     */
    fun knownWords(course: Course, units: Map<String, CourseUnit>, completedLessonIds: Set<String>): Set<String> {
        val foundation = course.levels.filter { it.remedial || it.id in BASE_LEVELS }.map { it.id }.toSet()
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

    /** Levels whose every word counts as known. */
    val BASE_LEVELS: Set<String> = setOf("A1", "A2")
}
