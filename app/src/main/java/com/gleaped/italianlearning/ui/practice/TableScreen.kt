package com.gleaped.italianlearning.ui.practice

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.R
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DayPlan
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.LiveStage
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.PlanItem
import com.gleaped.italianlearning.domain.practice.RadioDrama
import com.gleaped.italianlearning.domain.practice.TableQuestion
import com.gleaped.italianlearning.domain.practice.TableTalk
import com.gleaped.italianlearning.domain.practice.TableTalks
import com.gleaped.italianlearning.speech.LiveStudio
import com.gleaped.italianlearning.speech.LiveTake
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.reading.NewWordsOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

/**
 * "A tavola": a meal with the same family every time. Who is there, the whole talk at once, a few questions, then the
 * words with their speakers, and a question for the learner.
 */
@Composable
fun TableScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: the meal then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val tts = container.tts
    val scope = rememberCoroutineScope()
    val level = rememberLearnerLevel()
    val ladder by container.settings.liveLadder.collectAsStateWithLifecycle(LiveLadder())
    val memory = remember { DrillMemoryRepository.get(context) }
    val states by memory.all.collectAsStateWithLifecycle()
    val studio = remember { LiveStudio(context, tts) }
    val today = remember { LocalDate.now().toEpochDay() }
    var all by remember { mutableStateOf<List<TableTalk>>(emptyList()) }
    var open by remember { mutableStateOf<TableTalk?>(null) }
    var chosenPace by remember { mutableStateOf<Int?>(null) }
    // The first two steps of Dal vivo are for the ear that is getting used to it; nobody has to eat in the worst noise.
    val pace = chosenPace ?: ladder.stage.coerceAtMost(3)

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            studio.clear()
        }
    }
    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) { readMeals(context) }
    }
    BackHandler(enabled = open != null) {
        tts.stop()
        open = null
    }

    DrillScaffold(
        "A tavola",
        onBack = {
            tts.stop()
            if (open != null) open = null else onBack()
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(remember(open) { ScrollState(0) }).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val talk = open
            if (talk != null) {
                Meal(
                    talk = talk,
                    stage = LiveListening.stage(pace),
                    studio = studio,
                    onAnswered = { right ->
                        scope.launch {
                            memory.record(MemoryDrill.TABLE, talk.id, right, today)
                            container.settings.addRadioWords(talk.turns.sumOf { it.text.split(' ').size }, today)
                            container.learning.recordExtraPractice(talk.questions.size)
                        }
                    },
                    onDone = {
                        tts.stop()
                        if (onFinished != null) onFinished() else open = null
                    },
                    doneLabel = if (onFinished != null) finishLabel else "Fatto",
                )
                return@Column
            }
            val now = level
            if (all.isEmpty() || now == null) return@Column
            val mine = DrillMemory.of(MemoryDrill.TABLE, states)
            val next = remember(all, now, mine) { TableTalks.next(all, now, mine, today) }
            Text("Aggiungi un posto a tavola", style = MaterialTheme.typography.titleLarge)
            Text(
                "The same family every time, all talking at once. Learn their voices, follow who says what, and don't chase every word: Italians don't either.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("How they talk", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveListening.STAGES.take(3).forEach { s -> ChoiceChip(selected = pace == s.number, onClick = { chosenPace = s.number }, label = { Text(s.italian) }) }
            }
            next?.let { t ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${t.title} · ${t.level}", style = MaterialTheme.typography.titleMedium)
                        Text(t.scene, style = MaterialTheme.typography.bodyMedium)
                        CheckButton(enabled = true, onClick = { open = t }, label = "Siediti")
                    }
                }
            }
            OutlinedCard(Modifier.fillMaxWidth()) {
                all.filter { it.id != next?.id }.forEachIndexed { i, t ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    Column(Modifier.fillMaxWidth().clickable { open = t }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            t.level + if (t.id in mine) " · Heard" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun Meal(
    talk: TableTalk,
    stage: LiveStage,
    studio: LiveStudio,
    onAnswered: (Boolean) -> Unit,
    onDone: () -> Unit,
    doneLabel: String,
    people: Map<Char, TableTalks.Person> = TableTalks.PEOPLE,
) {
    val tts = LocalAppContainer.current.tts
    var take by remember { mutableStateOf<LiveTake?>(null) }
    var voiceless by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var answers by remember { mutableStateOf(false) }
    val options = remember(talk) { talk.questions.map { TableTalks.options(it, Random(System.nanoTime())) } }
    val finished = picked.size == talk.questions.size

    LaunchedEffect(talk) {
        val made = studio.take(talk.piece, stage)
        take = made
        voiceless = made == null
    }

    Text(talk.title, style = MaterialTheme.typography.headlineSmall)
    Text(talk.scene, style = MaterialTheme.typography.bodyMedium)
    if (voiceless) {
        Text(
            "This needs an Italian voice. Download the recorded voices in Impostazioni, Voci e audio, or install Italian for the phone's own voice in Android settings.",
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    val ready = take
    if (!started && talk.before.isNotEmpty()) {
        Text("Fin qui", style = MaterialTheme.typography.titleMedium)
        LookupText(talk.before)
        OutlinedButton(onClick = { tts.speak(talk.before, second = talk.manTells) }, modifier = Modifier.fillMaxWidth()) { Text("Ascolta il riassunto") }
    }
    if (!started) {
        Text("Chi c'è", style = MaterialTheme.typography.titleMedium)
        Text("Tap a name to hear the voice.", style = MaterialTheme.typography.bodyMedium)
        OutlinedCard(Modifier.fillMaxWidth()) {
            talk.present.forEachIndexed { i, voice ->
                val person = people.getValue(voice)
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = ready != null, onClickLabel = "Hear the voice") {
                            ready?.let { r -> tts.playFiles(listOf(r.clean[talk.turns.indexOfFirst { it.voice == voice }]), 1f) }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(person.name, style = MaterialTheme.typography.titleMedium)
                    Text(person.who, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    FilledTonalButton(
        onClick = {
            started = true
            ready?.let { tts.playFiles(listOf(it.scene), stage.speed) }
        },
        enabled = ready != null,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) { Text(if (ready == null) "Un attimo…" else if (started) "Ascolta di nuovo" else "Ascolta") }
    if (!started || ready == null) return

    TableQuestions(talk.questions, options, picked) { now ->
        picked = now
        if (now.size == talk.questions.size) onAnswered(talk.questions.withIndex().all { (i, x) -> now[i] == x.right })
    }
    if (!finished) return

    val right = talk.questions.withIndex().count { (i, x) -> picked[i] == x.right }
    VerdictLine(if (right == talk.questions.size) "Non ti è sfuggito niente!" else "$right su ${talk.questions.size}", good = right * 2 > talk.questions.size)
    LookupHint()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            talk.turns.forEachIndexed { i, turn ->
                val name = people.getValue(turn.voice).name
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        // A long press looks a word up, so hearing the line has a button of its own.
                        LookupText(turn.text)
                    }
                    IconButton(onClick = { tts.playFiles(listOf(ready.clean[i]), LINE_SPEED) }) {
                        Icon(painterResource(R.drawable.ic_volume), contentDescription = "Hear $name")
                    }
                }
            }
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        LookupText(talk.note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
    }
    NewWordsOf(remember(talk) { talk.turns.joinToString("\n") { it.text } })

    val asker = people.getValue(talk.asked.voice)
    Text("E tu?", style = MaterialTheme.typography.titleLarge)
    Text("${asker.name} turns to you. Answer aloud, before you look.", style = MaterialTheme.typography.bodyMedium)
    LookupText(talk.asked.text, style = MaterialTheme.typography.titleMedium)
    OutlinedButton(
        onClick = {
            val file = tts.talkerFile(talk.asked.text, talk.asked.voice)
            if (file != null) tts.playFiles(listOf(file), 1f) else tts.speak(talk.asked.text, second = talk.asked.voice in LiveListening.MEN)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Ascolta la domanda") }
    if (answers) {
        talk.answers.forEach { answer ->
            OutlinedCard(onClick = { tts.speak(answer) }, modifier = Modifier.fillMaxWidth()) {
                Text(answer, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    } else {
        TextButton(onClick = { answers = true }) { Text("Two answers that would do") }
    }
    CheckButton(enabled = true, onClick = onDone, label = doneLabel)
}

/** The questions of a talk, each with its [options]; [picked] holds the answers given so far, by the question's place. */
@Composable
internal fun TableQuestions(questions: List<TableQuestion>, options: List<List<String>>, picked: Map<Int, String>, onPicked: (Map<Int, String>) -> Unit) {
    questions.forEachIndexed { q, question ->
        val chosen = picked[q]
        Text(question.text, style = MaterialTheme.typography.titleMedium)
        options[q].forEach { option ->
            val colors = when {
                chosen == null -> ButtonDefaults.outlinedButtonColors()
                option == question.right -> ButtonDefaults.outlinedButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                option == chosen -> ButtonDefaults.outlinedButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.errorContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
                else -> ButtonDefaults.outlinedButtonColors()
            }
            OutlinedButton(
                onClick = {
                    onPicked(picked + (q to option))
                },
                enabled = chosen == null,
                colors = colors,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(option) }
        }
    }
}

/** What the day's plan has to know about the weekend: Sunday's [meal] or Saturday's episode of the radio play, or none on other days. */
class SundayTable(val meal: PlanItem?)

/** The meal for the day's plan on a Sunday, the episode on a Saturday; null until it has been looked up. */
@Composable
fun rememberSundayTable(today: Long): SundayTable? {
    val level = rememberLearnerLevel()
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val states by memory.all.collectAsStateWithLifecycle()
    var all by remember { mutableStateOf<List<TableTalk>?>(null) }
    val day = LocalDate.ofEpochDay(today).dayOfWeek
    val sunday = day == DayOfWeek.SUNDAY
    val saturday = day == DayOfWeek.SATURDAY
    LaunchedEffect(day) {
        if (!sunday && !saturday) return@LaunchedEffect
        memory.load()
        all = withContext(Dispatchers.IO) { if (sunday) readMeals(context) else readEpisodes(context) }
    }
    if (!sunday && !saturday) return SundayTable(null)
    val meals = all
    if (meals == null || level == null) return null
    if (saturday) {
        val episode = RadioDrama.next(meals, DrillMemory.of(MemoryDrill.DRAMA, states).keys).takeIf { DayPlan.earTestSuits(level) }
        return SundayTable(episode?.let { PlanItem(it.id, it.title, MEAL_MINUTES) })
    }
    val mine = DrillMemory.of(MemoryDrill.TABLE, states)
    return SundayTable(TableTalks.next(meals, level, mine, today)?.let { PlanItem(it.id, it.title, MEAL_MINUTES) })
}

private fun readMeals(context: Context): List<TableTalk> = runCatching {
    TableTalks.parse(context.assets.open("practice/tavolata.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
}.getOrDefault(emptyList())

internal fun readEpisodes(context: Context): List<TableTalk> = runCatching {
    TableTalks.parse(context.assets.open("practice/radiodramma.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
}.getOrDefault(emptyList())

private const val MEAL_MINUTES = 6
private const val LINE_SPEED = 0.95f
