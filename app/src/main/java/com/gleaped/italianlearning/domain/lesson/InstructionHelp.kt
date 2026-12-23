package com.gleaped.italianlearning.domain.lesson

import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.content.Translate

/**
 * What to do in an exercise, in plain English. Beginners read it under the Italian instruction;
 * from B1 up the Italian stands alone. Pure Kotlin.
 */
object InstructionHelp {
    private val BEGINNER = setOf("A1", "A2")

    /** The first words of the instructions that are already in English (the first lessons of A1). */
    private val ENGLISH = setOf(
        "answer", "choose", "listen", "play", "put", "read", "rewrite", "tap", "translate", "type", "write",
    )

    /** What to show with [e] for a learner at [level]: the instruction, then its English for beginners. */
    fun lines(e: Exercise, level: String?): List<String> {
        val given = plain(e.instruction.orEmpty())
        val help = english(e)
        return when {
            given.isEmpty() -> listOfNotNull(help)
            level in BEGINNER && !isEnglish(given) -> listOfNotNull(given, help)
            else -> listOf(given)
        }
    }

    private val STAGE = Regex("^Riscaldamento\\s*:\\s*")
    /** "(b2-05)": where a warm-up comes from, a note for the authors. */
    private val SOURCE = Regex("\\s*\\((?:da )?(?:cg|a1|a2|b1|b2|c1|celi)-\\d+[^)]*\\)")

    /** The instruction without what the screen already says: the stage stands right above it. */
    fun plain(instruction: String): String =
        instruction.trim().replace(SOURCE, "").replace(STAGE, "").replaceFirstChar { it.uppercase() }

    fun isEnglish(instruction: String): Boolean =
        instruction.trim().takeWhile { it.isLetter() }.lowercase() in ENGLISH

    /** One short line for each kind of exercise; null where the screen speaks for itself. */
    fun english(e: Exercise): String? = when (ExerciseTypes.of(e)) {
        ExerciseTypes.MULTIPLE_CHOICE -> "Choose the right answer."
        ExerciseTypes.GAP_FILL -> "Write the missing word."
        ExerciseTypes.CONJUGATION -> "Write each form."
        ExerciseTypes.SENTENCE_BUILD -> "Tap the words in the right order."
        ExerciseTypes.TRANSLATE -> when {
            (e as? Translate)?.joins == true -> "Join the sentences into one."
            (e as? Translate)?.fromItalian == true -> "Translate into English."
            else -> "Translate into Italian."
        }
        ExerciseTypes.MATCH_PAIRS -> "Match the pairs."
        ExerciseTypes.ERROR_CORRECTION -> "There is one mistake. Write the sentence correctly."
        ExerciseTypes.LISTEN_TRANSCRIBE -> "Listen and write what you hear."
        ExerciseTypes.LISTEN_CHOOSE -> "Listen, then choose the right answer."
        ExerciseTypes.READING -> "Read, then answer the questions."
        ExerciseTypes.SPEAK_REPEAT -> "Listen, then say it aloud."
        ExerciseTypes.SPEAK_RESPOND -> "Answer aloud, in Italian."
        ExerciseTypes.ROLEPLAY -> "Speak aloud when it is your turn."
        ExerciseTypes.FREE_WRITE -> "Write in Italian, in your own words."
        ExerciseTypes.CHOOSE_MOOD -> "Choose the mood that fits."
        ExerciseTypes.FIND_TRIGGER -> "Tap the word that decides it."
        ExerciseTypes.TRANSFORM -> "Rewrite the sentence as asked."
        ExerciseTypes.SORT_BUCKETS -> "Put each one in the right group."
        ExerciseTypes.MINIMAL_PAIR -> "Read the sentences and choose."
        ExerciseTypes.SHADOW -> "Listen, then say it straight after with the same rhythm."
        ExerciseTypes.MINIMAL_PAIR_SAY -> "Hear both words, then say only the first."
        ExerciseTypes.LISTEN_ORDER -> "Listen, then put the lines in order."
        ExerciseTypes.GAP_LISTEN -> "Listen and write the missing words."
        ExerciseTypes.CLOZE_TEXT -> "Fill in the missing words."
        else -> null
    }
}
