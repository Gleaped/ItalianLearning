package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.AudioKey

/**
 * Everyday questions for "Parla" beside those of the lessons (assets/practice/questions.txt), so that a round a day
 * does not ask the same few things. Each belongs to the unit that teaches what its answer needs. Pure Kotlin.
 */
object SpeakingQuestions {
    /** What the answers are kept under, with the question's place in its unit. */
    const val LESSON_PREFIX = "parla-"

    private const val FIELDS = 5

    /** Lines of unit|question|help|keywords|answer; anything else is left out. */
    fun parse(text: String): List<MixCandidate> {
        val places = HashMap<String, Int>()
        return text.lineSequence().mapNotNull { line ->
            val f = line.split('|').map { it.trim() }
            if (line.startsWith("#") || f.size != FIELDS || f[1].isEmpty() || f[4].isEmpty()) return@mapNotNull null
            val place = places.merge(f[0], 1, Int::plus)!! - 1
            MixCandidate(
                unitId = f[0],
                lessonId = LESSON_PREFIX + f[0],
                exerciseIndex = place,
                exercise = SpeakRespond(
                    prompt = f[1],
                    promptHelp = f[2].ifEmpty { null },
                    keywords = f[3].split(';').filter { it.isNotBlank() }.map { it.trim().replace('/', '|') },
                    modelAnswer = f[4],
                    manVoice = AudioKey.autoVoice(f[1]) == AudioKey.VOICE_SECOND,
                    modelInOwnVoice = true,
                    showKeywords = false,
                ),
            )
        }.toList()
    }

    /** Those of the finished units, and of the level just below the one the learner started at. */
    fun open(all: List<MixCandidate>, units: Collection<CourseUnit>, completedLessonIds: Set<String>, start: StartLevel): List<MixCandidate> {
        val open = units.filter { unit ->
            StartLevel.LEVEL_ORDER.indexOf(unit.level) == start.index - 1 ||
                (unit.lessons.any { it.id in completedLessonIds } && unit.lessons.all { it.id in completedLessonIds || it.added })
        }.map { it.id }.toSet()
        return all.filter { it.unitId in open }
    }
}
