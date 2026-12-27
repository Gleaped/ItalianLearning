package com.gleaped.italianlearning.ui.home

import com.gleaped.italianlearning.domain.oral.OralLog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.text.font.FontStyle
import com.gleaped.italianlearning.domain.progress.VoiceTimeline
import com.gleaped.italianlearning.domain.practice.EarTest
import com.gleaped.italianlearning.domain.progress.MonthlyLook
import com.gleaped.italianlearning.data.progress.CTestRepository
import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.gleaped.italianlearning.ui.components.Loading
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.domain.coverage.TextSuggestion
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import com.gleaped.italianlearning.domain.practice.DailyDrill
import com.gleaped.italianlearning.domain.practice.DayInput
import com.gleaped.italianlearning.domain.life.Stories
import com.gleaped.italianlearning.domain.practice.DayPlan
import com.gleaped.italianlearning.domain.practice.EveningWords
import com.gleaped.italianlearning.domain.practice.PlanItem
import com.gleaped.italianlearning.domain.practice.SessionLength
import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.reminders.PlanHint
import com.gleaped.italianlearning.domain.profile.WhatsNewNote
import com.gleaped.italianlearning.domain.progress.ExamPlan
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.WeekTiles
import com.gleaped.italianlearning.ui.components.WhatsNewDialog
import com.gleaped.italianlearning.domain.progress.Skill
import com.gleaped.italianlearning.ui.life.rememberLife
import com.gleaped.italianlearning.ui.life.rememberPosta
import com.gleaped.italianlearning.ui.practice.PracticeDoor
import com.gleaped.italianlearning.ui.practice.rememberDrillRevisitsWhenRead
import com.gleaped.italianlearning.ui.practice.rememberSundayTable
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import com.gleaped.italianlearning.ui.session.SessionCard
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime

/** So many cards make a spare moment worth it. */
private const val SPARE_CARDS = 5

