package com.gleaped.italianlearning.domain.backup

import com.gleaped.italianlearning.domain.writing.SavedWriting
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class BackupLesson(
    val lessonId: String,
    val unitId: String,
    val completedAtMillis: Long,
    val correct: Int,
    val almost: Int,
    val wrong: Int,
    val attempts: Int,
)

@Serializable
data class BackupResult(
    val lessonId: String,
    val exerciseIndex: Int,
    val exerciseId: String? = null,
    val type: String,
    val verdict: String,
    val answeredAtMillis: Long,
)

@Serializable
data class BackupCard(
    val id: String,
    val front: String,
    val back: String,
    val example: String? = null,
    val sourceUnitId: String,
    val easiness: Double,
    val repetitions: Int,
    val intervalDays: Int,
    val dueEpochDay: Long,
    val lapses: Int,
    val firstReviewedEpochDay: Long? = null,
    val lastReviewedEpochDay: Long? = null,
)

@Serializable
data class BackupDay(val epochDay: Long, val lessonsCompleted: Int, val cardsReviewed: Int)

/**
 * Everything the learner has built up: finished lessons, every answer, the review deck with its
 * schedule, the days practised, the saved writing and the settings. Reminder times are not included.
 */
@Serializable
data class Backup(
    val app: String = BackupCodec.APP,
    val version: Int = BackupCodec.VERSION,
    val exportedAtMillis: Long = 0L,
    val lessons: List<BackupLesson> = emptyList(),
    val results: List<BackupResult> = emptyList(),
    val cards: List<BackupCard> = emptyList(),
    val days: List<BackupDay> = emptyList(),
    val writing: List<SavedWriting> = emptyList(),
    /**
     * The smaller stores kept as files: exam papers, oral answers, flags, role-play history,
     * phrase repertoire, traps, Palestra memory, C-test scores, Scioltezza results, words said, the error notebook, answers to say again, words used, how cards were remembered, moments lived, the learner's stories, what they could not say, their letters, the stories with choices. Name to text; only names in [BackupCodec.SIDE_FILES] are restored.
     */
    val files: Map<String, String> = emptyMap(),
    /** Settings and the learner's counters, by name (see [PreferenceCodec]). What belongs to one phone is left out. */
    val settings: Map<String, String> = emptyMap(),
    /** Texts begun and not finished, by exercise id; null in a backup from before they were kept. */
    val drafts: Map<String, String>? = null,
)

/** The backup file format. Pure Kotlin. */
object BackupCodec {
    const val APP = "italiano"
    const val VERSION = 1

    /** The private files that are part of the learner's progress (the voice pack and models are not). */
    val SIDE_FILES = listOf("papers.json", "oral.json", "flags.json", "conversations.json", "phrases.txt", "traps.txt", "drills.txt", "ctest.txt", "fluency.txt", "talk.txt", "mistakes.txt", "mocks.txt", "say_again.txt", "words.txt", "memory.txt", "outside.json", "life.json", "stories.json", "gaps.json", "posta.json", "bivi.json")

    /** The side files a reset clears: scores and drill memory. What the learner wrote or said, and reports, stay. */
    val PROGRESS_FILES = listOf("phrases.txt", "traps.txt", "drills.txt", "ctest.txt", "fluency.txt", "talk.txt", "mistakes.txt", "mocks.txt", "say_again.txt", "words.txt", "memory.txt")

    /** The side files of [backup] that may be written back, with names outside [SIDE_FILES] dropped. */
    fun restorableFiles(backup: Backup): Map<String, String> = backup.files.filterKeys { it in SIDE_FILES }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    /** Null when [raw] is not a backup of this app, is damaged, or comes from a newer format. */
    fun decode(raw: String?): Backup? {
        if (raw.isNullOrBlank()) return null
        val backup = try {
            json.decodeFromString(Backup.serializer(), raw)
        } catch (e: Exception) {
            return null
        }
        return backup.takeIf { it.app == APP && it.version in 1..VERSION }
    }

    /** "12 lessons, 340 cards, 3 texts". */
    fun summary(backup: Backup): String = listOf(
        count(backup.lessons.size, "lesson"),
        count(backup.cards.size, "card"),
        count(backup.writing.size, "text"),
    ).joinToString(", ") + if (restorableFiles(backup).isNotEmpty()) ", exam papers, role-plays and drills" else ""

    private fun count(n: Int, noun: String) = if (n == 1) "1 $noun" else "$n ${noun}s"

    fun fileName(day: LocalDate): String = "italiano-backup-$day.json"
}
