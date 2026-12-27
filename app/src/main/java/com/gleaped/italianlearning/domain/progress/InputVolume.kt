package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.domain.practice.AttemptRecord

/** Words of Italian read and heard, from the reading and listening exercises answered. */
data class Volume(
    val readTotal: Int,
    val readWeek: Int,
    val heardTotal: Int,
    val heardWeek: Int,
) {
    /** With what was read in texts from outside the course. */
    fun plusRead(outside: HeardWords, today: Long) = copy(readTotal = readTotal + outside.total, readWeek = readWeek + outside.week(today))

    /** With what was heard on Radio. */
    fun plus(radio: HeardWords, today: Long) = copy(heardTotal = heardTotal + radio.total, heardWeek = heardWeek + radio.week(today))

    val isEmpty: Boolean get() = readTotal == 0 && heardTotal == 0
}

/** Words met outside the lessons, heard on Radio or read in a text of the learner's own: all of them, and by day for the last week. */
data class HeardWords(val total: Int = 0, val byDay: Map<Long, Int> = emptyMap()) {
    fun plus(words: Int, today: Long) = HeardWords(
        total + words,
        (byDay + (today to (byDay[today] ?: 0) + words)).filterKeys { it > today - InputVolume.WEEK_DAYS },
    )

    fun week(today: Long): Int = byDay.filterKeys { it > today - InputVolume.WEEK_DAYS }.values.sum()

    fun encode(): String = (listOf("$total") + byDay.map { "${it.key}:${it.value}" }).joinToString(",")

    companion object {
        fun decode(text: String): HeardWords {
            val parts = text.split(',')
            val days = parts.drop(1).mapNotNull { p -> p.substringBefore(':').toLongOrNull()?.let { d -> d to (p.substringAfter(':').toIntOrNull() ?: 0) } }
            return HeardWords(parts.first().toIntOrNull() ?: 0, days.toMap())
        }
    }
}

/**
 * Reading volume. Extensive reading research finds gains that grow with months of steady
 * reading, so the app counts how much Italian goes in, not only how many answers are right.
 */
object InputVolume {
    const val WEEK_DAYS = 7

    private fun isReading(type: String) = type == ExerciseTypes.READING

    private fun isListening(type: String) =
        type == ExerciseTypes.LISTEN_TRANSCRIBE || type == ExerciseTypes.LISTEN_CHOOSE

    /**
     * [wordCount] gives the words of the text behind an exercise (lesson id, exercise index), or 0.
     * Every answer counts once, so reading a text again adds to the total.
     */
    fun compute(attempts: List<AttemptRecord>, todayEpochDay: Long, wordCount: (String, Int) -> Int): Volume {
        val since = todayEpochDay - WEEK_DAYS + 1
        var readTotal = 0
        var readWeek = 0
        var heardTotal = 0
        var heardWeek = 0
        for (a in attempts) {
            val reading = isReading(a.type)
            if (!reading && !isListening(a.type)) continue
            val words = wordCount(a.lessonId, a.exerciseIndex)
            if (words <= 0) continue
            val recent = a.epochDay >= since
            if (reading) {
                readTotal += words
                if (recent) readWeek += words
            } else {
                heardTotal += words
                if (recent) heardWeek += words
            }
        }
        return Volume(readTotal, readWeek, heardTotal, heardWeek)
    }
}
