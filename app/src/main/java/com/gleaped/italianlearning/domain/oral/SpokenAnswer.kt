package com.gleaped.italianlearning.domain.oral

import com.gleaped.italianlearning.domain.conversation.Correction
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.writing.Growth
import com.gleaped.italianlearning.domain.writing.Structure
import com.gleaped.italianlearning.domain.writing.WritingChecker

/**
 * What a written-down spoken answer shows: how much was said, the words that held it together, the
 * structures in it and a few sure slips. No mark: the recogniser mishears, so only what is clearly
 * there is named. Pure Kotlin.
 */
data class SpokenAnswer(
    val text: String,
    val words: Int,
    /** Words a minute, or null when the answer was too short to say. */
    val pace: Int?,
    val connectors: List<String>,
    val structures: List<Structure>,
    val slips: List<Correction>,
) {
    companion object {
        /** Slips named at once; more would drown the first. */
        const val MAX_SLIPS = 3
        private const val MIN_SECONDS_FOR_PACE = 15

        /** The structures worth hearing about at the exam; the everyday past is no news. */
        private val NOTABLE = Structure.entries - Structure.PASSATO_PROSSIMO

        fun of(text: String, seconds: Int?): SpokenAnswer {
            val words = Growth.words(text).size
            return SpokenAnswer(
                text = text.trim(),
                words = words,
                pace = seconds?.takeIf { it >= MIN_SECONDS_FOR_PACE }?.let { words * 60 / it },
                connectors = WritingChecker.connectorsIn(text),
                structures = Growth.structures(text).filter { it in NOTABLE }.sortedBy { it.ordinal },
                slips = LearnerErrors.find(text).take(MAX_SLIPS),
            )
        }
    }
}
