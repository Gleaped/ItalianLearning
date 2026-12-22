package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.content.GrammarNote
import com.gleaped.italianlearning.content.GrammarTip

/**
 * Which question a grammar card asks. Always the same sentence would test memory for the
 * sentence, not the rule, so after the first time the card takes another question on the same
 * rule from the unit's own lessons. Pure Kotlin.
 */
object FreshChallenge {
    /**
     * The quick exercises of the lesson that teaches [tip]: the one whose rule card shares most
     * words with it, its title counting most. Empty when no rule card is about the tip.
     */
    fun pool(unit: CourseUnit, tip: GrammarTip): List<Exercise> {
        val rule = words(tip.rule)
        val about = rule + words(tip.tip)
        val taught = unit.lessons.mapNotNull { lesson ->
            val from = lesson.exercises.indexOfFirst { it is GrammarNote }
            if (from < 0) return@mapNotNull null
            val score = lesson.exercises.filterIsInstance<GrammarNote>().maxOf { note ->
                val title = words(note.title + " " + lesson.title)
                3 * rule.count { it in title } + about.count { it in title || it in words(note.body) }
            }
            Triple(score, lesson, from)
        }
        val (score, lesson, from) = taught.maxByOrNull { it.first } ?: return emptyList()
        if (score < MIN_SHARED) return emptyList()
        // What comes before the rule card warms up something older.
        return lesson.exercises.drop(from + 1).filter { ExerciseTypes.of(it) in GrammarTip.QUICK_TYPES && WeakSpots.isRetryable(it) }
    }

    private const val MIN_SHARED = 3
    private val NOT_LETTERS = Regex("[^a-zàèéìòù]+")

    private fun words(text: String): Set<String> =
        text.lowercase().split(NOT_LETTERS).filter { it.length > 1 && it !in COMMON }.toSet()

    /** Words that say nothing about which rule it is. */
    private val COMMON = setOf(
        "the", "and", "or", "with", "for", "in", "to", "of", "an", "is", "are", "it", "one", "not", "no", "on", "as", "by", "be",
        "after", "before", "takes", "take", "only", "always", "word", "verb", "verbs", "la", "il", "un", "una", "di", "che", "non", "con", "le", "lo",
    )

    /**
     * The card's own challenge the first time and after a lapse, when the rule has to be learnt
     * again; then the [pool] in turn, by how often the card has been known.
     */
    fun pick(tip: GrammarTip, pool: List<Exercise>, repetitions: Int): Exercise? {
        val own = tip.challenge ?: return null
        val all = listOf(own) + pool.filter { it != own }
        return all[repetitions.coerceAtLeast(0) % all.size]
    }
}
