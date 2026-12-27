package com.gleaped.italianlearning.ui.lesson

import com.gleaped.italianlearning.ui.components.BEGINNER_LEVELS
import com.gleaped.italianlearning.ui.components.LocalWordLookup
import androidx.compose.runtime.CompositionLocalProvider
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.domain.progress.MockResult
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.feedback.FeedbackReasons
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.domain.practice.RuleCheck
import com.gleaped.italianlearning.domain.practice.ListeningStrategy
import com.gleaped.italianlearning.content.ListenChoose
import androidx.compose.runtime.mutableStateListOf
import android.os.SystemClock
import com.gleaped.italianlearning.domain.practice.Practice
import com.gleaped.italianlearning.domain.progress.ExamClock
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableIntStateOf
import com.gleaped.italianlearning.domain.speech.QuietSpeech
import com.gleaped.italianlearning.domain.speech.SoundHint
import com.gleaped.italianlearning.domain.speech.SpokenWord
import com.gleaped.italianlearning.domain.speech.SpokenWords
import com.gleaped.italianlearning.speech.SpeechCapture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.gleaped.italianlearning.ui.components.Loading
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gleaped.italianlearning.content.reference.GrammarReference
import com.gleaped.italianlearning.content.reference.ReferenceParser
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.ItalianExample
import com.gleaped.italianlearning.ui.components.RichText
import com.gleaped.italianlearning.ui.components.highlightColor
import com.gleaped.italianlearning.ui.components.inlineMarkup
import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.content.GrammarNote
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.produceState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(
    unitId: String,
    lessonId: String,
    onClose: () -> Unit,
    onOpenLesson: (unitId: String, lessonId: String) -> Unit,
    onReview: () -> Unit,
    onOpenRule: (topicId: String) -> Unit = {},
    sessionNextLabel: String? = null,
    onSessionNext: () -> Unit = {},
    onSessionPause: () -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: LessonViewModel = viewModel(factory = LessonViewModel.factory(container, unitId, lessonId))
    val reference by produceState<GrammarReference?>(null, container) { value = container.reference.load() }
    val ruleFor: (com.gleaped.italianlearning.content.GrammarNote) -> RuleLink? = remember(reference, unitId) {
        { note: com.gleaped.italianlearning.content.GrammarNote ->
            reference?.let { ReferenceParser.topicForNote(it, unitId, note) }
                ?.let { topic -> RuleLink(topic.title) { onOpenRule(topic.id) } }
        }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmExit by remember { mutableStateOf(false) }

    // Within the day's session the learner has already said go: no title page, except before a timed paper.
    val intro = state as? LessonUiState.Intro
    val straightIn = intro != null && sessionNextLabel != null && !intro.lesson.timed
    LaunchedEffect(straightIn) { if (straightIn) vm.start(resume = intro?.resumeStep != null) }

    val running = state is LessonUiState.Running
    BackHandler(enabled = running) { confirmExit = true }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Leave this lesson?") },
            text = {
                Text(
                    if (vm.isPractice) {
                        "What you answered is kept. A new round is ready whenever you like."
                    } else {
                        "Your place is saved. You can pick up where you left off, or start again."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    container.tts.stop()
                    onClose()
                }) { Text("Leave") }
            },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep going") } },
        )
    }

    val primaryAction = remember { PrimaryActionState() }

    PrimaryActionHost(primaryAction) {
        Scaffold(
            // Edge-to-edge: the window is not resized for the keyboard, so pad for it here. The
            // exercise column and the feedback bar then always end at the top of the keyboard.
            modifier = Modifier.imePadding(),
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        // In the day's session the strip above already has Skip and Stop: one way out is enough.
                        if (!running || sessionNextLabel == null) IconButton(onClick = {
                            when {
                                running -> confirmExit = true
                                // A finished step of a guided session counts as done, even when closed.
                                state is LessonUiState.Finished && sessionNextLabel != null -> onSessionPause()
                                else -> onClose()
                            }
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close lesson")
                        }
                    },
                    title = {
                        when (val s = state) {
                            is LessonUiState.Running -> Row(
                                Modifier.fillMaxWidth().padding(end = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ProgressBar(progress = { s.progress }, modifier = Modifier.weight(1f))
                                s.clock?.let { ExamCountdown(it) }
                            }
                            is LessonUiState.Finished -> Text(s.lesson.title)
                            is LessonUiState.Intro -> Text(s.unit.title, style = MaterialTheme.typography.titleMedium)
                            else -> Text("")
                        }
                    },
                )
            },
            bottomBar = {
                val s = state
                when {
                    s is LessonUiState.Running && s.feedback != null ->
                        FeedbackPanel(
                            s.feedback,
                            onContinue = vm::next,
                            onOverride = vm::overrideCorrect,
                            onTryAgain = vm::tryAgain,
                            onShowAnswer = vm::showAnswer,
                            ruleOf = { id -> reference?.topic(id)?.let { topic -> RuleLink(topic.title) { onOpenRule(topic.id) } } },
                        )
                    s is LessonUiState.Running -> PrimaryActionBar(primaryAction)
                    s is LessonUiState.Intro && !straightIn -> StartBar(
                        resumeStep = s.resumeStep,
                        onStart = { vm.start() },
                        onResume = { vm.start(resume = true) },
                    )
                    else -> Unit
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (val s = state) {
                    LessonUiState.Loading -> Loading(Modifier.align(Alignment.Center))
                    is LessonUiState.Error -> Column(
                        Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(s.message, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onClose) { Text("Back") }
                    }
                    is LessonUiState.Intro -> if (!straightIn) IntroView(s)
                    is LessonUiState.Running -> {
                        val exam = s.lesson.timed
                        val lookup = LocalWordLookup.current
                        CompositionLocalProvider(LocalExamConditions provides exam, LocalWordLookup provides lookup.takeIf { !exam }) {
                            RunningLesson(s, vm, ruleFor)
                        }
                    }
                    is LessonUiState.Finished -> SummaryView(
                        s,
                        onClose = onClose,
                        onNext = { u, l -> onOpenLesson(u, l) },
                        onReview = onReview,
                        sessionNextLabel = sessionNextLabel,
                        onSessionNext = onSessionNext,
                        onSessionPause = onSessionPause,
                    )
                }
            }
        }
    }
}