@Composable
fun HomeScreen(
    onCourse: () -> Unit,
    onProgress: () -> Unit = {},
    onExamSettings: () -> Unit = {},
    onStartSession: (List<SessionStep>) -> Unit = {},
    onResumeSession: () -> Unit = {},
    onEndSession: () -> Unit = {},
    onDoor: (PracticeDoor) -> Unit = {},
    onOpenUnit: (unitId: String) -> Unit = {},
    onEvening: () -> Unit = {},
    onReview: () -> Unit = {},
    /** The road of "La tua vita in italiano", or one moment of it. */
    onLife: (momentId: String?) -> Unit = {},
    onPosta: (person: String) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: OverviewViewModel = viewModel(factory = OverviewViewModel.factory(container))
    val overview by vm.overview.collectAsStateWithLifecycle()
    val o = overview
    val today = LocalDate.now().toEpochDay()
    val lastSessionDay by container.settings.lastSessionDay.collectAsStateWithLifecycle(null)
    val round by container.settings.sessionCount.collectAsStateWithLifecycle(null)
    val lastLength by container.settings.sessionLength.collectAsStateWithLifecycle(null)
    // The page waits for everything the plan is made of: a plan that changes while it is being read, or tapped, is worse than a short wait.
    val input = o?.let { over -> round?.let { dayInput(over, it, today) } }
    if (o == null || input == null || lastSessionDay == null) {
        Box(Modifier.fillMaxSize()) { Loading(Modifier.align(Alignment.Center)) }
        return
    }
    SideEffect { container.firstScreenReady = true }
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Today answers one question, "what do I do now?": a line of welcome, the session, and the
        // way so far. Everything else is a tab away.
        Welcome(o)

        if (o.content.loadErrors.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    "Some course content could not be loaded:\n" + o.content.loadErrors.joinToString("\n"),
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        val session by GuidedSessionHolder.state.collectAsStateWithLifecycle()
        val eveningDay by container.settings.eveningWordsDay.collectAsStateWithLifecycle(today)
        val evening by produceState(false, eveningDay, lastSessionDay, o) {
            value = eveningDay != today && EveningWords.time(LocalTime.now().hour) && container.learning.wordsOfToday().isNotEmpty()
        }
        var chosen by rememberSaveable { mutableStateOf<SessionLength?>(null) }
        val length = chosen ?: SessionLength.suggested(lastLength ?: SessionLength.NORMAL, o.daysAway.takeIf { DayPlan.longerThanUsual(it, DayPlan.usualGap(o.activeDays, today)) } ?: 0)
        val planned = remember(input, length) { DayPlan.plan(length, input) }
        // The round moves on when a session ends, so this is what the next day holds.
        val upcoming = remember(input, length) { DayPlan.plan(length, input.copy(speakDoneToday = false, daysAway = 0)) }
        // The widget names the same thing as Oggi.
        val hint = PlanHint.of(if (lastSessionDay == today) upcoming else planned)
        LaunchedEffect(hint, session == null) { if (hint != null && session == null) container.settings.setPlanHint(hint) }
        SessionCard(
            active = session,
            planned = planned,
            length = length,
            onLength = {
                chosen = it
                scope.launch { container.settings.setSessionLength(it) }
            },
            doneToday = lastSessionDay == today,
            tomorrow = DayPlan.highlight(upcoming),
            onStart = { onStartSession(planned) },
            onResume = onResumeSession,
            onEnd = onEndSession,
            onEvening = onEvening.takeIf { evening },
            onSpare = onReview.takeIf { o.dueReviews + o.newCards >= SPARE_CARDS },
            onOutside = DayPlan.outAndAbout(input)?.let { steps -> { onStartSession(steps) } },
        )
        if (session == null && planned.isEmpty() && lastSessionDay != today) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sei in pari", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "You're up to date. Pratica and the course stay open whenever you feel like more.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = onCourse, modifier = Modifier.fillMaxWidth()) { Text("Apri il corso") }
                }
            }
        }

        // Where you are on the way: the current level and, with a date, the exam.
        val ownGoal by remember { container.settings.settings.map { it.ownGoal }.distinctUntilChanged() }.collectAsStateWithLifecycle("")
        PathCard(o, goal = ownGoal, onProgress = onProgress, onSettings = onExamSettings, onSimulation = onOpenUnit, onLife = onLife, onPosta = onPosta)

        // At most one short notice, last, and never on the first day.
        val recap by vm.recap.collectAsStateWithLifecycle()
        val news = o.whatsNew
        val week = recap
        when {
            o.completedLessons.isEmpty() -> Unit
            // Whoever comes back after some days gets a welcome, not a list of changes.
            news.isNotEmpty() && o.daysAway < SOME_DAYS_AWAY -> NewsNotice(news) { scope.launch { container.settings.markWhatsNewSeen(news.first().id) } }
            week != null -> Notice("La tua settimana", week.text, "OK", action = week.focus?.let(::doorFor)?.title, onAction = { week.focus?.let { onDoor(doorFor(it)) } }) { scope.launch { container.settings.markRecapSeen(week.weekStartEpochDay) } }
            else -> CTestNotice(today, onProgress)
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Where in Pratica a skill is practised. */
private fun doorFor(skill: Skill): PracticeDoor = when (skill) {
    Skill.GRAMMAR -> PracticeDoor.TRAIN
    Skill.READING, Skill.LISTENING -> PracticeDoor.READ
    Skill.WRITING -> PracticeDoor.WRITE
    Skill.SPEAKING -> PracticeDoor.SPEAK
}

/** Everything the day's plan can draw on; null until all of it is known, a moment after the first start. */
@Composable
internal fun dayInput(o: Overview, round: Int, today: Long): DayInput? {
    val container = LocalAppContainer.current
    val saved = o.checkpoint
    val savedUnit = saved?.let { o.content.units[it.unitId] }
    val savedLesson = savedUnit?.lessons?.firstOrNull { it.id == saved?.lessonId }
    val next = o.progress.nextLesson()
    val level = next?.first?.level ?: "C1"
    val lesson = when {
        savedUnit != null && savedLesson != null -> savedUnit to savedLesson
        else -> DayPlan.mainLesson(level, next, o.nextExam, examAhead = o.examDateEpochDay >= today)
    }
    fun item(unit: CourseUnit, l: Lesson) = PlanItem(l.id, l.title, l.minutes, unit.id)
    fun text(t: TextSuggestion?): PlanItem? = t?.let { sug ->
        val minutes = o.content.units[sug.unitId]?.lessons?.firstOrNull { it.id == sug.lessonId }?.minutes ?: TEXT_MINUTES
        PlanItem(sug.lessonId, sug.title, minutes, sug.unitId, sug.series)
    }
    val errorLog by container.settings.errorLog.collectAsStateWithLifecycle(null)
    val revisit = rememberDrillRevisitsWhenRead()
    val played by container.conversations.entries.collectAsStateWithLifecycle()
    val scenes by produceState(container.conversations.scenariosNow) {
        value = container.conversations.scenarios()
    }
    // The dictionary may still be unpacking on the very first day: the plan does not wait for it.
    val wordsToUse by produceState<Boolean?>(null, level) {
        value = withTimeoutOrNull(WORDS_WAIT_MILLIS) { container.words.toUse(level).isNotEmpty() } ?: false
    }
    val logsRead by produceState(false) {
        container.conversations.loadLog()
        container.oral.load()
        value = true
    }
    val timesPlayed = played.groupingBy { it.scenarioId }.eachCount()
    val restedDays = played.groupBy { it.scenarioId }
        .mapValues { (_, times) -> ((System.currentTimeMillis() - times.maxOf { it.savedAtMillis }) / DAY_MILLIS).toInt() }
    // Whoever starts above A1 already has Italian to use, so the first day is a whole session, not only a lesson.
    val ready = o.speakAvailable || o.startLevel != StartLevel.A1
    val oral by container.oral.entries.collectAsStateWithLifecycle()
    val sundayTable = rememberSundayTable(today)
    val earTests by container.settings.earTests.collectAsStateWithLifecycle(null)
    val daysLeft = o.examDateEpochDay.takeIf { it > 0L }?.let { ExamPlan.daysLeft(it, today) }
    val canSpeak = canSpeak()
    // Nobody writes before the first lesson.
    val begun = o.completedLessons.isNotEmpty()
    val posta = if (begun) rememberPosta() else null
    val ownStories by container.stories.stories.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.stories.load() }
    val monthly = monthlyDue(today)
    val errors = errorLog
    val known = scenes
    val tests = earTests
    if (errors == null || known == null || !logsRead || revisit == null || wordsToUse == null || canSpeak == null || monthly == null || sundayTable == null || tests == null || (begun && posta == null) || ownStories == null) return null
    return DayInput(
        round = round,
        level = level,
        reviewReady = o.dueReviews + o.newCards,
        lesson = lesson?.let { (u, l) -> item(u, l) },
        addedLesson = o.progress.addedLesson()?.let { (u, l) -> item(u, l) },
        story = text(o.nextEpisode).takeIf { ready },
        reading = text(o.readSuggestion?.takeIf { it.readable }).takeIf { ready },
        listening = text(o.listenSuggestion?.takeIf { it.readable }).takeIf { ready },
        weakDue = o.weakDue,
        mixAvailable = o.mixAvailable,
        speakAvailable = o.speakAvailable,
        probeAvailable = o.probeAvailable,
        wordsToUse = wordsToUse == true,
        speakDoneToday = o.speakDoneToday,
        scene = DayPlan.sceneFor(known, timesPlayed, level, restedDays, o.progress::isUnitComplete).takeIf { ready },
        knownScene = DayPlan.knownScene(known, timesPlayed),
        examWork = o.nextExam?.let { (u, l) -> item(u, l) },
        writing = o.nextWriting?.let { (u, l) -> item(u, l) },
        canSpeak = canSpeak,
        shortExamWork = o.shortExam?.let { (u, l) -> item(u, l) },
        voiceDue = monthly.kind == MonthlyLook.Kind.VOICE,
        letterWaiting = ready && posta?.waiting != null,
        ownStoryDue = Stories.due(ownStories.orEmpty(), today).isNotEmpty(),
        examDaysLeft = daysLeft,
        oralRehearsalDue = DayPlan.rehearsalDue(daysLeft, OralLog.daysSinceRehearsal(oral, System.currentTimeMillis())),
        daysAway = o.daysAway,
        usualGap = DayPlan.usualGap(o.activeDays, today),
        sundayTable = sundayTable.meal.takeIf { ready },
        earTestDue = ready && EarTest.nextDay(tests, today) == null,
    ).let { d ->
        // A first day from zero: telling sounds apart needs no words yet. The turn, not the round: near the exam every other round has no drill.
        val drill = if (!ready) DailyDrill.EARS else {
            DailyDrill.choose(DayPlan.turn(d).toLong(), ErrorLog.profile(errors, today).firstOrNull()?.kind, revisit, DailyDrill.suited(level, o.progress::isUnitComplete))
        }
        d.copy(drill = drill)
    }
}

