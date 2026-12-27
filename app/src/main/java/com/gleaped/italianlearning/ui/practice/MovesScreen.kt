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
import androidx.compose.material3.OutlinedButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.MoveFit
import com.gleaped.italianlearning.domain.practice.MoveLine
import com.gleaped.italianlearning.domain.practice.MoveResult
import com.gleaped.italianlearning.domain.practice.Moves
import com.gleaped.italianlearning.domain.speech.Patience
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

private enum class MovePhase { SETUP, TALKING, SUMMARY }

/** The microphone opens this long after the last word, so it does not hear the echo. */
private const val MIC_DELAY_MS = 250L

/**
 * "La tua mossa": the learner first sees which move is wanted, then hears somebody speak and makes it: agrees, breaks
 * in, asks what was meant. What the app does not know, the learner compares with two good answers.
 */
@Composable
fun MovesScreen(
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
    var all by remember { mutableStateOf<List<MoveLine>>(emptyList()) }
    var phase by remember { mutableStateOf(MovePhase.SETUP) }
    var items by remember { mutableStateOf<List<MoveLine>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<MoveResult?>(null) }
    // Whether the answer counts; for one the app does not know, only once the learner has said so.
    var fits by remember { mutableStateOf<Boolean?>(null) }
    var shown by remember { mutableStateOf(false) }
    var hinted by remember { mutableStateOf(false) }
    var missed by remember { mutableStateOf<List<MoveLine>>(emptyList()) }
    var listenNow by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) { onDispose { tts.stop() } }
    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) {
            runCatching {
                Moves.parse(context.assets.open("practice/moves.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }

    /** Says the line, then opens the microphone unless the learner has already answered or moved on. */
    fun tell(line: MoveLine) {
        val at = index
        tts.speakSequence(listOf(line.line), second = null) {
            scope.launch {
                delay(MIC_DELAY_MS)
                if (phase == MovePhase.TALKING && index == at && result == null) listenNow++
            }
        }
    }

    fun show(at: Int) {
        index = at
        said = null
        result = null
        fits = null
        shown = false
        hinted = false
        // Back to nothing: a microphone new on the screen would take the last number for a new one.
        listenNow = 0
        tell(items[at])
    }

    fun start() {
        items = Moves.round(all, DrillMemory.of(MemoryDrill.MOVES, memory.all.value), today, level ?: "B1")
        missed = emptyList()
        phase = MovePhase.TALKING
        show(0)
    }

    fun settle(line: MoveLine, good: Boolean) {
        fits = good
        if (!good) missed = missed + line
        scope.launch { memory.record(MemoryDrill.MOVES, line.id, good, today) }
    }

    fun answer(line: MoveLine, heard: List<String>) {
        if (result != null) return
        tts.stop()
        GuidedSessionHolder.touch()
        val (words, r) = Moves.check(heard.filter { it.isNotBlank() }, line)
        said = words.takeIf { it.isNotBlank() }
        result = r
        // The same phrases as in the repertoire of Progressi, said by the learner, unless they were read out.
        if (words.isNotBlank() && !hinted) container.appScope.launch {
            container.phrases.record(words)
            container.talkLog.add(words)
            container.words.record(words)
        }
        when (r.fit) {
            // A phrase read off the screen comes back sooner.
            MoveFit.FITS, MoveFit.BARE -> settle(line, !hinted)
            MoveFit.UNSURE -> if (said == null) settle(line, false)
        }
    }

    LaunchedEffect(phase) {
        if (phase == MovePhase.SUMMARY && items.isNotEmpty()) container.learning.recordExtraPractice(items.size)
    }

    DrillScaffold("La tua mossa", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                MovePhase.SETUP -> {
                    Text("Hai ragione, però… Scusa se ti interrompo… A proposito…", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "A conversation is steered with small phrases. You see the move to make, somebody speaks, and you make it: " +
                            "agree, disagree politely, buy time, break in, change the subject, take your leave.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.MOVES, all.size)
                    CheckButton(enabled = all.isNotEmpty() && settings != null && level != null, onClick = { start() }, label = "Inizia")
                }

                MovePhase.TALKING -> {
                    val line = items[index]
                    val r = result
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${index + 1} of ${items.size}", style = MaterialTheme.typography.labelMedium)
                            Text(line.kind.italian, style = MaterialTheme.typography.headlineSmall)
                            Text(line.kind.task + ".", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (shown || r != null) {
                            Column(Modifier.weight(1f)) {
                                LookupText(line.line, style = MaterialTheme.typography.titleLarge)
                                if (r != null) Text(line.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text("Ascolta, poi tocca a te", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        }
                        SpeakerButton(line.line, label = "Listen again")
                    }
                    if (hinted && r == null) Text(line.models.first(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                    SpeakOrType(
                        answered = r != null,
                        speechEnabled = settings?.speechNow() ?: true,
                        onResponses = { answer(line, it) },
                        onSkip = { answer(line, emptyList()) },
                        clearAfterAnswer = true,
                        listenNow = listenNow,
                        patience = Patience.TALKING,
                        between = {
                            if (!shown) TextButton(onClick = { shown = true }) { Text("Show the words") }
                            if (!hinted) TextButton(onClick = { hinted = true }) { Text("Give me an answer") }
                        },
                    )
                    if (r != null) {
                        said?.let { Text("You: $it", style = MaterialTheme.typography.bodyLarge) }
                        when {
                            r.fit == MoveFit.FITS -> VerdictLine("Ben giocata!", good = true)
                            r.fit == MoveFit.BARE -> {
                                VerdictLine("Giusto!", good = true)
                                Text("Next time add a few words of your own, so the other person has something to go on.", style = MaterialTheme.typography.bodyMedium)
                            }
                            said == null -> VerdictLine("Si può dire così:", good = true)
                            else -> {
                                r.other?.let { Text("That sounds like a phrase ${it.use}.", style = MaterialTheme.typography.bodyMedium) }
                                Text("The app doesn't know this one. Does it do the same as these?", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        line.models.forEach { model ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LookupText(model, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                SpeakerButton(model, label = "Listen: $model")
                            }
                        }
                        if (fits == null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = { settle(line, true) }, modifier = Modifier.weight(1f)) { Text("Yes") }
                                OutlinedButton(onClick = { settle(line, false) }, modifier = Modifier.weight(1f)) { Text("Not really") }
                            }
                        } else {
                            CheckButton(
                                enabled = true,
                                onClick = { if (index + 1 < items.size) show(index + 1) else phase = MovePhase.SUMMARY },
                                label = "Continua",
                            )
                        }
                    }
                }

                MovePhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("${items.size - missed.size} of ${items.size} moves made.", style = MaterialTheme.typography.bodyLarge)
                    DrillMemorySummary(missed.size)
                    if (missed.isNotEmpty()) {
                        Text("Worth another look:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { Text("${it.kind.italian}: ${it.models.first()}", style = MaterialTheme.typography.bodyMedium) }
                    }
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Read how it works",
                        onChange = { phase = MovePhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}