@Composable
private fun RunningLesson(s: LessonUiState.Running, vm: LessonViewModel, ruleFor: (com.gleaped.italianlearning.content.GrammarNote) -> RuleLink?) {
    val actions = remember(vm, ruleFor) {
        ExerciseActions(
            answer = vm::answer,
            continueWith = vm::recordAndContinue,
            flashcardSeen = vm::onFlashcardSeen,
            ruleFor = ruleFor,
        )
    }
    // The listening strategy cycle: questions first, then listen, then the transcript at the end.
    val listenGroup = remember(s.lesson, s.index, s.inRetry) {
        if (s.inRetry) null else ListeningStrategy.group(s.lesson.exercises, s.index)
    }
    val primed = remember(s.lesson.id) { mutableStateListOf<Int>() }
    key(s.step) {
        val scroll = rememberScrollState()
        LaunchedEffect(s.feedback != null) {
            if (s.feedback != null) scroll.animateScrollTo(scroll.maxValue)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = ReadableWidth),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val earlierRules = remember(s.lesson, s.index, s.inRetry) {
                (if (s.inRetry) s.lesson.exercises else s.lesson.exercises.take(s.index)).filterIsInstance<GrammarNote>()
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (s.inRetry) {
                        "Riproviamo  ·  ${s.retryLeft} to get right"
                    } else {
                        listOfNotNull(stageLabel(s.exercise.stage, s.unit.level), "${s.index + 1}\u00A0of\u00A0${s.lesson.exercises.size}").joinToString("  ·  ")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (earlierRules.isNotEmpty() && s.exercise !is GrammarNote) {
                    var showRules by remember { mutableStateOf(false) }
                    TextButton(onClick = { showRules = true }) { Text("See the rule") }
                    if (showRules) RuleRecallSheet(earlierRules, onDismiss = { showRules = false })
                }
                FlagExerciseButton(
                    unitId = s.unit.id,
                    lessonId = s.lesson.id,
                    index = s.index,
                    exerciseId = s.exercise.id,
                    type = ExerciseTypes.of(s.exercise),
                )
            }
            if (s.exercise is GrammarNote && s.unit.level in BEGINNER_LEVELS) LookupHint()
            // Mixed rounds have no level of their own, so they follow the learner's.
            val learner = rememberLearnerLevel()
            InstructionText(s.exercise, s.unit.level.takeIf { it in StartLevel.LEVEL_ORDER } ?: learner)
            val group = listenGroup
            if (group != null && s.index == group.first && group.first !in primed && s.feedback == null) {
                PreListenCard(
                    questions = group.mapNotNull { (s.lesson.exercises[it] as? ListenChoose)?.question },
                    onReady = { primed += group.first },
                )
            } else {
                ExerciseView(
                    exercise = s.exercise,
                    answered = s.feedback != null,
                    autoPlay = s.autoPlay,
                    speechEnabled = s.speechEnabled,
                    actions = actions,
                    revealTranscript = group == null,
                    followUp = !s.lesson.timed,
                )
                if (group != null && s.index == group.last && s.feedback != null) {
                    TranscriptCard(group.mapNotNull { s.lesson.exercises[it] as? ListenChoose })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Time left on a timed paper. It only informs: when the time is up the paper can still be finished. */
@Composable
private fun ExamCountdown(clock: ExamClock) {
    var remaining by remember(clock) { mutableIntStateOf(clock.remainingSeconds(SystemClock.elapsedRealtime())) }
    LaunchedEffect(clock) {
        while (true) {
            remaining = clock.remainingSeconds(SystemClock.elapsedRealtime())
            delay(1000)
        }
    }
    val late = remaining <= 0
    Text(
        if (late) "Tempo scaduto" else ExamClock.format(remaining),
        style = MaterialTheme.typography.labelLarge,
        color = when {
            late || remaining <= 300 -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

/** Verdict, answer, why and "say it"; at most about half the screen (it scrolls inside beyond that), so the buttons always show. */
@Composable
private fun FeedbackPanel(
    feedback: Feedback,
    onContinue: () -> Unit,
    onOverride: () -> Unit,
    onTryAgain: () -> Unit = {},
    onShowAnswer: () -> Unit = {},
    ruleOf: (topicId: String) -> RuleLink? = { null },
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    Surface(color = verdictColor(feedback.verdict), tonalElevation = 2.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(
                Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FeedbackBody(feedback, ruleOf)
                feedback.sayIt?.let { SayIt(it) }
            }
            if (feedback.held != null) {
                Button(onClick = onTryAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Try again", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(
                    onClick = onShowAnswer,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                ) { Text("Show the answer") }
                return@Column
            }
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("Continua", style = MaterialTheme.typography.titleMedium)
            }
            if (feedback.canOverride) {
                TextButton(
                    onClick = onOverride,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                ) { Text("My answer was right") }
            }
        }
    }
}

/**
 * "Say it": the correct answer is played, then the learner repeats it into the microphone
 * and sees which words came through. Practice only; it never changes the score.
 */
@Composable
private fun SayIt(text: String) {
    val container = LocalAppContainer.current
    val tts = container.tts
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    // Not offered while "can't talk now" is on.
    if (QuietSpeech.active(settings?.quietSpeechUntilMillis ?: 0L, System.currentTimeMillis())) return
    var open by remember(text) { mutableStateOf(false) }
    var words by remember(text) { mutableStateOf<List<SpokenWord>?>(null) }
    var hint by remember(text) { mutableStateOf<String?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    if (unavailable) return
    if (!open) {
        OutlinedButton(
            onClick = {
                open = true
                tts.speak(text)
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) { Text("Listen and say it") }
        return
    }
    words?.let { marked ->
        MarkedSentence(marked, style = MaterialTheme.typography.titleMedium)
        Text(
            if (SpokenWords.allHeard(marked)) "Bene! Every word came through." else "Say the underlined words again.",
            style = MaterialTheme.typography.bodySmall,
        )
        hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
    SpeechCapture(
        enabled = true,
        onResult = { alternatives ->
            val best = SpokenWords.best(alternatives, text)
            words = SpokenWords.mark(best, text)
            hint = SoundHint.of(best, text)
        },
        expected = text,
        onUnavailable = { unavailable = true },
    )
    if (words != null) CompareTake(text)
}

/** Widest text column in lessons: about 60 characters per line on tablets and in landscape. */
val ReadableWidth = 640.dp

fun stageLabel(stage: String?, level: String? = null): String? = when (stage?.lowercase()) {
    "warmup" -> if (level in BEGINNER_LEVELS) "Riscaldamento (warm-up)" else "Riscaldamento"
    "learn" -> "La regola"
    "practise", "practice" -> "Pratica"
    "use" -> "Usalo"
    else -> null
}

@Composable
private fun StartBar(resumeStep: Int?, onStart: () -> Unit, onResume: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (resumeStep != null) {
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Continua dal passo $resumeStep", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Start again") }
            } else {
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Inizia", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Intro screen: lesson title, the goal in one line, how long it takes. */
@Composable
private fun IntroView(s: LessonUiState.Intro) {
    val lesson = s.lesson
    val steps = lesson.exercises.size
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .widthIn(max = ReadableWidth),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(lesson.title, style = MaterialTheme.typography.headlineMedium)
        val goal = lesson.goal.ifBlank { s.unit.objective }
        if (goal.isNotBlank()) {
            Text(goal, style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            if (lesson.timed) "Timed: ${lesson.minutes} minutes · $steps steps" else "About ${lesson.minutes} minutes · $steps steps",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (lesson.timed) {
            Text(
                "The clock starts when you do and keeps running as in the exam, also if you leave the app. " +
                    "When the time is up you are told, and you can still finish. " +
                    "If you stop and come back later, the time you used is remembered.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val stages = lesson.exercises.mapNotNull { stageLabel(it.stage) }.distinct()
        // A mix of questions from several lessons has no order of its own.
        if (stages.size > 1 && RuleCheck.topicOf(lesson.id) == null) {
            Text(stages.joinToString("  →  "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** The lesson's rule cards so far, in a sheet over the current exercise. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleRecallSheet(notes: List<GrammarNote>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            notes.forEach { note ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (note.title.isNotBlank()) Text(note.title, style = MaterialTheme.typography.titleLarge)
                    RichText(note.body)
                    note.examples.forEach { ex ->
                        ItalianExample(ex.it, style = MaterialTheme.typography.bodyLarge)
                        if (ex.en.isNotBlank()) Text(ex.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Verdict, note, expected answer and explanation; shared by lessons and challenges. */
@Composable
fun FeedbackBody(feedback: Feedback, ruleOf: (topicId: String) -> RuleLink? = { null }) {
    val compared = feedback.compared
    val wrong = SpanStyle(color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            verdictTitle(feedback.verdict),
            style = MaterialTheme.typography.titleMedium,
            // Read out when it appears, and a place to jump to.
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        feedback.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        // The learner's own words come first, with the wrong ones marked.
        if (compared != null) {
            Column {
                Text("You wrote", style = MaterialTheme.typography.labelMedium)
                LookupText(marked(compared.given, compared.givenMarks, wrong), style = MaterialTheme.typography.bodyLarge)
            }
        }
        // Held for a second try: point at the problem, keep the answer back.
        if (feedback.held != null) {
            feedback.corrections.map { it.nudge }.distinct().forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        // The bare kind of slip, only where nothing better can be said about it.
        feedback.errorKind?.takeIf { feedback.held == null && feedback.verdict == com.gleaped.italianlearning.domain.grading.Verdict.WRONG && compared == null }?.let { kind ->
            Text(
                "${kind.italian} · ${kind.tip}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        val showExpected = feedback.expected != null &&
            (feedback.verdict != com.gleaped.italianlearning.domain.grading.Verdict.CORRECT || feedback.expectedLabel != "Answer")
        val spoken = feedback.spoken
        if (spoken != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MarkedSentence(spoken, Modifier.weight(1f), MaterialTheme.typography.titleMedium)
                SpeakerButton(feedback.expected ?: spoken.joinToString(" ") { it.text }, second = feedback.secondVoice)
            }
            if (!SpokenWords.allHeard(spoken) && feedback.soundHint == null) {
                Text("The underlined words were not heard. Listen and say them again.", style = MaterialTheme.typography.bodySmall)
            }
        } else if (showExpected) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(feedback.expectedLabel, style = MaterialTheme.typography.labelMedium)
                    if (compared != null) {
                        LookupText(marked(compared.expected, compared.expectedMarks, SpanStyle(fontWeight = FontWeight.Bold)), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        LookupText(feedback.expected.orEmpty(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    }
                }
                SpeakerButton(feedback.expected.orEmpty(), second = feedback.secondVoice)
            }
        }
        // One line on the grammar, or else one on the sound: never both.
        (feedback.slip ?: feedback.soundHint)?.let { LookupText(it, style = MaterialTheme.typography.bodyMedium) }
        // One reason at a glance; the others, the explanation and the rule wait behind "Why?".
        val reasons = FeedbackReasons.of(
            whys = if (feedback.held == null) feedback.corrections.map { it.why } else emptyList(),
            explanation = feedback.explanation,
            right = feedback.verdict == com.gleaped.italianlearning.domain.grading.Verdict.CORRECT,
        )
        val rule = if (feedback.held == null) feedback.corrections.firstNotNullOfOrNull { c -> c.topicId?.let(ruleOf) } else null
        var more by remember(feedback.verdict, feedback.expected, feedback.given) { mutableStateOf(false) }
        reasons.shown?.let { LookupText(it, style = MaterialTheme.typography.bodyMedium) }
        if (!more && (reasons.more.isNotEmpty() || rule != null)) {
            TextButton(
                onClick = { more = true },
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            ) { Text(if (reasons.shown == null) "Why?" else "More", textDecoration = TextDecoration.Underline) }
        }
        if (more) {
            reasons.more.forEach { LookupText(it, style = MaterialTheme.typography.bodyMedium) }
            rule?.let {
                TextButton(
                    onClick = it.open,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                ) { Text("The rule: ${it.title}", textDecoration = TextDecoration.Underline) }
            }
        }
    }
}

/** [text] with the words at [ranges] in [style]. */
private fun marked(text: String, ranges: List<IntRange>, style: SpanStyle): AnnotatedString = buildAnnotatedString {
    append(text)
    ranges.forEach { addStyle(style, it.first, it.last + 1) }
}

/** Time used against the limit, and the points of each part. */
@Composable
private fun ExamResult(usedSeconds: Int, limitSeconds: Int, percent: Int?, marks: List<MockResult>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("La prova in numeri", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            val over = usedSeconds - limitSeconds
            Text(
                "Time: ${ExamClock.format(usedSeconds)} of ${ExamClock.format(limitSeconds)}" +
                    if (over > 0) " (${ExamClock.format(over)} over)" else "",
                style = MaterialTheme.typography.bodyLarge,
            )
            marks.forEach { m ->
                Text("${m.part.italian}, ${m.part.english.lowercase()}: ${m.points} of ${m.part.max}", style = MaterialTheme.typography.bodyLarge)
            }
            if (marks.isEmpty() && percent != null) {
                Text("Score on the marked items: $percent%", style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                "Marked by task, as the CELI does, and turned into its points. Writing counts what you ticked yourself, so read it as a guide.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A recording of fewer words is over before there is anything to tell. */
private const val WORTH_TELLING = 50

@Composable
private fun SummaryView(
    s: LessonUiState.Finished,
    onClose: () -> Unit,
    onNext: (String, String) -> Unit,
    onReview: () -> Unit,
    sessionNextLabel: String? = null,
    onSessionNext: () -> Unit = {},
    onSessionPause: () -> Unit = {},
) {
    val sum = s.summary
    val total = sum.correct + sum.almost + sum.wrong
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val mix = s.practice && s.lesson.id == Practice.MIX_LESSON_ID
        Text(
            if (s.practice) "Fatto!" else if (s.lesson.timed) "Prova completata!" else "Lezione completata!",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(s.lesson.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (s.lesson.takeaway.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Da ricordare", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    LookupText(inlineMarkup(s.lesson.takeaway, highlightColor()), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (total > 0) {
            Text("${sum.correct} correct · ${sum.almost} almost · ${sum.wrong} to revisit", style = MaterialTheme.typography.bodyLarge)
            val pct = (sum.correct + sum.almost * 0.5) / total
            Text(
                when {
                    pct >= 0.9 -> "Eccellente! Almost nothing slipped."
                    pct >= 0.7 -> "Molto bene! Solid work."
                    pct >= 0.5 -> "Bene! A little review will make it stick."
                    s.practice -> "Good effort. These will come back tomorrow for another go."
                    else -> "Good effort. The items you missed come back tomorrow in Pratica, under I tuoi errori (your mistakes)."
                },
                textAlign = TextAlign.Center,
            )
        }
        if (sum.skipped > 0) {
            Text("${sum.skipped} skipped", style = MaterialTheme.typography.bodySmall)
        }
        if (s.examSeconds != null && s.examLimitSeconds != null) {
            ExamResult(s.examSeconds, s.examLimitSeconds, ExamClock.percent(sum.correct, sum.almost, sum.wrong), s.marks)
        }
        // The long turn: a text just read is worth telling.
        val told = remember(s.lesson) { s.lesson.exercises.filterIsInstance<Reading>().firstOrNull() }
        val learner = rememberLearnerLevel()
        val ready = learner != null && StartLevel.LEVEL_ORDER.indexOf(learner) >= StartLevel.LEVEL_ORDER.indexOf("B1")
        val heard = remember(s.lesson) {
            s.lesson.exercises.filterIsInstance<ListenChoose>().map { it.audioText }.maxByOrNull { it.length }?.takeIf { it.split(' ').size >= WORTH_TELLING }
        }
        if (ready && !s.practice && !s.lesson.timed && s.speechEnabled) {
            if (told != null) RetellCard(told) else if (heard != null) RetellHeardCard(heard)
        }
        s.checkPassed?.let { passed ->
            Text(
                if (passed) {
                    "Module passed. Its lessons are marked as known and its words are in your review deck. You can still open any lesson."
                } else {
                    "Not yet 85%, so nothing was marked. Misses come back in Pratica, under I tuoi errori (your mistakes), and you can try again any time."
                },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            when {
                mix -> "Anything you missed comes back tomorrow in Pratica, under I tuoi errori (your mistakes). A fresh mix is ready whenever you like."
                s.practice -> "Items you got right come back after a longer gap; three in a row and they are done."
                sum.wrong > 0 -> "New words from this unit are now in your review deck. The items you missed come back tomorrow in Pratica, under I tuoi errori (your mistakes)."
                else -> "New words from this unit are now in your review deck."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        // In a guided session the session decides what comes next.
        if (sessionNextLabel != null) {
            Button(onClick = onSessionNext, modifier = Modifier.fillMaxWidth()) { Text(sessionNextLabel) }
            TextButton(onClick = onSessionPause, modifier = Modifier.fillMaxWidth()) { Text("Take a break, carry on later") }
            return@Column
        }
        if (sum.nextUnitId != null && sum.nextLessonId != null) {
            Button(onClick = { onNext(sum.nextUnitId, sum.nextLessonId) }, modifier = Modifier.fillMaxWidth()) {
                Text("Next: ${sum.nextLessonTitle ?: "lesson"}")
            }
        }
        if (!s.practice) {
            OutlinedButton(onClick = onReview, modifier = Modifier.fillMaxWidth()) { Text("Review cards") }
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
    }
}
