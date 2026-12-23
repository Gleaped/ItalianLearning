package com.gleaped.italianlearning.data.backup

import com.gleaped.italianlearning.domain.backup.SideFile
import androidx.room.withTransaction
import com.gleaped.italianlearning.data.db.ActivityDayEntity
import com.gleaped.italianlearning.data.db.AppDatabase
import com.gleaped.italianlearning.data.db.ExerciseResultEntity
import com.gleaped.italianlearning.data.db.LessonProgressEntity
import com.gleaped.italianlearning.data.db.SrsCardEntity
import com.gleaped.italianlearning.data.settings.SettingsRepository
import com.gleaped.italianlearning.data.writing.Drafts
import com.gleaped.italianlearning.data.writing.WritingRepository
import com.gleaped.italianlearning.domain.backup.Backup
import com.gleaped.italianlearning.domain.backup.BackupCodec
import com.gleaped.italianlearning.domain.backup.BackupCard
import com.gleaped.italianlearning.domain.backup.BackupDay
import com.gleaped.italianlearning.domain.backup.BackupLesson
import com.gleaped.italianlearning.domain.backup.BackupResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

/** Copies the learner's progress into a [Backup] and puts one back. */
class BackupRepository(
    private val db: AppDatabase,
    private val writing: WritingRepository,
    private val settings: SettingsRepository,
    /** The app's private files folder, where the side stores live. */
    private val filesDir: File,
    private val drafts: Drafts,
) {
    suspend fun export(nowMillis: Long): Backup {
        writing.load()
        val progress = db.progressDao()
        return Backup(
            exportedAtMillis = nowMillis,
            lessons = progress.allLessons().map {
                BackupLesson(it.lessonId, it.unitId, it.completedAtMillis, it.correct, it.almost, it.wrong, it.attempts)
            },
            results = progress.results().map {
                BackupResult(it.lessonId, it.exerciseIndex, it.exerciseId, it.type, it.verdict, it.answeredAtMillis)
            },
            cards = db.srsDao().all().map {
                BackupCard(
                    it.id, it.front, it.back, it.example, it.sourceUnitId, it.easiness, it.repetitions,
                    it.intervalDays, it.dueEpochDay, it.lapses, it.firstReviewedEpochDay, it.lastReviewedEpochDay,
                )
            },
            days = progress.allActivity().map { BackupDay(it.epochDay, it.lessonsCompleted, it.cardsReviewed) },
            writing = writing.entries.value,
            settings = settings.exportForBackup(),
            drafts = drafts.all(),
            files = withContext(Dispatchers.IO) {
                BackupCodec.SIDE_FILES.mapNotNull { name ->
                    runCatching { File(filesDir, name).takeIf { it.isFile }?.readText() }.getOrNull()?.let { name to it }
                }.toMap()
            },
        )
    }

    /** Empties what the drills remember as part of a reset; the app restarts afterwards, because open stores have cached them. */
    suspend fun clearFiles() = withContext(Dispatchers.IO) {
        BackupCodec.PROGRESS_FILES.forEach { File(filesDir, it).delete() }
    }

    /**
     * Replaces the progress on this phone with [backup]. The files come first, since they are what a full phone
     * refuses; the database part is all or nothing; the settings come last, because they end the welcome.
     * What the backup knows nothing of is cleared, so two histories never mix.
     * Returns true when side files changed: the stores that cache them need an app restart.
     */
    suspend fun restore(backup: Backup): Boolean {
        val files = BackupCodec.restorableFiles(backup)
        writing.load()
        val textsBefore = writing.entries.value
        val filesBefore = withContext(Dispatchers.IO) {
            (files.keys + BackupCodec.PROGRESS_FILES).associateWith { name -> File(filesDir, name).takeIf { it.isFile }?.readText() }
        }
        return try {
            replace(backup, files)
        } catch (e: Exception) {
            // Half of one history and half of another would be worse than no restore: everything goes back.
            withContext(NonCancellable + Dispatchers.IO) {
                filesBefore.forEach { (name, text) -> File(filesDir, name).let { if (text == null) it.delete() else SideFile.write(it, text) } }
                writing.replaceAll(textsBefore)
            }
            throw e
        }
    }

    private suspend fun replace(backup: Backup, files: Map<String, String>): Boolean {
        val cleared = withContext(Dispatchers.IO) {
            files.forEach { (name, text) ->
                if (!SideFile.write(File(filesDir, name), text)) error("$name could not be saved")
            }
            (BackupCodec.PROGRESS_FILES - files.keys).count { File(filesDir, it).delete() }
        }
        if (!writing.replaceAll(backup.writing)) error("the saved texts could not be saved")
        val progress = db.progressDao()
        val srs = db.srsDao()
        db.withTransaction {
            progress.clearLessons()
            progress.clearResults()
            progress.clearActivity()
            srs.clear()
            progress.insertLessons(
                backup.lessons.map {
                    LessonProgressEntity(it.lessonId, it.unitId, it.completedAtMillis, it.correct, it.almost, it.wrong, it.attempts)
                },
            )
            // In the order they were answered: weak spots are worked out from that order.
            progress.insertResults(
                backup.results.map {
                    ExerciseResultEntity(
                        lessonId = it.lessonId,
                        exerciseIndex = it.exerciseIndex,
                        exerciseId = it.exerciseId,
                        type = it.type,
                        verdict = it.verdict,
                        answeredAtMillis = it.answeredAtMillis,
                    )
                },
            )
            progress.insertActivity(backup.days.map { ActivityDayEntity(it.epochDay, it.lessonsCompleted, it.cardsReviewed) })
            srs.insertAll(
                backup.cards.map {
                    SrsCardEntity(
                        id = it.id,
                        front = it.front,
                        back = it.back,
                        example = it.example,
                        sourceUnitId = it.sourceUnitId,
                        easiness = it.easiness,
                        repetitions = it.repetitions,
                        intervalDays = it.intervalDays,
                        dueEpochDay = it.dueEpochDay,
                        lapses = it.lapses,
                        firstReviewedEpochDay = it.firstReviewedEpochDay,
                        lastReviewedEpochDay = it.lastReviewedEpochDay,
                    )
                },
            )
        }
        settings.clearLessonCheckpoints()
        if (backup.settings.isNotEmpty()) settings.clearLearnerData()
        settings.importFromBackup(backup.settings)
        // An older backup knows nothing of drafts, so those on the phone stay.
        backup.drafts?.let(drafts::replaceAll)
        return files.isNotEmpty() || cleared > 0
    }
}
