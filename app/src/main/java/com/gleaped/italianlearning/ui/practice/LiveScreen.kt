package com.gleaped.italianlearning.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.LivePiece
import com.gleaped.italianlearning.domain.practice.LiveStage
import com.gleaped.italianlearning.domain.practice.LiveTurn
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.speech.LiveStudio
import com.gleaped.italianlearning.speech.LiveTake
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

private enum class LivePhase { SETUP, LISTENING, SUMMARY }

/**
 * "Dal vivo": a few lines between people in a bar, on the phone, in a station. One question, then the words,
 * what there was to hear in them, and the same talk without the noise, to close the gap between ear and page.
 */
@Composable
fun LiveScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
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
    val studio = remember { LiveStudio(context, tts) }
    val today = remember { LocalDate.now().toEpochDay() }
    var all by remember { mutableStateOf<List<LivePiece>>(emptyList()) }
    var phase by remember { mutableStateOf(LivePhase.SETUP) }
    var pieces by remember { mutableStateOf<List<LivePiece>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    // The stage a piece began at: an answer may move the ladder, and "Listen again" must not change under the learner.
    var stage by remember { mutableStateOf(LiveListening.stage(1)) }
    var take by remember { mutableStateOf<LiveTake?>(null) }
    var voiceless by remember { mutableStateOf(false) }
    var hearings by remember { mutableIntStateOf(0) }
    var options by remember { mutableStateOf<List<String>>(emptyList()) }
    var picked by remember { mutableStateOf<String?>(null) }
    var missed by remember { mutableStateOf<List<LivePiece>>(emptyList()) }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            studio.clear()
        }
    }
    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) {
            runCatching {
                LiveListening.parse(context.assets.open("practice/dalvivo.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }

    fun hear(t: LiveTake) {
        if (picked == null) hearings++
        tts.playFiles(listOf(t.scene), stage.speed)
    }

    fun show(at: Int) {
        tts.stop()
        index = at
        stage = LiveListening.stage(ladder.stage)
        take = null
        voiceless = false
        hearings = 0
        picked = null
        options = LiveListening.options(pieces[at], Random(System.nanoTime()))
    }

    fun start() {
        pieces = LiveListening.round(all, level ?: "B1", DrillMemory.of(MemoryDrill.LIVE, memory.all.value), today)
        missed = emptyList()
        phase = LivePhase.LISTENING
        show(0)
    }

    fun answer(piece: LivePiece, option: String) {
        if (picked != null) return
        picked = option
        val right = option == piece.right
        if (!right) missed = missed + piece
        scope.launch {
            container.settings.setLiveLadder(LiveListening.next(ladder, right, hearings))
            memory.record(MemoryDrill.LIVE, piece.id, right, today)
            container.settings.addRadioWords(piece.turns.sumOf { t -> t.text.split(' ').size }, today)
        }
    }

    CountAnswers(if (phase == LivePhase.LISTENING) index + (if (picked != null) 1 else 0) else 0)

    LaunchedEffect(phase, index, pieces) {
        val piece = pieces.getOrNull(index)
        if (phase != LivePhase.LISTENING || piece == null) return@LaunchedEffect
        val made = studio.take(piece, stage)
        take = made
        voiceless = made == null
        if (made != null) hear(made)
    }

    DrillScaffold("Dal vivo", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                LivePhase.SETUP -> {
                    Text("Gli italiani, quelli veri", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "A few seconds of real talk: in a bar, on a bad line, in a station. Catch what it is about and answer one question. " +
                            "You don't need every word. As you follow it at the first go, people speak faster and it gets louder around them.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    StageLine(LiveListening.stage(ladder.stage))
                    DrillMemoryNote(MemoryDrill.LIVE, all.size)
                    CheckButton(enabled = all.isNotEmpty() && level != null, onClick = { start() }, label = "Inizia")
                }

                LivePhase.LISTENING -> {
                    val piece = pieces[index]
                    val chosen = picked
                    ProgressBar(progress = { index.toFloat() / pieces.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${index + 1} of ${pieces.size} · ${stage.italian}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(piece.place.italian, style = MaterialTheme.typography.headlineSmall)
                    val ready = take
                    if (voiceless) {
                        Text(
                            "This needs an Italian voice. Download the recorded voices in Impostazioni, Voci e audio, or install Italian for the phone's own voice in Android settings.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        return@Column
                    }
                    FilledTonalButton(
                        onClick = { ready?.let(::hear) },
                        enabled = ready != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(if (ready == null) "Un attimo…" else "Ascolta di nuovo") }
                    LookupText(piece.question, style = MaterialTheme.typography.titleMedium)
                    options.forEach { option ->
                        val colors = when {
                            chosen == null -> ButtonDefaults.outlinedButtonColors()
                            option == piece.right -> ButtonDefaults.outlinedButtonColors(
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
                            onClick = { answer(piece, option) },
                            enabled = chosen == null && ready != null,
                            colors = colors,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(option) }
                    }
                    if (chosen != null && ready != null) {
                        val right = chosen == piece.right
                        VerdictLine(if (!right) "Non proprio." else if (hearings <= 1) "Al primo colpo!" else "Giusto!", good = right)
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                piece.turns.forEach { TurnLine(it) }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            LookupText(piece.note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                        Text("Read along, then try it in the noise once more.", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = { tts.playFiles(ready.clean, CLEAN_SPEED, CLEAN_GAP_MS) },
                                modifier = Modifier.weight(1f),
                            ) { Text("Senza rumore") }
                            OutlinedButton(onClick = { hear(ready) }, modifier = Modifier.weight(1f)) { Text("Dal vivo") }
                        }
                        CheckButton(
                            enabled = true,
                            onClick = {
                                tts.stop()
                                if (index + 1 < pieces.size) show(index + 1) else phase = LivePhase.SUMMARY
                            },
                            label = "Continua",
                        )
                    }
                }

                LivePhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("You followed ${pieces.size - missed.size} of ${pieces.size}.", style = MaterialTheme.typography.bodyLarge)
                    StageLine(LiveListening.stage(ladder.stage))
                    DrillMemorySummary(missed.size)
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Read how it works",
                        onChange = { phase = LivePhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

/** Where the learner is between "Con calma" and "Nella confusione". */
@Composable
private fun StageLine(stage: LiveStage) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Step ${stage.number} of ${LiveListening.STAGES.size}: ${stage.italian}", style = MaterialTheme.typography.titleMedium)
        Text(stage.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ProgressBar(progress = { stage.number.toFloat() / LiveListening.STAGES.size }, modifier = Modifier.fillMaxWidth())
    }
}

/** What somebody said, with the stretch worth hearing in colour. */
@Composable
private fun TurnLine(turn: LiveTurn) {
    val accent = MaterialTheme.colorScheme.primary
    val text = remember(turn, accent) {
        buildAnnotatedString {
            append("– ")
            val from = length
            append(turn.text)
            turn.marked.forEach { addStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold), from + it.first, from + it.last + 1) }
        }
    }
    LookupText(text)
}

/** The lines alone are for the eye and the ear together: unhurried, with a breath between them. */
private const val CLEAN_SPEED = 0.9f
private const val CLEAN_GAP_MS = 300L