private const val DAY_MILLIS = 86_400_000L

/** Days without practice after which the welcome is for somebody coming back. */
private const val SOME_DAYS_AWAY = 3

/** Minutes assumed for a library text whose lesson gives none. */
private const val WORDS_WAIT_MILLIS = 700L
private const val TEXT_MINUTES = 5

/** One line under the greeting: a welcome back, the days of Italian so far, or a word of calm. */
@Composable
private fun Welcome(o: Overview) {
    val examIn = o.examDateEpochDay.takeIf { it > 0L }?.let { (it - LocalDate.now().toEpochDay()).toInt() }
    val (italian, english) = when {
        examIn == 0 -> "In bocca al lupo!" to "Your exam is today. Three minutes aloud to warm up your voice, if you like."
        examIn in -2..-1 -> "Com'è andata?" to "The exam is behind you. Tell your diary how it went, if you like."
        o.daysAway >= SessionLength.LONG_GAP_DAYS -> "Che bello rivederti" to "Nothing to catch up on. A short one today."
        o.daysAway >= SOME_DAYS_AWAY -> "Che bello rivederti" to "Nothing to catch up on. Pick up wherever you like."
        // Every day counts and none is ever lost, which cannot be said of days in a row.
        o.activeDays.size > 1 -> "${o.activeDays.size} giorni d'italiano" to "${o.activeDays.size} days of Italian so far"
        else -> "Un passo alla volta" to "One step at a time"
    }
    Column {
        Text(italian, style = MaterialTheme.typography.titleLarge)
        Text(english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val today = LocalDate.now().toEpochDay()
        // An empty week says nothing useful, so it is not shown.
        if (o.activeDays.any { it > today - 7 }) WeekTiles(o.activeDays, today, Modifier.padding(top = 10.dp))
    }
}

/** Whether speaking is on in Settings and not paused for the hour; null until the settings are read. */
@Composable
private fun canSpeak(): Boolean? {
    val settings = LocalAppContainer.current.settings
    val on by remember { settings.settings.map { it.speechNow() }.distinctUntilChanged() }.collectAsStateWithLifecycle<Boolean?>(null)
    return on
}

/** What the month asks for, once that is known; [kind] is null when it asks for nothing. */
private class Monthly(val kind: MonthlyLook.Kind?)

/** What is worth doing again a month after the last time: the voice recording, which the plan then holds, or the C-test. */
@Composable
private fun monthlyDue(today: Long): Monthly? {
    val context = LocalContext.current
    val settings = LocalAppContainer.current.settings
    val speech = canSpeak()
    val putOff by settings.monthlyPutOffDay.collectAsStateWithLifecycle(null)
    // Whoever does not want to speak now is not asked for a recording, and gets the C-test in its turn.
    val due by produceState<Monthly?>(null, putOff, speech, today) {
        val day = putOff
        value = if (day == null || speech == null) {
            null
        } else {
            val takes = if (!speech) emptyList() else withContext(Dispatchers.IO) {
                VoiceTimeline.takes(File(context.filesDir, VoiceTimeline.FOLDER).list()?.toList().orEmpty())
            }
            Monthly(MonthlyLook.due(takes, CTestRepository.get(context).load(), today, day))
        }
    }
    return due
}

/** A month after a C-test: the moment to take the other one and compare. */
@Composable
private fun CTestNotice(today: Long, onProgress: () -> Unit) {
    val settings = LocalAppContainer.current.settings
    val scope = rememberCoroutineScope()
    if (monthlyDue(today)?.kind != MonthlyLook.Kind.C_TEST) return
    val text = "Time for the C-test again, about ten minutes. There are two sets of texts: take the one you didn't take last time."
    Notice("È passato un mese", text, "Non ora", action = "Andiamo", onAction = onProgress) {
        scope.launch { settings.putOffMonthly(today) }
    }
}

/** What changed: the newest note, and the others behind a button when an update brought more than one. */
@Composable
private fun NewsNotice(news: List<WhatsNewNote>, onDismiss: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    Notice(
        "Novità", news.first().short, "Got it",
        action = if (news.size > 1) "Tutte le novità (${news.size})" else if (news.first().short != news.first().text) "Di più" else null,
        onAction = { all = true },
        onDismiss = onDismiss,
    )
    if (all) WhatsNewDialog(news) { all = false }
}

/** One dismissible notice (what's new, the weekly recap, the look back after a month). */
@Composable
private fun Notice(
    title: String,
    text: String,
    dismiss: String,
    action: String? = null,
    onAction: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp, top = 2.dp))
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = onDismiss) { Text(dismiss) }
                if (action != null) TextButton(onClick = onAction) { Text(action) }
            }
        }
    }
}

