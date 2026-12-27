package com.gleaped.italianlearning.ui.session

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ColumnScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.gleaped.italianlearning.ui.progress.VoiceTimelineSection
import com.gleaped.italianlearning.domain.progress.VoiceTimeline
import com.gleaped.italianlearning.domain.profile.OwnGoal
import java.io.File
import java.time.LocalTime
import android.content.Context
import com.gleaped.italianlearning.ui.home.dayInput
import com.gleaped.italianlearning.ui.home.OverviewViewModel
import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.domain.practice.StepKind
import com.gleaped.italianlearning.domain.practice.SessionLength
import com.gleaped.italianlearning.domain.practice.DayPlan
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.compose.viewModel
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.db.ReminderEntity
import com.gleaped.italianlearning.domain.progress.CanDo
import com.gleaped.italianlearning.domain.progress.HearIt
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.reminders.Notifications
import com.gleaped.italianlearning.reminders.toMask
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

/** The two goodbyes, by the man and the woman on alternate days. Recorded; mirrored in render_pack.py. */
private const val GOODBYE_MAN = "A domani!"
private const val GOODBYE_WOMAN = "Arrivederci!"

/** The hours of the gentle reminder offered after the first session: hanging it on something one does anyway is what makes it work. */
private val REMINDER_TIMES = listOf(
    "Con il caffè" to LocalTime.of(8, 0),
    "Dopo pranzo" to LocalTime.of(13, 30),
    "La sera" to LocalTime.of(19, 0),
)

/** After how many sessions the learner is asked what the Italian is for, and later offered a first recording. */
private const val GOAL_AFTER = 2
private const val VOICE_AFTER = 4

/**
 * The end of the day's session: what went well, one line to hear again, and what comes tomorrow.
 * Never a score, never what is still waiting.
 */
