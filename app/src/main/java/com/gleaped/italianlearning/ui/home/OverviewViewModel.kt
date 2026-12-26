package com.gleaped.italianlearning.ui.home

import com.gleaped.italianlearning.domain.oral.OralLog
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.gleaped.italianlearning.domain.practice.DailyMix
import com.gleaped.italianlearning.domain.practice.DayPlan
import com.gleaped.italianlearning.domain.practice.SpeakingMix
import com.gleaped.italianlearning.domain.progress.Retention
import com.gleaped.italianlearning.domain.srs.ReviewCounts
import com.gleaped.italianlearning.domain.profile.WhatsNew
import com.gleaped.italianlearning.domain.profile.WhatsNewNote
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gleaped.italianlearning.AppContainer
import com.gleaped.italianlearning.content.CourseContent
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import com.gleaped.italianlearning.domain.practice.WeakSpots
import com.gleaped.italianlearning.domain.progress.CourseProgress
import com.gleaped.italianlearning.domain.progress.ExamPlan
import com.gleaped.italianlearning.domain.progress.ExamReadiness
import com.gleaped.italianlearning.domain.progress.Readiness
import com.gleaped.italianlearning.domain.progress.SkillStats
import com.gleaped.italianlearning.domain.progress.WeekSummary
import com.gleaped.italianlearning.domain.progress.WeeklyRecap
import com.gleaped.italianlearning.domain.progress.LessonCheckpoint
import com.gleaped.italianlearning.domain.progress.Streak
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import com.gleaped.italianlearning.domain.coverage.KnownWords
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.coverage.TextSuggestion
import com.gleaped.italianlearning.domain.coverage.TextSuggestions

/** Everything Home, the course map and unit pages need. */
data class Overview(
    val content: CourseContent,
    val progress: CourseProgress,
    val completedLessons: Set<String>,
    /** Where the learner joined the course. */
    val startLevel: StartLevel = StartLevel.DEFAULT,
    val streak: Int,
    /** Days with some practice, as epoch days. */
    val activeDays: Set<Long> = emptySet(),
    val practicedToday: Boolean,
    /** Days since the last practice; 0 when practised today or never. */
    val daysAway: Int = 0,
    val dueReviews: Int,
    val newCards: Int,
    /** More cards are waiting than today's cap lets through; the rest come back on later days. */
    val reviewEased: Boolean = false,
    /** Missed exercises ready to be asked again ("Punti deboli"). */
    val weakDue: Int = 0,
    /** The lesson left part-way, when it can still be continued. */
    val checkpoint: LessonCheckpoint? = null,
    /** Lessons finished today. */
    val lessonsToday: Int = 0,
    /** Enough lessons are finished for the daily mix. */
    val mixAvailable: Boolean = false,
    val mixDoneToday: Boolean = false,
    /** Enough lessons are finished for the daily speaking round. */
    val speakAvailable: Boolean = false,
    val speakDoneToday: Boolean = false,
    /** Enough old questions are waiting for "Ripasso a distanza". */
    val probeAvailable: Boolean = false,
    /** A reading and a listening text at about the right difficulty, from the libraries. */
    val readSuggestion: TextSuggestion? = null,
    val listenSuggestion: TextSuggestion? = null,
    /** The next episode of the serial story, once the learner can follow it. */
    val nextEpisode: TextSuggestion? = null,
    /** Day of the exam as an epoch day; 0 = not set. */
    val examDateEpochDay: Long = 0L,
    /** The next short exam-preparation lesson. */
    val nextExam: Pair<CourseUnit, Lesson>? = null,
    /** The next one that fits in the short session. */
    val shortExam: Pair<CourseUnit, Lesson>? = null,
    /** The next weekly writing task of the exam. */
    val nextWriting: Pair<CourseUnit, Lesson>? = null,
    /** The level the learner is working at, and whether the exam is on their path at all. */
    val learnerLevel: String = StartLevel.DEFAULT.id,
    val examMatters: Boolean = false,
    /** Rough exam score estimate from the simulated exams done so far. */
    val readiness: Readiness = Readiness(emptyList(), null, null),
    /** Days since the last part of a simulated exam was done; null before the first. */
    val daysSinceMock: Int? = null,
    /** Lessons still to do on the way to B2. */
    val remainingLessons: Int = 0,
    /** What changed since the learner last dismissed the note about it, newest first. */
    val whatsNew: List<WhatsNewNote> = emptyList(),
)

class OverviewViewModel(container: AppContainer) : ViewModel() {

    private val contentFlow = flow {
        container.libraryRanks.loadKept()
        emit(container.content.load())
        container.libraryRanks.ensureLoaded()
    }

    private val reviewCounts = container.learning.reviewLoad(
        container.settings.settings.map { it.dailyNewCards }.distinctUntilChanged(),
    )

    /** Review counts, the answer history and the rest of today's state, bundled to stay within combine's arity. */
    private class Extras(
        val counts: ReviewCounts,
        val attempts: List<AttemptRecord>,
        val checkpoints: List<LessonCheckpoint>,
        val lessonsToday: Int,
        val lastMixDay: Long,
        val lastSpeakDay: Long,
        val ranks: Map<String, Int>,
    )

    private val extras = combine(
        reviewCounts,
        container.learning.attempts,
        container.settings.lessonCheckpoints,
        container.learning.lessonsToday,
        combine(container.settings.lastMixDay, container.settings.lastSpeakDay, container.libraryRanks.ranks) { mix, speak, ranks ->
            Triple(mix, speak, ranks)
        },
    ) { counts, attempts, checkpoints, lessonsToday, lastDays ->
        Extras(counts, attempts, checkpoints, lessonsToday, lastDays.first, lastDays.second, lastDays.third)
    }

