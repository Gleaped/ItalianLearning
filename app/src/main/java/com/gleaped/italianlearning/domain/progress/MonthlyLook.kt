package com.gleaped.italianlearning.domain.progress

/**
 * What is worth doing again after a month, so progress over weeks can be heard and seen: the voice
 * recording and the C-test. Only things the learner has already chosen to do once, and never both
 * at a time. Pure Kotlin.
 */
object MonthlyLook {
    /** After "Not now" it stays quiet this long. */
    const val QUIET_DAYS = 14L

    enum class Kind { VOICE, C_TEST }

    /** The one thing to offer today, or null. [putOffDay] is the day of the last "Not now", 0 for never. */
    fun due(takes: List<VoiceTake>, scores: List<CTestScore>, today: Long, putOffDay: Long): Kind? = when {
        putOffDay > 0 && today - putOffDay < QUIET_DAYS -> null
        takes.isNotEmpty() && VoiceTimeline.nextDay(takes, today) == null -> Kind.VOICE
        CTestHistory.daysUntilRetake(scores, today) == 0L -> Kind.C_TEST
        else -> null
    }
}