@Composable
fun SessionEndScreen(onClose: () -> Unit, onMore: (SessionStep?) -> Unit) {
    val container = LocalAppContainer.current
    val tts = container.tts
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val session = remember { GuidedSessionHolder.ended }
    val log = session?.log
    val mansDay = remember { LocalDate.now().toEpochDay() % 2 == 0L }
    // A line of today that exists as a recording, in the voice whose day it is when there is one.
    val again = remember {
        val voice = if (mansDay) AudioKey.VOICE_SECOND else AudioKey.VOICE_MAIN
        log?.lines.orEmpty()
            .filter { tts.hasVoiceFor(it, second = AudioKey.autoVoice(it) == AudioKey.VOICE_SECOND) }
            .let { lines -> lines.lastOrNull { AudioKey.autoVoice(it) == voice } ?: lines.lastOrNull() }
    }
    val overview by viewModel<OverviewViewModel>(factory = OverviewViewModel.factory(container)).overview.collectAsStateWithLifecycle()
    val round by container.settings.sessionCount.collectAsStateWithLifecycle(0)
    val length by container.settings.sessionLength.collectAsStateWithLifecycle(SessionLength.NORMAL)
    // The round has moved on by now, so this is tomorrow's plan, and the line below names what it really holds.
    val plan = overview?.let { dayInput(it, round, LocalDate.now().toEpochDay()) }
    val tomorrow = plan?.let { DayPlan.highlight(DayPlan.plan(length, it.copy(speakDoneToday = false, daysAway = 0))) }
    val lessonDone = session?.let { s -> s.steps.withIndex().any { it.index in s.completed && it.value.kind == StepKind.LESSON } } == true
    // A lesson of the plan is always a new one, so a unit complete after it was completed today.
    val finishedUnit = overview?.let { o ->
        session?.let { s ->
            s.steps.filterIndexed { i, step -> i in s.completed && step.kind == StepKind.LESSON }.lastOrNull { o.progress.isUnitComplete(it.unitId) }
        }?.let { o.content.units[it.unitId] }?.let { unit -> CanDo.statement(unit.objective)?.let { it to HearIt.example(unit) } }
    }
    val uses by container.words.uses.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.words.load() }
    val firsts = remember(uses) { com.gleaped.italianlearning.domain.words.ActiveWords.firstsToday(uses, LocalDate.now().toEpochDay()) }
    val more = plan?.let { DayPlan.more(it, lessonToday = lessonDone) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        val name = settings?.userName?.trim().orEmpty()
        Column {
            Text(
                when {
                    session?.whole == false -> "Bene così"
                    name.isEmpty() -> "Fatto!"
                    else -> "Fatto, $name!"
                },
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (session?.whole == false) "You did some Italian today. The rest can wait." else "That's today's Italian done.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val said = log?.best().orEmpty()
        if (said.isNotEmpty()) {
            Section("Oggi hai detto o scritto", "Today you said or wrote") {
                said.forEach { LookupText("“$it”", style = MaterialTheme.typography.titleMedium) }
            }
        }
        finishedUnit?.let { (can, line) ->
            Section("Ora sai farlo", "A unit finished") {
                Text(can, style = MaterialTheme.typography.titleMedium)
                line?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LookupText(it.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        SpeakerButton(it.text, second = it.man)
                    }
                }
            }
        }
        log?.learned?.lastOrNull()?.let { item ->
            Section("Ora la sai", "Now you've got it") {
                LookupText(item, style = MaterialTheme.typography.titleMedium)
            }
        }
        if (firsts.isNotEmpty()) {
            Section("Usate per la prima volta", "Words you used for the first time") {
                LookupText(firsts.take(6).joinToString(", "), style = MaterialTheme.typography.titleMedium)
            }
        }
        again?.let { line ->
            Section("Riascolta", "Listen once more") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(line, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    SpeakerButton(line)
                }
            }
        }
        // One question at a time, each asked once.
        Questions(round)
        tomorrow?.let { next ->
            // A line of it to hear, when it is recorded: something to be curious about.
            val lesson = overview?.content?.units?.get(next.unitId)?.lessons?.firstOrNull { it.id == next.lessonId }
            val taste = remember(lesson) {
                lesson?.let(HearIt::taste)?.takeIf { tts.hasVoiceFor(it.text, second = it.man ?: (AudioKey.autoVoice(it.text) == AudioKey.VOICE_SECOND)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Domani: ${next.title}", style = MaterialTheme.typography.bodyLarge)
                    Text(next.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (taste != null) SpeakerButton(taste.text, second = taste.man)
            }
        }
        Button(
            onClick = {
                // With sound on, the session closes with a goodbye.
                if (settings?.autoPlayAudio == true) tts.speak(if (mansDay) GOODBYE_MAN else GOODBYE_WOMAN, second = mansDay)
                onClose()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text("A domani") }
        TextButton(onClick = { onMore(more) }, modifier = Modifier.fillMaxWidth()) {
            Text("Ancora un po'? " + (more?.title ?: "A little more"), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Section(title: String, english: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        Text(english, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

private enum class Question { REMINDER, GOAL, VOICE }

/** At most one question at the end of a session, and each only once: a reminder, then what the Italian is for, then a first recording. */
@Composable
private fun Questions(sessions: Int) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    // Chosen once: answering one must not bring up the next.
    var question by remember { mutableStateOf<Question?>(null) }
    LaunchedEffect(sessions) {
        if (question != null) return@LaunchedEffect
        val settings = container.settings
        question = when {
            !settings.reminderAsked.first() && container.database.reminderDao().all().isEmpty() -> Question.REMINDER
            sessions >= GOAL_AFTER && !settings.ownGoalAsked.first() -> Question.GOAL
            sessions >= VOICE_AFTER && !settings.voiceOffered.first() && settings.current().speechNow() && noTakes(context) -> Question.VOICE
            else -> null
        }
    }
    when (question) {
        Question.REMINDER -> ReminderQuestion()
        Question.GOAL -> GoalQuestion()
        Question.VOICE -> VoiceQuestion()
        null -> Unit
    }
}

private suspend fun noTakes(context: Context): Boolean = withContext(Dispatchers.IO) {
    VoiceTimeline.takes(File(context.filesDir, VoiceTimeline.FOLDER).list()?.toList().orEmpty()).isEmpty()
}

@Composable
private fun QuestionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Asked once, after the first finished session, and only when there is no reminder yet. */
@Composable
private fun ReminderQuestion() {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    var answer by remember { mutableStateOf<String?>(null) }
    var chosen by rememberSaveable { mutableIntStateOf(REMINDER_TIMES.lastIndex) }

    fun close(reminder: Boolean) {
        val time = REMINDER_TIMES[chosen].second
        answer = if (reminder) "Va bene, alle $time. You can change it in Settings." else "Va bene. You can add one later in Settings, Promemoria."
        container.appScope.launch {
            container.settings.markReminderAsked()
            if (reminder) {
                container.database.reminderDao().insert(
                    ReminderEntity(hour = time.hour, minute = time.minute, daysMask = DayOfWeek.entries.toSet().toMask(), enabled = true),
                )
                container.reminderScheduler.reschedule()
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> close(reminder = granted) }
    QuestionCard {
        val said = answer
        if (said != null) {
            Text(said, style = MaterialTheme.typography.bodyLarge)
            return@QuestionCard
        }
        Text("Ti va un promemoria?", style = MaterialTheme.typography.titleMedium)
        Text("Would a gentle reminder help? Tied to something you do anyway, it works best.", style = MaterialTheme.typography.bodyMedium)
        REMINDER_TIMES.forEachIndexed { i, (label, time) ->
            FilledTonalButton(
                onClick = {
                    chosen = i
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canPost(context)) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        close(reminder = true)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("$label · $time") }
        }
        TextButton(onClick = { close(reminder = false) }, modifier = Modifier.fillMaxWidth()) { Text("No, grazie") }
    }
}

/** Asked once: a reason of one's own is what brings people back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalQuestion() {
    val container = LocalAppContainer.current
    var answered by rememberSaveable { mutableStateOf<String?>(null) }
    var choice by rememberSaveable { mutableStateOf<String?>(null) }
    var words by rememberSaveable { mutableStateOf("") }

    fun close(goal: String) {
        answered = if (goal.isEmpty()) "Va bene." else "Bello. You'll find it on Oggi, and you can change it in Settings."
        container.appScope.launch { container.settings.setOwnGoal(goal) }
    }
    QuestionCard {
        answered?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge)
            return@QuestionCard
        }
        Text("Per chi, o per che cosa, impari l'italiano?", style = MaterialTheme.typography.titleMedium)
        Text("Who, or what, is your Italian for?", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OwnGoal.CHOICES.forEach { (italian, english) ->
                FilterChip(
                    selected = choice == italian,
                    onClick = { choice = italian.takeIf { choice != italian } },
                    label = { Text("$italian · $english") },
                )
            }
        }
        OutlinedTextField(
            value = words,
            onValueChange = { words = it.take(OwnGoal.MAX_LENGTH) },
            label = { Text("In your own words, if you like") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val goal = OwnGoal.of(choice, words)
        FilledTonalButton(onClick = { close(goal) }, enabled = goal.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Salva") }
        TextButton(onClick = { close("") }, modifier = Modifier.fillMaxWidth()) { Text("Non ora") }
    }
}

/** Offered once: without a first recording there is nothing to compare with later. */
@Composable
private fun VoiceQuestion() {
    val container = LocalAppContainer.current
    var state by rememberSaveable { mutableIntStateOf(0) }
    fun close(next: Int) {
        state = next
        container.appScope.launch { container.settings.markVoiceOffered() }
    }
    when (state) {
        0 -> QuestionCard {
            Text("Un ricordo per dopo?", style = MaterialTheme.typography.titleMedium)
            Text(
                "Record one answer now, however short. In a month you'll hear the difference. It stays on this phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FilledTonalButton(onClick = { close(1) }, modifier = Modifier.fillMaxWidth()) { Text("Registra") }
            TextButton(onClick = { close(2) }, modifier = Modifier.fillMaxWidth()) { Text("Non ora") }
        }
        1 -> VoiceTimelineSection()
        else -> Text("Va bene. It waits in Progressi whenever you like.", style = MaterialTheme.typography.bodyMedium)
    }
}
