package com.gleaped.italianlearning.ui.lesson

import com.gleaped.italianlearning.domain.progress.MockMarks
import com.gleaped.italianlearning.domain.progress.MockResult
import com.gleaped.italianlearning.content.Shadow
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import android.os.SystemClock
import com.gleaped.italianlearning.domain.practice.DailyMix
import com.gleaped.italianlearning.domain.practice.SpeakingMix
import com.gleaped.italianlearning.domain.progress.Retention
import com.gleaped.italianlearning.domain.progress.ExamClock
import com.gleaped.italianlearning.domain.progress.SkillStats
import kotlin.random.Random
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.speech.SpokenWord
import com.gleaped.italianlearning.content.SentenceBuild
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gleaped.italianlearning.AppContainer
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.GrammarNote
import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.content.Flashcard
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.Conjugation
import com.gleaped.italianlearning.content.ErrorCorrection
import com.gleaped.italianlearning.content.GapFill
import com.gleaped.italianlearning.content.ListenTranscribe
import com.gleaped.italianlearning.content.SpeakRepeat
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.domain.conversation.KeptAnswer
import com.gleaped.italianlearning.domain.conversation.SecondGo
import com.gleaped.italianlearning.content.Transform
import com.gleaped.italianlearning.content.Translate
import com.gleaped.italianlearning.domain.practice.LevelCheck
import com.gleaped.italianlearning.domain.practice.Practice
import com.gleaped.italianlearning.domain.feedback.SecondChance
import com.gleaped.italianlearning.domain.feedback.ErrorClassifier
import com.gleaped.italianlearning.domain.feedback.ErrorEntry
import com.gleaped.italianlearning.domain.feedback.ErrorKind
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import com.gleaped.italianlearning.domain.feedback.MistakeNotebook
import com.gleaped.italianlearning.domain.feedback.NotedMistake
import com.gleaped.italianlearning.domain.grading.AnswerDiff
import com.gleaped.italianlearning.domain.tutor.Correction
import com.gleaped.italianlearning.domain.tutor.MistakeExplainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import com.gleaped.italianlearning.domain.practice.WeakSpot
import com.gleaped.italianlearning.domain.practice.WeakSpots
import com.gleaped.italianlearning.domain.progress.LessonCheckpoint
import java.time.LocalDate
import com.gleaped.italianlearning.data.ExerciseOutcome
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.progress.CourseProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext

/** Feedback shown after an answer. */
data class Feedback(
    val verdict: Verdict,
    val expected: String? = null,
    /** [expected] is read in the man's voice: the item was spoken by him (speaking items alternate voices). */
    val secondVoice: Boolean? = null,
    val note: String? = null,
    val explanation: String? = null,
    /** Label for [expected]: "Answer", "Model answer"… */
    val expectedLabel: String = "Answer",
    /** Offers "My answer was right"; set by the lesson player for typed and spoken answers. */
    val canOverride: Boolean = false,
    /** A spoken answer word by word: [expected] is then shown with the missed words marked. */
    val spoken: List<SpokenWord>? = null,
    /** What to do with the mouth, when a missed word was heard as its near twin. */
    val soundHint: String? = null,
    /** What the recogniser made of a free spoken answer, best first; the lesson player reads its grammar. */
    val guesses: List<String> = emptyList(),
    /** One grammar slip in a free spoken answer. */
    val slip: String? = null,
    /** Italian the learner can repeat aloud from the feedback panel; set by the lesson player. */
    val sayIt: String? = null,
    /**
     * Set when a wrong typed answer is held back for a second try: the answer and explanation wait
     * here until the learner asks for them. [expected] is hidden meanwhile.
     */
    val held: Feedback? = null,
    /** What the learner typed, and the accepted answer it is compared with, for naming the kind of mistake. */
    val given: String? = null,
    val target: String? = null,
    /** Set by the lesson player on a wrong typed answer: what kind of slip it was. */
    val errorKind: ErrorKind? = null,
    /** A dictation: [given] and [target] are compared for show, but a mishearing says nothing about grammar. */
    val dictation: Boolean = false,
    /** Set by the lesson player: the learner's answer lined up with the expected one, when they are close enough to compare. */
    val compared: AnswerDiff? = null,
    /** Set by the lesson player, a moment later: what each wrong word was and why it had to be another. */
    val corrections: List<Correction> = emptyList(),
    /** How much of a many-part exercise was right, 0 to 1, for the marks of a simulated paper; null = as [verdict] says. */
    val share: Double? = null,
)

data class LessonSummary(
    val correct: Int,
    val almost: Int,
    val wrong: Int,
    val skipped: Int,
    val nextUnitId: String?,
    val nextLessonId: String?,
    val nextLessonTitle: String?,
)

