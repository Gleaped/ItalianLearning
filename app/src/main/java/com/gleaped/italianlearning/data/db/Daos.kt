package com.gleaped.italianlearning.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Query("SELECT * FROM lesson_progress")
    fun observeLessons(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun lesson(lessonId: String): LessonProgressEntity?

    @Upsert
    suspend fun upsertLesson(entity: LessonProgressEntity)

    @Query("SELECT DISTINCT unitId FROM lesson_progress")
    suspend fun startedUnitIds(): List<String>

    @Insert
    suspend fun insertResults(results: List<ExerciseResultEntity>)

    @Query("SELECT * FROM exercise_results ORDER BY answeredAtMillis, id")
    fun observeResults(): Flow<List<ExerciseResultEntity>>

    @Query("SELECT * FROM exercise_results ORDER BY answeredAtMillis, id")
    suspend fun results(): List<ExerciseResultEntity>

    @Query("SELECT * FROM activity_days")
    fun observeActivity(): Flow<List<ActivityDayEntity>>

    @Query("SELECT * FROM activity_days WHERE epochDay = :day")
    suspend fun activity(day: Long): ActivityDayEntity?

    @Upsert
    suspend fun upsertActivity(entity: ActivityDayEntity)

    @Query("SELECT * FROM lesson_progress ORDER BY completedAtMillis, lessonId")
    suspend fun allLessons(): List<LessonProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<LessonProgressEntity>)

    @Query("SELECT * FROM activity_days ORDER BY epochDay")
    suspend fun allActivity(): List<ActivityDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(days: List<ActivityDayEntity>)

    @Query("DELETE FROM lesson_progress")
    suspend fun clearLessons()

    @Query("DELETE FROM exercise_results")
    suspend fun clearResults()

    @Query("DELETE FROM activity_days")
    suspend fun clearActivity()
}

@Dao
interface SrsDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(cards: List<SrsCardEntity>)

    @Update
    suspend fun update(card: SrsCardEntity)

    @Query("SELECT * FROM srs_cards WHERE firstReviewedEpochDay IS NOT NULL AND dueEpochDay <= :today ORDER BY dueEpochDay, id")
    suspend fun dueReviews(today: Long): List<SrsCardEntity>

    /**
     * New vocabulary cards: words the learner added from the dictionary ("d:" ids) first, then
     * the lessons' words, oldest first, then core words ("c:" ids). Grammar cards ("g:" ids) have their own share.
     */
    @Query("SELECT * FROM srs_cards WHERE firstReviewedEpochDay IS NULL AND dueEpochDay < 9999999 AND id NOT LIKE 'g:%' ORDER BY (id LIKE 'd:%') DESC, (id LIKE 'c:%'), rowid LIMIT :limit")
    suspend fun newCards(limit: Int): List<SrsCardEntity>

    /** New words of the unit whose words joined the deck last, in the order of its lessons. */
    @Query(
        "SELECT * FROM srs_cards WHERE firstReviewedEpochDay IS NULL AND dueEpochDay < 9999999 AND (id LIKE 'v:%' OR id LIKE 'f:%') AND sourceUnitId = " +
            "(SELECT sourceUnitId FROM srs_cards WHERE firstReviewedEpochDay IS NULL AND dueEpochDay < 9999999 AND (id LIKE 'v:%' OR id LIKE 'f:%') ORDER BY rowid DESC LIMIT 1) ORDER BY rowid LIMIT :limit",
    )
    suspend fun newestUnitCards(limit: Int): List<SrsCardEntity>

    @Query("SELECT * FROM srs_cards WHERE firstReviewedEpochDay IS NULL AND id LIKE 'g:%' ORDER BY rowid LIMIT :limit")
    suspend fun newGrammarCards(limit: Int): List<SrsCardEntity>

    /** Produce twins ("r:" ids) repeat a known word, so they do not count as new. */
    @Query("SELECT COUNT(*) FROM srs_cards WHERE firstReviewedEpochDay = :today AND id NOT LIKE 'r:%'")
    suspend fun newIntroducedOn(today: Long): Int

    @Query("SELECT COUNT(*) FROM srs_cards WHERE firstReviewedEpochDay = :today AND id NOT LIKE 'r:%'")
    fun observeNewIntroducedOn(today: Long): Flow<Int>

    /** Cards met before today that were reviewed today: they use up the day's review allowance. */
    @Query("SELECT COUNT(*) FROM srs_cards WHERE lastReviewedEpochDay = :today AND firstReviewedEpochDay < :today")
    fun observeReviewedOldOn(today: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM srs_cards WHERE lastReviewedEpochDay = :today AND firstReviewedEpochDay < :today")
    suspend fun reviewedOldOn(today: Long): Int

    @Query("SELECT COUNT(*) FROM srs_cards WHERE firstReviewedEpochDay IS NOT NULL AND dueEpochDay <= :today")
    fun observeDueReviewCount(today: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM srs_cards WHERE firstReviewedEpochDay IS NULL AND dueEpochDay < 9999999")
    fun observeNewCount(): Flow<Int>

    /** Fronts of the words the lessons and texts have put in the deck. */
    @Query("SELECT front FROM srs_cards WHERE id LIKE 'v:%' OR id LIKE 'f:%'")
    suspend fun courseFronts(): List<String>

    /** Sets a card aside (see Cards.PARKED_DAY). */
    @Query("UPDATE srs_cards SET dueEpochDay = 9999999 WHERE id IN (:ids)")
    suspend fun park(ids: List<String>)

    @Query("SELECT COUNT(*) FROM srs_cards WHERE firstReviewedEpochDay IS NOT NULL AND dueEpochDay <= :today")
    suspend fun dueReviewCount(today: Long): Int

    @Query("SELECT COUNT(*) FROM srs_cards WHERE firstReviewedEpochDay IS NULL AND dueEpochDay < 9999999")
    suspend fun newCount(): Int

    @Query("SELECT COUNT(*) FROM srs_cards WHERE dueEpochDay < 9999999")
    fun observeTotal(): Flow<Int>

    /** Takes back a card made on [day] that has not been answered yet. */
    @Query("DELETE FROM srs_cards WHERE id = :id AND firstReviewedEpochDay = :day AND lastReviewedEpochDay IS NULL")
    suspend fun deleteUnanswered(id: String, day: Long)

    @Query("SELECT COUNT(*) FROM srs_cards WHERE id = :id")
    suspend fun count(id: String): Int

    @Query("SELECT COUNT(*) FROM srs_cards WHERE id = :id")
    fun observeCount(id: String): Flow<Int>

    @Query("UPDATE srs_cards SET example = :example WHERE id = :id OR id = :twinId")
    suspend fun setExample(id: String, twinId: String, example: String)

    @Query("SELECT * FROM srs_cards WHERE sourceUnitId = :unitId")
    suspend fun ofUnit(unitId: String): List<SrsCardEntity>

    /** New text for a card; when it is due stays as it was. */
    @Query("UPDATE srs_cards SET front = :front, back = :back, example = :example WHERE id = :id")
    suspend fun setText(id: String, front: String, back: String, example: String?)

    @Query("DELETE FROM srs_cards WHERE id = :id OR id = :twinId")
    suspend fun delete(id: String, twinId: String)

    @Query("SELECT * FROM srs_cards ORDER BY rowid")
    suspend fun all(): List<SrsCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cards: List<SrsCardEntity>)

    @Query("DELETE FROM srs_cards")
    suspend fun clear()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY hour, minute")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun all(): List<ReminderEntity>

    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Delete
    suspend fun delete(reminder: ReminderEntity)
}