/** The current level with its bar, and the exam: days left once there is a date, a question from B1 until then. */
@Composable
private fun PathCard(o: Overview, goal: String, onProgress: () -> Unit, onSettings: () -> Unit, onSimulation: (unitId: String) -> Unit, onLife: (momentId: String?) -> Unit, onPosta: (person: String) -> Unit) {
    val left = ExamPlan.daysLeft(o.examDateEpochDay, LocalDate.now().toEpochDay())
    val levels = o.progress.studyProgress()
    val current = levels.firstOrNull { it.completed < it.total } ?: levels.lastOrNull()
    OutlinedCard(onClick = onProgress, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Il tuo percorso", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (current != null) {
                Text(current.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                ProgressBar(progress = { current.fraction }, modifier = Modifier.fillMaxWidth())
            }
            if (goal.isNotBlank()) {
                Text(goal, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Somebody waiting for an answer comes first; else what it is all for, the next moment of a life in Italian.
            val writer = if (o.completedLessons.isEmpty()) null else rememberPosta()?.waiting
            if (writer != null) {
                TextButton(onClick = { onPosta(writer.id) }, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) {
                    Text("${writer.name} ti ha scritto")
                }
            } else rememberLife()?.next?.let { step ->
                TextButton(onClick = { onLife(step.moment.id) }, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) {
                    Text("Verso: ${step.moment.title}")
                }
            }
            when {
                o.examDateEpochDay > 0L && left > 1 -> Text("CELI 3 tra $left giorni", style = MaterialTheme.typography.bodyLarge)
                o.examDateEpochDay > 0L && left == 1 -> Text("CELI 3 domani. In bocca al lupo!", style = MaterialTheme.typography.bodyLarge)
                o.examDateEpochDay > 0L && left == 0 -> Text("CELI 3 oggi. In bocca al lupo!", style = MaterialTheme.typography.bodyLarge)
                current == null || current.levelId in BEGINNER_LEVELS -> Unit
                // Square corners: the usual round ones cut into the first letters when the text starts at the edge.
                else -> TextButton(onClick = onSettings, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) { Text("Hai una data d'esame? Set it here") }
            }
            // Once a paper has been done, the week has had its simulation and the line goes away.
            val paper = o.progress.nextTimedPaper()?.first
            if (paper != null && o.examDateEpochDay > 0L && ExamPlan.simulationDue(left, o.daysSinceMock)) {
                Text(
                    "With a free morning, this is a good week for a whole simulation.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { onSimulation(paper.id) }, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) { Text("Apri la simulazione") }
            }
        }
    }
}

/** Before B1 an exam is too far off to mention. */
private val BEGINNER_LEVELS = setOf("A1", "A2")