    val overview: StateFlow<Overview?> = combine(
        contentFlow,
        container.learning.completedLessonIds,
        container.learning.activeDays,
        extras,
        // Not the whole of the settings: opening the app writes one of them, and that alone would redo all this.
        container.settings.settings.map { PlanSettings(it.startLevel, it.unlockAllUnits, it.examDateEpochDay, it.whatsNewSeen) }.distinctUntilChanged(),
    ) { content, completed, days, extra, settings ->
        val today = LocalDate.now().toEpochDay()
        val counts = extra.counts
        val weakDue = WeakSpots.resolve(WeakSpots.due(extra.attempts, today), content.units).size
        // One left weeks ago keeps its place, but the day's plan no longer insists on it.
        val checkpoint = extra.checkpoints.firstOrNull { saved ->
            val lesson = content.units[saved.unitId]?.lessons?.firstOrNull { it.id == saved.lessonId }
            lesson != null && saved.index in 1..lesson.exercises.size && (saved.savedDay == 0L || saved.savedDay >= today - RESUME_DAYS)
        }
        val known = KnownWords(
            forms = knownFor(content, completed, settings.startLevel),
            ranks = extra.ranks,
            rankLimit = TextCoverage.rankLimit(content.units, completed, settings.startLevel),
        )
        val courseProgress = CourseProgress(content.course, content.units, completed, settings.unlockAllUnits, settings.startLevel)
        val mocks = container.mocks.load()
        Overview(
            content = content,
            progress = courseProgress,
            completedLessons = completed,
            startLevel = settings.startLevel,
            streak = Streak.current(days, today),
            activeDays = days.toSet(),
            practicedToday = today in days,
            daysAway = days.maxOrNull()?.let { (today - it).toInt().coerceAtLeast(0) } ?: 0,
            dueReviews = counts.due,
            newCards = counts.fresh,
            reviewEased = counts.eased,
            weakDue = weakDue,
            checkpoint = checkpoint,
            lessonsToday = extra.lessonsToday,
            mixAvailable = DailyMix.available(completed),
            mixDoneToday = extra.lastMixDay == today,
            speakAvailable = completed.size >= SpeakingMix.MIN_LESSONS,
            speakDoneToday = extra.lastSpeakDay == today,
            readSuggestion = TextSuggestions.suggest(content.course, content.units, "LET", completed, known, courseProgress.learnerLevel()),
            listenSuggestion = TextSuggestions.suggest(content.course, content.units, "ASC", completed, known, courseProgress.learnerLevel()),
            nextEpisode = TextSuggestions.nextEpisode(content.course, content.units, completed, known, courseProgress.learnerLevel(), settings.startLevel),
            probeAvailable = Retention.eligibleKeys(extra.attempts, today).size >= Retention.MIN_ITEMS,
            examDateEpochDay = settings.examDateEpochDay,
            nextExam = courseProgress.nextExamLesson(),
            shortExam = courseProgress.nextExamLesson(DayPlan.SHORT_EXAM_MINUTES),
            nextWriting = courseProgress.nextWriting(forExam = settings.examDateEpochDay > 0L),
            learnerLevel = courseProgress.learnerLevel(),
            examMatters = StartLevel.examMatters(courseProgress.learnerLevel(), settings.examDateEpochDay),
            readiness = ExamReadiness.fromPapers(
                results = mocks,
                oralPoints = container.oral.run { load(); OralLog.rehearsalPoints(entries.value) },
                attempts = extra.attempts,
                mockLessonIds = ExamReadiness.mockLessonIds(content.units.values),
                todayEpochDay = today,
            ),
            daysSinceMock = mocks.maxOfOrNull { it.epochDay }?.let { (today - it).toInt() },
            remainingLessons = ExamPlan.remainingLessons(courseProgress.studyProgress()),
            whatsNew = WhatsNew.unseen(settings.whatsNewSeen),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The settings the overview depends on. */
    private data class PlanSettings(val startLevel: StartLevel, val unlockAllUnits: Boolean, val examDateEpochDay: Long, val whatsNewSeen: Int)

    private var knownCache: Triple<Set<String>, StartLevel, Set<String>>? = null

    /** The words met so far; rebuilt only when a lesson has been finished since last time. */
    private fun knownFor(content: CourseContent, completed: Set<String>, start: StartLevel): Set<String> {
        knownCache?.let { (key, level, words) -> if (key == completed && level == start) return words }
        val words = TextCoverage.knownWords(content.course, content.units, completed, start)
        knownCache = Triple(completed, start, words)
        return words
    }

    /** Last week in a sentence, until it is dismissed. */
    val recap: StateFlow<WeekSummary?> = combine(
        container.learning.dayCounts,
        container.learning.attempts,
        container.settings.settings.map { it.recapSeenWeek }.distinctUntilChanged(),
    ) { days, attempts, seenWeek ->
        val today = LocalDate.now().toEpochDay()
        WeeklyRecap.summarize(days, SkillStats.bySkill(attempts, today), today)?.takeIf { it.weekStartEpochDay != seenWeek }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        /** Days a lesson left half done stays the first thing offered. */
        private const val RESUME_DAYS = 14

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { OverviewViewModel(container) }
        }
    }
}
