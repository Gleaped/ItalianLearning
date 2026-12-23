package com.gleaped.italianlearning.domain.progress

/** One kept recording of the learner answering [VoiceTimeline.QUESTION]. */
data class VoiceTake(val epochDay: Long, val fileName: String)

/**
 * "La tua voce nel tempo": the same question answered once a month, kept only when the learner asks
 * for it, so the first take and the latest can be heard one after the other. Pure Kotlin.
 */
object VoiceTimeline {
    /** Always the same question, or the takes could not be compared. */
    const val QUESTION = "Raccontami di te: chi sei, che cosa fai e che cosa ti piace?"

    /** The folder in the app's private files. Never in a backup: a voice stays on the phone it was recorded on. */
    const val FOLDER = "voice"

    const val MAX_SECONDS = 60

    /** Sooner than this there is little to hear. */
    const val DAYS_BETWEEN = 28L

    private val NAME = Regex("take-(\\d{1,7})\\.m4a")

    fun fileName(epochDay: Long) = "take-$epochDay.m4a"

    /** The takes among [fileNames], oldest first; anything else in the folder is ignored. */
    fun takes(fileNames: List<String>): List<VoiceTake> =
        fileNames.mapNotNull { name -> NAME.matchEntire(name)?.let { VoiceTake(it.groupValues[1].toLong(), name) } }
            .sortedBy { it.epochDay }

    /** The day a new take is worth making; null when it already is. */
    fun nextDay(takes: List<VoiceTake>, today: Long): Long? =
        takes.lastOrNull()?.let { it.epochDay + DAYS_BETWEEN }?.takeIf { it > today }
}