sealed interface LessonUiState {
    data object Loading : LessonUiState
    /**
     * Before the first exercise: what the lesson is about and how long it takes.
     * [resumeStep] is the 1-based step a saved run would continue from, or null.
     */
    data class Intro(val unit: CourseUnit, val lesson: Lesson, val resumeStep: Int? = null) : LessonUiState
    data class Error(val message: String) : LessonUiState
    data class Running(
        val unit: CourseUnit,
        val lesson: Lesson,
        val index: Int,
        val feedback: Feedback?,
        val autoPlay: Boolean,
        val speechEnabled: Boolean,
        /** Counts every exercise shown, so a re-asked exercise starts from a clean state. */
        val step: Int = 0,
        /** Above zero in the re-ask round at the end: missed items still to get right, this one included. */
        val retryLeft: Int = 0,
        /** Timed exam papers only; read against SystemClock.elapsedRealtime(). */
        val clock: ExamClock? = null,
    ) : LessonUiState {
        val exercise: Exercise get() = lesson.exercises[index]
        val inRetry: Boolean get() = retryLeft > 0
        val progress: Float get() = when {
            inRetry || lesson.exercises.isEmpty() -> 1f
            else -> index.toFloat() / lesson.exercises.size
        }
    }
    data class Finished(
        val unit: CourseUnit,
        val lesson: Lesson,
        val summary: LessonSummary,
        /** A practice round rather than a course lesson. */
        val practice: Boolean = false,
        /** Timed exam papers only: seconds used and the paper's limit. */
        val examSeconds: Int? = null,
        val examLimitSeconds: Int? = null,
        /** A module check only: whether it was passed, and so the module's lessons marked as known. */
        val checkPassed: Boolean? = null,
        /** Simulated papers only: the marks of each part, on the exam's own scale. */
        val marks: List<MockResult> = emptyList(),
        val speechEnabled: Boolean = true,
    ) : LessonUiState
}

