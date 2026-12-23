package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.content.Roleplay
import com.gleaped.italianlearning.content.Shadow
import com.gleaped.italianlearning.content.SpeakRepeat
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.domain.reading.ReadAlong
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.speech.SpeakerGender

/** A line of the course to hear outside its lesson, in the voice it is recorded in; [man] null when it has no set speaker. */
data class HeardLine(val text: String, val man: Boolean?)

/** Lines worth hearing on their own: an example of what a unit taught, and a taste of the next lesson. Pure Kotlin. */
object HearIt {
    /** Longer lines are a listening exercise, not a glimpse. */
    private const val MAX_EXAMPLE = 260
    private const val MAX_TASTE = 110

    /** What being able to do [unit] sounds like: its last short model answer, or else the last sentence to say. */
    fun example(unit: CourseUnit): HeardLine? {
        val said = unit.lessons.flatMap { it.exercises }.asReversed()
        return said.firstNotNullOfOrNull { e ->
            (e as? SpeakRespond)?.takeIf { it.modelAnswer.isNotBlank() && it.modelAnswer.length <= MAX_EXAMPLE }
                ?.let { HeardLine(it.modelAnswer, it.manVoice) }
        } ?: said.firstNotNullOfOrNull { sentence(it) }
            ?: said.filterIsInstance<SpeakRespond>().filter { it.modelAnswer.isNotBlank() }.minByOrNull { it.modelAnswer.length }
                ?.let { HeardLine(it.modelAnswer, it.manVoice) }
    }

    /** One line from [lesson] that makes the learner wonder: how its conversation, recording or text starts, or a sentence it teaches to say. */
    fun taste(lesson: Lesson): HeardLine? =
        lesson.exercises.firstNotNullOfOrNull(::beginning)
            ?: lesson.exercises.firstNotNullOfOrNull { e -> sentence(e)?.takeIf { it.text.length <= MAX_TASTE } }

    private fun beginning(e: Exercise): HeardLine? = when (e) {
        is Roleplay -> e.turns.firstOrNull { it.isNpc }?.takeIf { tells(it.text) }?.let { HeardLine(it.said, e.manVoice(it)) }
        is ListenChoose -> opening(e.audioText)
        // A sentence of its own recording, as in "Leggi e ascolta"; letters and notices start with a greeting or a heading.
        is Reading -> ReadAlong.sentences(e.passage).firstOrNull { tells(it) && '\n' !in it }?.let { HeardLine(it, null) }
        else -> null
    }

    private fun sentence(e: Exercise): HeardLine? = when (e) {
        is SpeakRepeat -> HeardLine(e.text, e.manVoice)
        is Shadow -> HeardLine(e.text, e.manVoice)
        else -> null
    }

    /** The first turn of a conversation, or a whole short recording. */
    private fun opening(audio: String): HeardLine? {
        val turns = SpeakableText.dialogueTurns(audio)
        val line = turns.first()
        return if (tells(line)) HeardLine(line, if (turns.size > 1) SpeakerGender.startsSecond(turns) else null) else null
    }

    /** Long enough to say something, short enough to be a glimpse, and nothing left to fill in. */
    private fun tells(line: String): Boolean = line.length <= MAX_TASTE && line.count { it == ' ' } >= 3 && "__" !in line && !line.startsWith("Oggetto")
}
