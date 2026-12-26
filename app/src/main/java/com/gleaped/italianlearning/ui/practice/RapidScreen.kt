package com.gleaped.italianlearning.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.Rapid
import com.gleaped.italianlearning.domain.practice.RapidLine
import com.gleaped.italianlearning.domain.practice.RapidPattern
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.SpeakOrType
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class RapidPhase { SETUP, RUNNING, SUMMARY }

/** The microphone opens this long after the last word, so it does not hear the echo. */
private const val MIC_DELAY_MS = 200L

/** Between the right answer and the next sentence. */
private const val BREATH_MS = 700L

/**
 * "A raffica": a sentence, the learner's change of it, the right answer, and the next, with no tap in between. After a
 * slip the right answer is said once more by the learner before going on, and the sentence comes back at the end.
 */
@Composable
fun RapidScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val tts = container.tts
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val level = rememberLearnerLevel()
    val memory = remember { DrillMemoryRepository.get(context) }
    val today = remember { LocalDate.now().toEpochDay() }
    val scope = rememberCoroutineScope()
    var all by remember { mutableStateOf<List<RapidPattern>>(emptyList()) }
    var pattern by remember { mutableStateOf<RapidPattern?>(null) }
    var others by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(RapidPhase.SETUP) }
    var items by remember { mutableStateOf<List<RapidLine>>(emptyList()) }
    var first by remember { mutableIntStateOf(0) }
    var index by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Boolean?>(null) }
    // After a slip the learner says the right answer once; whatever is heard then is not marked.
    var repeating by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var missed by remember { mutableStateOf<List<RapidLine>>(emptyList()) }
    var listenNow by remember { mutableIntStateOf(0) }
    // Each sentence and each answer read aloud has its number, so that what was cut short starts nothing.
    var beat by remember { mutableIntStateOf(0) }
    // Whoever types goes on typing from one sentence to the next.
    val typing = remember(settings?.speechNow()) { mutableStateOf(settings?.speechNow() == false) }
    val aloud = settings?.speechNow() == true && !typing.value

    DisposableEffect(Unit) { onDispose { tts.stop() } }
    KeepScreenOn(phase == RapidPhase.RUNNING && !paused)
    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) {
            runCatching {
                Rapid.parse(context.assets.open("practice/rapid.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(all, level) {
        if (pattern == null && level != null) pattern = Rapid.next(all, DrillMemory.of(MemoryDrill.RAPID, memory.all.value), today, level)
    }

    fun say(line: String, pause: Long, then: () -> Unit) {
        val mine = ++beat
        tts.speakSequence(listOf(line), second = null) {
            scope.launch {
                delay(pause)
                if (beat == mine && !paused && phase == RapidPhase.RUNNING) then()
            }
        }
    }

    fun show(at: Int) {
        index = at
        said = ""
        result = null
        repeating = false
        // Back to nothing: a microphone new on the screen would take the last number for a new one.
        listenNow = 0
        say(items[at].cue, MIC_DELAY_MS) { if (aloud) listenNow++ }
    }

    fun next() {
        when {
            index + 1 < items.size -> show(index + 1)
            index + 1 == first && missed.isNotEmpty() -> {
                items = items + missed
                show(index + 1)
            }
            else -> phase = RapidPhase.SUMMARY
        }
    }

    fun start(p: RapidPattern) {
        pattern = p
        items = p.lines.shuffled()
        first = items.size
        missed = emptyList()
        paused = false
        listenNow = 0
        phase = RapidPhase.RUNNING
        show(0)
    }

    fun answer(line: RapidLine, heard: List<String>) {
        if (repeating) {
            next()
            return
        }
        if (result != null) return
        tts.stop()
        GuidedSessionHolder.touch()
        val (words, right) = Rapid.check(heard, line)
        said = words
        result = right
        if (!right && index < first) missed = missed + line
        say(line.model, if (right) BREATH_MS else MIC_DELAY_MS) {
            if (right) next()
            else if (aloud) {
                repeating = true
                listenNow++
            }
        }
    }

    fun pause() {
        paused = true
        beat++
        tts.stop()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (phase == RapidPhase.RUNNING) pause() }
    LaunchedEffect(phase) {
        val p = pattern
        if (phase == RapidPhase.SUMMARY && p != null) {
            memory.record(MemoryDrill.RAPID, p.id, first - missed.size >= Rapid.ENOUGH, today)
            container.learning.recordExtraPractice(items.size)
        }
    }

    DrillScaffold("A raffica", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                RapidPhase.SETUP -> {
                    Text("Senti, cambia, dillo.", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Eight sentences, one change, no tapping. You hear a sentence, say it changed, and hear the right answer. " +
                            "After a slip, say the right answer once and carry on.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.RAPID, all.size)
                    pattern?.let { p ->
                        PatternCard(p)
                        CheckButton(enabled = settings != null, onClick = { start(p) }, label = "Inizia")
                    }
                    if (!others) {
                        TextButton(onClick = { others = true }) { Text("Another change") }
                    } else {
                        all.filter { it.id != pattern?.id }.forEach { p ->
                            OutlinedCard(onClick = { start(p) }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.title, style = MaterialTheme.typography.titleMedium)
                                        Text(p.lines.first().model, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(p.level, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                RapidPhase.RUNNING -> {
                    val p = pattern ?: return@Column
                    val line = items[index]
                    val r = result
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    PatternCard(p)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (shown || r != null) line.cue else "Ascolta…",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f),
                        )
                        SpeakerButton(line.cue, label = "Listen again")
                    }
                    if (r != null) {
                        if (said.isNotBlank() && !r) Text("You: $said", style = MaterialTheme.typography.bodyLarge)
                        VerdictLine(if (r) "Giusto!" else if (repeating) "Ora dillo tu:" else "Si dice così:", good = r)
                        LookupText(line.model, style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
                    }
                    when {
                        paused -> CheckButton(enabled = true, onClick = { paused = false; show(index) }, label = "Vai avanti")
                        r == null || repeating -> SpeakOrType(
                            answered = false,
                            speechEnabled = settings?.speechNow() ?: true,
                            onResponses = { answer(line, it) },
                            onSkip = { answer(line, emptyList()) },
                            clearAfterAnswer = true,
                            listenNow = listenNow,
                            onSilence = { answer(line, emptyList()) },
                            onFailure = { pause() },
                            patience = Patience.REPEATING,
                            typingChosen = typing,
                            between = {
                                if (!shown) TextButton(onClick = { shown = true }) { Text("Show the words") }
                                TextButton(onClick = { pause() }) { Text("Pausa") }
                            },
                        )
                        // Without the microphone the answer has to be read, so the learner says when.
                        !r && !aloud -> CheckButton(enabled = true, onClick = { next() }, label = "Continua")
                    }
                }

                RapidPhase.SUMMARY -> {
                    val good = first - missed.size
                    Text(if (good >= Rapid.ENOUGH) "Ti viene naturale!" else "Ci siamo quasi", style = MaterialTheme.typography.titleLarge)
                    Text("$good of $first right the first time.", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (good >= Rapid.ENOUGH) "This change comes back in a few days, then less and less often." else "This change comes back tomorrow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    missed.forEach { Text("${it.cue} → ${it.model}", style = MaterialTheme.typography.bodyMedium) }
                    RoundEnd(
                        onAgain = { pattern?.let { start(it) } },
                        changeLabel = "Another change",
                        onChange = { others = true; phase = RapidPhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun PatternCard(pattern: RapidPattern) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(pattern.title, style = MaterialTheme.typography.titleLarge)
            Text(pattern.task, style = MaterialTheme.typography.bodyMedium)
            val example = pattern.lines.first()
            Text("${example.cue} → ${example.model}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