class LessonViewModel(
    private val container: AppContainer,
    private val unitId: String,
    private val lessonId: String,
) : ViewModel() {

    /** For what must reach the phone's storage even when the learner leaves the screen at that very moment. */
    private val saving: CoroutineScope = container.appScope + Dispatchers.Main.immediate

    private val _state = MutableStateFlow<LessonUiState>(LessonUiState.Loading)
    val state: StateFlow<LessonUiState> = _state.asStateFlow()

    /** True for the "Punti deboli" round, which re-asks exercises from several lessons. */
    val isPractice: Boolean = unitId == Practice.UNIT_ID

    /** True for the "Mix del giorno" round: exercises from finished lessons, topics shuffled. */
    val isMix: Boolean = isPractice && lessonId == Practice.MIX_LESSON_ID

    /** True for the daily speaking round "Parla". */
    val isSpeak: Boolean = isPractice && lessonId == Practice.SPEAK_LESSON_ID

    /** True for "I tuoi errori", a round of exercises the learner got wrong in a typical way. */
    val isErrors: Boolean = isPractice && lessonId == Practice.ERRORS_LESSON_ID

    /** True for "Ripasso a distanza", questions first answered weeks ago. */
    val isProbe: Boolean = isPractice && lessonId == Practice.PROBE_LESSON_ID

    /** "Mettiti alla prova": questions on one grammar rule, from its reference page. */
    private val ruleTopicId: String? = if (isPractice) com.gleaped.italianlearning.domain.practice.RuleCheck.topicOf(lessonId) else null

    /** True for "Test del modulo": exercises from a whole module, to test out of it. */
    private val checkModuleId: String? = if (isPractice) LevelCheck.moduleOf(lessonId) else null
    private val isCheck: Boolean = checkModuleId != null
    private var checkUnits: List<CourseUnit> = emptyList()
    private var clock: ExamClock? = null

    /** First-attempt results, one per exercise; the re-ask round does not change them. */
    private val outcomes = mutableListOf<ExerciseOutcome>()

    /** How much of each many-part exercise was right, by index; kept with the checkpoint. */
    private val shares = HashMap<Int, Double>()
    private var autoPlay = true
    private var speechEnabled = true
    private var steps = 0

    /** Practice only: where each exercise of the round came from. */
    private var origins: List<WeakSpot> = emptyList()
    /** "Parla" opens with these answers from past conversations. */
    private var again: List<KeptAnswer> = emptyList()
    private var checkpoint: LessonCheckpoint? = null

    /** Exercise indexes still to get right in the re-ask round, and how often each was re-asked. */
    private val retryQueue = ArrayDeque<Int>()
    private val retryCount = HashMap<Int, Int>()
    /** Exercises that have had their second try in this run. */
    private val triedAgain = HashSet<Int>()
    /** The first, wrong answers of those exercises: putting one right does not mean the slip never happened. */
    private val firstTries = HashMap<Int, Feedback>()
    /** Explains and logs the answer on screen; [noted] is what it put in the notebook. */
    private var settling: Job? = null
    private var noted: List<NotedMistake> = emptyList()

    init {
        viewModelScope.launch {
            val settings = container.settings.current()
            autoPlay = settings.autoPlayAudio
            speechEnabled = settings.speechNow()
            // Opened ahead, so the first mistake is explained without a wait.
            launch { container.dictionary.availability() }
            // Picking a round goes through every exercise of the course and every answer ever given: not on the main thread.
            withContext(Dispatchers.Default) {
                when {
                    isMix -> loadMix()
                    isSpeak -> loadSpeak()
                    isProbe -> loadProbe()
                    isErrors -> loadErrors()
                    ruleTopicId != null -> loadRule(ruleTopicId)
                    isCheck -> loadCheck()
                    isPractice -> loadPractice()
                    else -> loadLesson()
                }
            }
        }
    }

    private suspend fun loadLesson() {
        // Only this unit's file is parsed (off the main thread); the rest stays lazy.
        val unit = container.content.unit(unitId)
        val lesson = unit?.lessons?.firstOrNull { it.id == lessonId }
        if (unit == null || lesson == null) {
            _state.value = LessonUiState.Error("This lesson could not be found.")
            return
        }
        if (lesson.exercises.isEmpty()) {
            _state.value = LessonUiState.Error("This lesson has no exercises yet.")
            return
        }
        val saved = container.settings.lessonCheckpoint(lessonId)
            ?.takeIf { it.unitId == unitId && it.index in 1..lesson.exercises.size }
        checkpoint = saved
        _state.value = LessonUiState.Intro(
            unit = unit,
            lesson = lesson,
            resumeStep = saved?.let { minOf(it.index + 1, lesson.exercises.size) },
        )
    }

    private suspend fun loadPractice() {
        val today = LocalDate.now().toEpochDay()
        val due = WeakSpots.due(container.learning.attemptsNow(), today)
        val picked = WeakSpots.resolve(due, container.content.load().units).take(WeakSpots.SESSION_SIZE)
        if (picked.isEmpty()) {
            _state.value = LessonUiState.Error("Nothing to revisit right now. Missed items come back here after a day.")
            return
        }
        origins = picked.map { it.first }
        showRound(
            Lesson(
                id = Practice.WEAK_LESSON_ID,
                title = Practice.TITLE,
                minutes = (picked.size + 1) / 2,
                exercises = picked.map { it.second },
                goal = "Another go at items you missed earlier. Each one comes back after 1, 3 and 7 days until it sticks.",
            ),
        )
    }

    private suspend fun loadCheck() {
        val moduleId = checkModuleId ?: return
        val content = container.content.load()
        checkUnits = content.course.units
            .filter { it.module == moduleId && it.available }
            .sortedBy { it.order }
            .mapNotNull { content.units[it.id] }
        val picked = LevelCheck.pick(checkUnits, Random(System.nanoTime()))
        if (picked.size < LevelCheck.MIN_SIZE) {
            _state.value = LessonUiState.Error("This module has too few exercises to test out of.")
            return
        }
        val today = LocalDate.now().toEpochDay()
        origins = picked.map { WeakSpot(it.lessonId, it.exerciseIndex, it.exercise.id, it.type, today) }
        showRound(
            Lesson(
                id = lessonId,
                title = LevelCheck.TITLE,
                minutes = (picked.size + 1) / 2,
                exercises = picked.map { it.exercise },
                goal = "${picked.size} questions from across the module. Score 85% or more and its lessons are marked as known; " +
                    "you can still open any of them. Misses come back in Pratica, under I tuoi errori.",
            ),
        )
    }

    private suspend fun loadErrors() {
        val today = LocalDate.now().toEpochDay()
        val log = container.settings.errorLog.first()
        // The commonest kind of mistake first; the round is about that one habit.
        val top = ErrorLog.profile(log, today).firstOrNull()?.kind
        val keys = ErrorLog.drill(log, top).ifEmpty { ErrorLog.drill(log) }
        val spots = keys.map { (lesson, index) -> WeakSpot(lesson, index, null, "", today) }
        val picked = WeakSpots.resolve(spots, container.content.load().units)
        if (picked.isEmpty()) {
            _state.value = LessonUiState.Error("Nothing to practise yet. Mistakes in typed answers collect here as you go.")
            return
        }
        origins = picked.map { it.first }
        showRound(
            Lesson(
                id = Practice.ERRORS_LESSON_ID,
                title = Practice.ERRORS_TITLE,
                minutes = (picked.size + 1) / 2,
                exercises = picked.map { it.second },
                goal = if (top != null) {
                    "Your commonest slip lately is ${top.english.lowercase()} (${top.italian.lowercase()}). " +
                        "These are the questions where it happened. ${top.tip}"
                } else {
                    "Questions you got wrong lately, for another go."
                },
            ),
        )
    }

    private suspend fun loadProbe() {
        val today = LocalDate.now().toEpochDay()
        val content = container.content.load()
        val attempts = container.learning.attemptsNow()
        val eligible = Retention.eligibleKeys(attempts, today)
        val picked = DailyMix.pick(
            candidates = DailyMix.candidates(content.units.values, container.learning.completedLessonIds.first())
                .filter { it.key in eligible },
            weakUnitIds = emptySet(),
            recent = emptySet(),
            random = Random(System.nanoTime()),
        )
        if (picked.isEmpty()) {
            _state.value = LessonUiState.Error("Nothing is ready yet. This round asks questions you first answered three or more weeks ago.")
            return
        }
        origins = picked.map { WeakSpot(it.lessonId, it.exerciseIndex, it.exercise.id, it.type, today) }
        showRound(
            Lesson(
                id = Practice.PROBE_LESSON_ID,
                title = Practice.PROBE_TITLE,
                minutes = (picked.size + 1) / 2,
                exercises = picked.map { it.exercise },
                goal = "Questions you first answered three or more weeks ago. They show what has really stayed, " +
                    "and what you miss comes back in Pratica, under I tuoi errori.",
            ),
        )
    }

    private suspend fun loadSpeak() {
        val today = LocalDate.now().toEpochDay()
        val content = container.content.load()
        val attempts = container.learning.attemptsNow()
        val finished = container.learning.completedLessonIds.first()
        val picked = SpeakingMix.pick(
            candidates = SpeakingMix.candidates(content.units.values, finished) + SpeakingMix.roleplayTurns(content.units.values, finished) +
                container.speakingQuestions(content.units.values, finished),
            lastAsked = attempts.groupBy { it.lessonId to it.exerciseIndex }.mapValues { (_, a) -> a.maxOf { it.epochDay } },
            today = today,
            random = Random(System.nanoTime()),
        )
        again = container.sayAgain.due(today)
        if (picked.isEmpty() && again.isEmpty()) {
            _state.value = LessonUiState.Error("Parla draws on speaking exercises from lessons you have finished. Finish a lesson or two first.")
            return
        }
        val back = again.map { sayAgainExercise(it.go) }
        val rest = picked.take(SpeakingMix.SIZE - back.size)
        origins = back.mapIndexed { i, e -> WeakSpot(SAY_AGAIN_ID, i, null, ExerciseTypes.of(e), today) } +
            rest.map { WeakSpot(it.lessonId, it.exerciseIndex, it.exercise.id, it.type, today) }
        showRound(
            Lesson(
                id = Practice.SPEAK_LESSON_ID,
                title = Practice.SPEAK_TITLE,
                minutes = back.size + rest.size,
                exercises = back + rest.map { it.exercise },
                goal = "A few things to say aloud, from lessons you have finished" +
                    (if (back.isEmpty()) "" else " and from your last conversations") + ". Speaking gets better by speaking, " +
                    "so even a minute a day counts.",
            ),
        )
    }

    private fun sayAgainExercise(go: SecondGo) = SpeakRespond(
        prompt = go.question,
        promptHelp = if (go.said != null) {
            "From a conversation. You said “${go.said}”. How would you say it now?"
        } else {
            "From a conversation. You needed help here. What would you answer now?"
        },
        keywords = listOfNotNull(go.focus),
        modelAnswer = go.better,
        manVoice = go.manVoice,
        modelInOwnVoice = true,
        showKeywords = false,
    )

    private suspend fun loadRule(topicId: String) {
        val today = LocalDate.now().toEpochDay()
        val topic = container.reference.load()?.topic(topicId)
        val content = container.content.load()
        val attempts = container.learning.attemptsNow()
        val picked = topic?.let {
            com.gleaped.italianlearning.domain.practice.RuleCheck.pick(
                candidates = com.gleaped.italianlearning.domain.practice.RuleCheck.candidates(content.units.values, it.id),
                recent = attempts.filter { a -> a.epochDay > today - DailyMix.RECENT_DAYS }.map { a -> a.lessonId to a.exerciseIndex }.toSet(),
                random = Random(System.nanoTime()),
            )
        }.orEmpty()
        if (topic == null || picked.isEmpty()) {
            _state.value = LessonUiState.Error("There are no questions on this rule yet.")
            return
        }
        // Stored like the mix: a miss here opens a weak spot for that exercise.
        origins = picked.map { WeakSpot(it.lessonId, it.exerciseIndex, it.exercise.id, it.type, today) }
        showRound(
            Lesson(
                id = com.gleaped.italianlearning.domain.practice.RuleCheck.lessonId(topicId),
                title = topic.title,
                minutes = (picked.size + 1) / 2,
                exercises = picked.map { it.exercise },
                goal = "A few questions on ${topic.title.lowercase()}, straight after the rule. " +
                    "Recalling a rule fixes it far better than reading it again.",
            ),
        )
    }

    private suspend fun loadMix() {
        val today = LocalDate.now().toEpochDay()
        val content = container.content.load()
        val attempts = container.learning.attemptsNow()
        val settings = container.settings.current()
        val level = CourseProgress(
            content.course, content.units, container.learning.completedLessonIds.first(), settings.unlockAllUnits, settings.startLevel,
        ).learnerLevel()
        // What was missed lately comes back here too, so it never piles up behind one session in eight.
        val due = WeakSpots.resolve(WeakSpots.due(attempts, today), content.units)
        val missed = due.take(WeakSpots.shareOfMix(due.size, DailyMix.SIZE))
        val missedKeys = missed.map { it.first.lessonId to it.first.exerciseIndex }.toSet()
        val picked = DailyMix.pick(
            candidates = DailyMix.candidates(content.units.values, container.learning.completedLessonIds.first()).filter { it.key !in missedKeys },
            weakUnitIds = SkillStats.recentlyMissedUnits(attempts, today) + DailyMix.nearUnits(content.units.values, level),
            recent = attempts.filter { it.epochDay > today - DailyMix.RECENT_DAYS }.map { it.lessonId to it.exerciseIndex }.toSet(),
            random = Random(System.nanoTime()),
            old = Retention.eligibleKeys(attempts, today),
            size = DailyMix.SIZE - missed.size,
        )
        if (picked.isEmpty()) {
            _state.value = LessonUiState.Error("The mix draws on lessons you have finished. Finish a lesson or two first.")
            return
        }
        // Stored like a "Punti deboli" round: a miss here opens a weak spot for that exercise.
        val round = (missed + picked.map { WeakSpot(it.lessonId, it.exerciseIndex, it.exercise.id, it.type, today) to it.exercise }).shuffled()
        origins = round.map { it.first }
        showRound(
            Lesson(
                id = Practice.MIX_LESSON_ID,
                title = Practice.MIX_TITLE,
                minutes = (round.size + 1) / 2,
                exercises = round.map { it.second },
                goal = "A short mix from lessons you have finished, with the topics shuffled on purpose. " +
                    "Switching between rules is harder than practising one at a time, and that is why it sticks.",
            ),
        )
    }

    /** Shows the intro of a practice round, which is a lesson made up on the spot. */
    private fun showRound(lesson: Lesson) {
        val unit = CourseUnit(
            id = Practice.UNIT_ID,
            level = "",
            title = lesson.title,
            objective = "",
            grammarFocus = "",
            remedialUnitIds = emptyList(),
            lessons = listOf(lesson),
            vocabulary = emptyList(),
        )
        _state.value = LessonUiState.Intro(unit, lesson)
    }

    /** Leaves the intro screen: continues a saved run when [resume] is set, otherwise starts at step 1. */
    fun start(resume: Boolean = false) {
        val intro = _state.value as? LessonUiState.Intro ?: return
        val saved = checkpoint.takeIf { resume }
        outcomes.clear()
        shares.clear()
        retryQueue.clear()
        retryCount.clear()
        triedAgain.clear()
        firstTries.clear()
        clock = intro.lesson.takeIf { it.timed }?.let {
            ExamClock(it.minutes * 60, saved?.elapsedSeconds ?: 0, SystemClock.elapsedRealtime())
        }
        val first = LessonUiState.Running(
            unit = intro.unit,
            lesson = intro.lesson,
            index = 0,
            feedback = null,
            autoPlay = autoPlay,
            speechEnabled = speechEnabled,
            clock = clock,
        )
        if (saved == null) {
            if (checkpoint != null) {
                checkpoint = null
                viewModelScope.launch { container.settings.clearLessonCheckpoint(lessonId) }
            }
            _state.value = first
            return
        }
        saved.verdicts.forEach { (index, verdict) ->
            val ex = intro.lesson.exercises.getOrNull(index) ?: return@forEach
            outcomes += ExerciseOutcome(index, ex.id, ExerciseTypes.of(ex), if (ex.scored) verdict else null)
        }
        shares.putAll(saved.shares)
        if (saved.index < intro.lesson.exercises.size) {
            _state.value = first.copy(index = saved.index, step = ++steps)
        } else {
            startRetryOrFinish(first.copy(index = intro.lesson.exercises.lastIndex))
        }
    }

    private fun record(running: LessonUiState.Running, verdict: Verdict?) {
        if (running.inRetry) return
        val ex = running.exercise
        outcomes.removeAll { it.index == running.index }
        outcomes += ExerciseOutcome(
            index = running.index,
            exerciseId = ex.id,
            type = ExerciseTypes.of(ex),
            verdict = if (ex.scored) verdict else null,
        )
    }

    /** Learner answered: record and show feedback. */
    fun answer(feedback: Feedback) {
        val running = _state.value as? LessonUiState.Running ?: return
        if (running.feedback != null) return
        if (feedback.guesses.isNotEmpty() && !running.lesson.timed && !isCheck) {
            container.appScope.launch { container.words.record(feedback.guesses.first()) }
            viewModelScope.launch {
                val checked = withGrammar(running, feedback)
                val now = _state.value as? LessonUiState.Running ?: return@launch
                if (now.step == running.step && now.feedback == null) answer(checked)
            }
            return
        }
        val index = running.index
        // Timed papers and test-out checks are scored as first attempts only.
        val typed = canOverride(running.exercise) && !running.lesson.timed && !isCheck &&
            running.exercise !is SpeakRepeat && running.exercise !is SpeakRespond && running.exercise !is Conjugation
        if (SecondChance.offered(feedback.verdict == Verdict.WRONG, typed, running.inRetry, index in triedAgain)) {
            // Prompt first: hold the answer back and let the learner try once more.
            hold(running, feedback)
            return
        }
        val second = index in triedAgain && !running.inRetry
        val settled = if (second && feedback.verdict == Verdict.CORRECT) {
            feedback.copy(verdict = Verdict.ALMOST, note = "Right on the second try. It counts as almost.")
        } else {
            feedback
        }
        settle(running, settled)
    }

    /**
     * A free spoken answer with its one grammar slip named. What the lesson teaches and the learner
     * clearly said wrong makes a right answer "almost"; anything else is only pointed out.
     */
    private suspend fun withGrammar(running: LessonUiState.Running, feedback: Feedback): Feedback {
        val heard = feedback.copy(guesses = emptyList())
        val topics = running.lesson.exercises.filterIsInstance<GrammarNote>().mapNotNull { it.topic }.toSet()
        val slip = withTimeoutOrNull(EXPLAIN_MILLIS) { container.dictionary.spokenSlip(feedback.guesses, topics) } ?: return heard
        val caps = slip.counts && feedback.verdict == Verdict.CORRECT
        val lead = if (caps) "Message understood. One thing" else "One thing to look at"
        return heard.copy(
            verdict = if (caps) Verdict.ALMOST else feedback.verdict,
            slip = "$lead: “${slip.note.quote}”. ${slip.note.message}",
        )
    }

    /** The learner's answer beside the expected one; null when there is nothing to compare or they are too far apart. */
    private fun compare(feedback: Feedback): AnswerDiff? {
        if (feedback.verdict == Verdict.CORRECT) return null
        return AnswerDiff.of(feedback.given ?: return null, feedback.target ?: return null).takeIf(MistakeExplainer::comparable)
    }

    /** What went wrong in [diff]; for a dictation only what concerns the spelling. */
    private suspend fun explain(diff: AnswerDiff?, dictation: Boolean): List<Correction> {
        if (diff == null) return emptyList()
        // On the very first use the dictionary may still be unpacking: better no reason than a long wait.
        val all = withTimeoutOrNull(EXPLAIN_MILLIS) { container.dictionary.explain(diff) }.orEmpty()
        return if (dictation) all.filter { it.kind == ErrorKind.SPELLING } else all
    }

    /** Keeps the answer back and points at the word that is wrong, or gives a general hint when it can't. */
    private fun hold(running: LessonUiState.Running, feedback: Feedback) {
        val index = running.index
        val diff = compare(feedback)
        val held = feedback.copy(compared = diff)
        val hint = SecondChance.hint(hintTarget(running.exercise, feedback))
        firstTries[index] = held
        _state.value = running.copy(
            feedback = Feedback(verdict = Verdict.WRONG, note = hint.takeIf { diff == null }, held = held, compared = diff),
        )
        if (diff == null) return
        viewModelScope.launch {
            val corrections = explain(diff, feedback.dictation)
            firstTries[index] = held.copy(corrections = corrections)
            showOn(running.step) { shown ->
                if (shown.held == null) shown
                else shown.copy(note = hint.takeIf { corrections.isEmpty() }, corrections = corrections, held = held.copy(corrections = corrections))
            }
        }
    }

    /** Changes the feedback on screen, unless the learner has moved on from [step]. */
    private fun showOn(step: Int, change: (Feedback) -> Feedback) {
        val now = _state.value as? LessonUiState.Running ?: return
        val shown = now.feedback ?: return
        if (now.step == step) _state.value = now.copy(feedback = change(shown))
    }

    /** What the hint describes: the word for a gap, otherwise the whole expected answer. */
    private fun hintTarget(exercise: Exercise, feedback: Feedback): String? =
        if (exercise is GapFill) exercise.answers.firstOrNull() ?: feedback.expected else feedback.expected

    /** Notes what went well for the session's closing screen. */
    private fun noteSuccess(running: LessonUiState.Running, feedback: Feedback) {
        val exercise = running.exercise
        val spokenLine = when (exercise) {
            is SpeakRepeat -> exercise.text
            is Shadow -> exercise.text
            else -> null
        }
        GuidedSessionHolder.note { log ->
            var next = log
            if (spokenLine != null) next = next.withLine(spokenLine)
            if (feedback.verdict == Verdict.CORRECT) {
                val own = when {
                    exercise is SpeakRepeat -> exercise.text
                    exercise is Translate && !exercise.fromItalian -> feedback.given ?: feedback.expected
                    exercise is SentenceBuild -> feedback.expected ?: feedback.given
                    else -> null
                }
                if (own != null) next = next.withSaid(own, aloud = exercise is SpeakRepeat)
                // Right today after being missed on an earlier day: only the rounds made of old misses show that.
                val italian = exercise !is Translate || !exercise.fromItalian
                if (italian && !running.inRetry && isPractice && (isErrors || lessonId == Practice.WEAK_LESSON_ID)) {
                    (feedback.expected ?: feedback.target)?.let { next = next.withLearned(it) }
                }
            }
            next
        }
    }

    private fun settle(running: LessonUiState.Running, feedback: Feedback) {
        GuidedSessionHolder.touch()
        record(running, feedback.verdict)
        if (!running.inRetry) feedback.share?.let { shares[running.index] = it }
        noteSuccess(running, feedback)
        val diff = feedback.compared ?: compare(feedback)
        val first = firstTries[running.index].takeIf { !running.inRetry && feedback.verdict != Verdict.WRONG }
        // The mistake to remember: this answer, or the first try when the second one put it right.
        val slip = if (feedback.verdict == Verdict.WRONG) feedback.copy(compared = diff) else first
        val home = homeOf(running)
        val kind = if (home != null && slip != null) kindOf(slip) else null
        _state.value = running.copy(
            feedback = feedback.copy(
                errorKind = kind,
                compared = diff,
                explanation = feedback.explanation ?: running.exercise.explanation,
                canOverride = feedback.verdict != Verdict.CORRECT && canOverride(running.exercise) && !running.lesson.timed,
                sayIt = sayable(running.exercise, feedback).takeIf { running.speechEnabled },
            ),
        )
        noted = emptyList()
        settling = saving.launch {
            val reasons = feedback.corrections.ifEmpty { explain(diff, feedback.dictation) }
            val slipReasons = if (slip === first && first != null) first.corrections.ifEmpty { explain(first.compared, first.dictation) } else reasons
            val named = if (home == null || slip == null || slip.dictation) null else slipReasons.firstOrNull()?.kind ?: kind
            val notes = if (named == null || slip == null) emptyList() else slipReasons.map { MistakeNotebook.note(it, slip.target.orEmpty(), LocalDate.now().toEpochDay(), fixed = slip === first) }
            val shownReasons = if (bookExplains(running.exercise, feedback)) emptyList() else reasons.ifEmpty { slipReasons }
            showOn(running.step) { if (it.verdict == feedback.verdict) it.copy(errorKind = named, corrections = shownReasons) else it }
            if (named == null || home == null) return@launch
            noted = notes
            container.settings.logError(ErrorEntry(named, home.first, home.second, LocalDate.now().toEpochDay()))
            container.mistakes.add(notes)
        }
    }

    /** "Fix the mistake", handed back as it was: the exercise's own explanation is about exactly this slip. */
    private fun bookExplains(exercise: Exercise, feedback: Feedback): Boolean =
        exercise is ErrorCorrection && !exercise.explanation.isNullOrBlank() && feedback.given?.trim() == exercise.sentence.trim()

    /** Lesson and exercise a mistake is logged under; null when it is not (re-ask rounds, timed papers, checks, the errors round). */
    private fun homeOf(running: LessonUiState.Running): Pair<String, Int>? {
        if (running.inRetry || running.lesson.timed || isCheck || isErrors || again.getOrNull(running.index) != null) return null
        // Practice rounds store the exercise under its home lesson, so a drill can find it again.
        return if (isPractice) origins.getOrNull(running.index)?.let { it.lessonId to it.exerciseIndex } else lessonId to running.index
    }

    /** The kind of a wrong typed answer as far as the words alone show it. */
    private fun kindOf(slip: Feedback): ErrorKind? {
        if (slip.dictation) return null
        return ErrorClassifier.classify(slip.given ?: return null, slip.target ?: return null) ?: slip.corrections.firstOrNull()?.kind
    }

    /** "Try again": the same exercise, clean, with the answer still hidden. */
    fun tryAgain() {
        val running = _state.value as? LessonUiState.Running ?: return
        if (running.feedback?.held == null) return
        triedAgain += running.index
        _state.value = running.copy(feedback = null, step = ++steps)
    }

    /** "Show answer": gives up the second try and shows the held feedback. */
    fun showAnswer() {
        val running = _state.value as? LessonUiState.Running ?: return
        val held = running.feedback?.held ?: return
        triedAgain += running.index
        settle(running, held)
    }

    /**
     * "My answer was right": the stored answers cannot list every correct wording, and the
     * speech recogniser mishears. Counts the current answer as correct.
     */
    fun overrideCorrect() {
        val running = _state.value as? LessonUiState.Running ?: return
        val feedback = running.feedback?.takeIf { it.canOverride } ?: return
        record(running, Verdict.CORRECT)
        // It was not a mistake after all: take it out of "I tuoi errori" again.
        if (feedback.errorKind != null) {
            saving.launch {
                // Logged a moment after the answer: let that finish, then undo it.
                settling?.join()
                container.settings.dropLastError()
                container.mistakes.remove(noted)
            }
        } else {
            settling?.cancel()
        }
        _state.value = running.copy(
            feedback = feedback.copy(verdict = Verdict.CORRECT, note = "Counted as correct.", canOverride = false, errorKind = null, compared = null, corrections = emptyList()),
        )
    }

    /** Exercises without a feedback step (grammar note, flashcard rating, skip). */
    fun recordAndContinue(verdict: Verdict?) {
        val running = _state.value as? LessonUiState.Running ?: return
        record(running, verdict)
        advance(running)
    }

    fun onFlashcardSeen(card: Flashcard) {
        if (isPractice) return
        saving.launch { container.learning.addFlashcard(unitId, lessonId, card, runCatching { container.content.unit(unitId) }.getOrNull()) }
    }

    fun next() {
        val running = _state.value as? LessonUiState.Running ?: return
        advance(running)
    }

    private fun advance(running: LessonUiState.Running) {
        if (running.inRetry) {
            // Still wrong: once more at the end of the round, up to MAX_RETRIES times per item.
            val again = running.feedback?.verdict == Verdict.WRONG &&
                (retryCount[running.index] ?: 0) < MAX_RETRIES
            if (again) {
                retryCount[running.index] = (retryCount[running.index] ?: 0) + 1
                retryQueue.addLast(running.index)
            }
            showNextRetry(running)
            return
        }
        val nextIndex = running.index + 1
        saveCheckpoint(running, nextIndex)
        keepPracticeAnswer(running.index)
        if (nextIndex < running.lesson.exercises.size) {
            _state.value = running.copy(index = nextIndex, feedback = null, step = ++steps)
            return
        }
        startRetryOrFinish(running)
    }

    /** After the last exercise: re-ask what was missed, so each item is got right once before leaving. */
    private fun startRetryOrFinish(running: LessonUiState.Running) {
        retryQueue.clear()
        retryCount.clear()
        outcomes.sortedBy { it.index }
            .filter { it.verdict == Verdict.WRONG }
            .filter { o -> running.lesson.exercises.getOrNull(o.index)?.let(WeakSpots::isRetryable) == true }
            .forEach { retryQueue.addLast(it.index) }
        showNextRetry(running)
    }

    private fun showNextRetry(running: LessonUiState.Running) {
        val index = retryQueue.removeFirstOrNull()
        if (index == null) {
            finish(running)
            return
        }
        _state.value = running.copy(index = index, feedback = null, step = ++steps, retryLeft = retryQueue.size + 1)
    }

    /** Each answer of a round counts as it is given, so leaving halfway loses none of them. */
    private fun keepPracticeAnswer(index: Int) {
        if (!isPractice) return
        val spot = origins.getOrNull(index) ?: return
        val verdict = outcomes.firstOrNull { it.index == index }?.verdict
        // One left out counts as asked, or the same two would come up every day.
        again.getOrNull(index)?.let { kept ->
            container.appScope.launch { container.sayAgain.answered(kept.go, verdict == Verdict.CORRECT, LocalDate.now().toEpochDay()) }
            return
        }
        if (verdict != null) container.appScope.launch { container.learning.recordPractice(listOf(spot to verdict)) }
    }

    private fun saveCheckpoint(running: LessonUiState.Running, nextIndex: Int) {
        if (isPractice) return
        val saved = LessonCheckpoint(
            unitId = unitId,
            lessonId = lessonId,
            index = nextIndex,
            verdicts = outcomes.associate { it.index to it.verdict },
            elapsedSeconds = clock?.elapsedSeconds(SystemClock.elapsedRealtime()) ?: 0,
            shares = shares.toMap(),
            savedDay = LocalDate.now().toEpochDay(),
        )
        checkpoint = saved
        container.appScope.launch { container.settings.saveLessonCheckpoint(saved) }
    }

    private fun finish(running: LessonUiState.Running) {
        val examSeconds = clock?.elapsedSeconds(SystemClock.elapsedRealtime())
        saving.launch {
            val scored = outcomes.filter { o -> running.lesson.exercises.getOrNull(o.index)?.scored == true }
            var next: kotlin.Pair<CourseUnit, Lesson>? = null
            var checkPassed: Boolean? = null
            var marks: List<MockResult> = emptyList()
            if (isPractice) {
                if (isMix) container.settings.markMixDone(LocalDate.now().toEpochDay())
                if (isSpeak) container.settings.markSpeakDone(LocalDate.now().toEpochDay())
                if (isCheck) {
                    val ok = LevelCheck.passed(
                        scored.count { it.verdict == Verdict.CORRECT },
                        scored.count { it.verdict == Verdict.ALMOST },
                        scored.size,
                    )
                    checkPassed = ok
                    if (ok) container.learning.markUnitsKnown(checkUnits)
                }
            } else {
                container.learning.completeLesson(running.unit, running.lesson.id, outcomes.toList())
                marks = MockMarks.mark(
                    running.lesson,
                    LocalDate.now().toEpochDay(),
                    outcomes.associate { it.index to (shares[it.index] ?: MockMarks.share(it.verdict)) },
                )
                if (marks.isNotEmpty()) container.mocks.record(marks)
                checkpoint = null
                container.settings.clearLessonCheckpoint(lessonId)
                val content = container.content.load()
                val completed = container.learning.completedLessonIds.first() + running.lesson.id
                val settings = container.settings.current()
                // Prefer the next lesson in this unit (works for remedial units too), then the main path.
                val inUnit = running.unit.lessons.firstOrNull { it.id !in completed }
                next = if (inUnit != null) {
                    running.unit to inUnit
                } else {
                    withContext(Dispatchers.Default) {
                        CourseProgress(content.course, content.units, completed, settings.unlockAllUnits, settings.startLevel).nextLesson()
                    }
                }
            }
            _state.value = LessonUiState.Finished(
                unit = running.unit,
                lesson = running.lesson,
                summary = LessonSummary(
                    correct = scored.count { it.verdict == Verdict.CORRECT },
                    almost = scored.count { it.verdict == Verdict.ALMOST },
                    wrong = scored.count { it.verdict == Verdict.WRONG },
                    skipped = scored.count { it.verdict == null },
                    nextUnitId = next?.first?.id,
                    nextLessonId = next?.second?.id,
                    nextLessonTitle = next?.second?.title,
                ),
                practice = isPractice,
                examSeconds = examSeconds,
                examLimitSeconds = clock?.limitSeconds,
                checkPassed = checkPassed,
                marks = marks,
                speechEnabled = running.speechEnabled,
            )
        }
    }

    companion object {
        /** How often a missed item is re-asked in the end-of-lesson round if it is missed again. */
        const val MAX_RETRIES = 2
        private const val SAY_AGAIN_ID = "say_again"
        private const val EXPLAIN_MILLIS = 1500L

        /** The Italian answer to repeat aloud after a written exercise, if it has one. */
        fun sayable(exercise: Exercise, feedback: Feedback): String? = when (exercise) {
            is GapFill -> feedback.expected?.let { SpeakableText.gapPart(exercise.sentence, it) }
            is Transform, is ErrorCorrection, is ListenTranscribe, is Conjugation, is SentenceBuild ->
                feedback.expected
            is Translate -> feedback.expected.takeIf { !exercise.fromItalian }
            else -> null
        }?.takeIf { it.isNotBlank() }
            // A cue in brackets, "(piovere)", is for the eye: it is neither said nor recorded (render_pack.py).
            ?.let { SpeakableText.forCard(it) }

        /** Typed and spoken answers, where a correct answer can be marked wrong. */
        fun canOverride(exercise: Exercise): Boolean = when (exercise) {
            is GapFill, is Translate, is Transform, is ErrorCorrection, is ListenTranscribe,
            is SpeakRepeat, is SpeakRespond, is Conjugation,
            -> true
            else -> false
        }

        fun factory(container: AppContainer, unitId: String, lessonId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { LessonViewModel(container, unitId, lessonId) }
            }
    }
}
