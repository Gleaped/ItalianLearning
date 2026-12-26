package com.gleaped.italianlearning.ui.practice

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.SmallGap
import com.gleaped.italianlearning.domain.practice.SmallVerdict
import com.gleaped.italianlearning.domain.practice.SmallWords
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.srs.CoreWords
import com.gleaped.italianlearning.speech.TtsManager
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.lesson.CheckButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

private enum class SmallPhase { SETUP, ASKING, SUMMARY }

/**
 * "Parole piccole": a sentence is heard at a pace that grows with the ear; the learner writes only the run of
 * small words that is left open in it, then hears it slowly and at full speed with the words in view.
 */
@Composable
fun SmallWordsScreen(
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
    val ladder by container.settings.smallLadder.collectAsStateWithLifecycle(LiveLadder())
    val memory = remember { DrillMemoryRepository.get(context) }
    val today = remember { LocalDate.now().toEpochDay() }
    var written by remember { mutableStateOf<List<SmallGap>>(emptyList()) }
    var core by remember { mutableStateOf<List<SmallGap>>(emptyList()) }
    var real by remember { mutableStateOf<List<SmallGap>>(emptyList()) }
    var phase by remember { mutableStateOf(SmallPhase.SETUP) }
    var gaps by remember { mutableStateOf<List<SmallGap>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    // The speed a sentence began at: an answer may move the ladder.
    var speed by remember { mutableStateOf(1f) }
    var sound by remember { mutableStateOf<File?>(null) }
    var voiceless by remember { mutableStateOf(false) }
    var hearings by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var verdict by remember { mutableStateOf<SmallVerdict?>(null) }
    var missed by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) { onDispose { tts.stop() } }
    LaunchedEffect(Unit) {
        memory.load()
        withContext(Dispatchers.IO) {
            fun read(path: String) = runCatching { context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrNull()
            val own = read("practice/piccole.txt")?.let(SmallWords::parse).orEmpty()
            val others = read(CoreWords.ASSET)?.let { SmallWords.gaps(CoreWords.parse(it).words) }.orEmpty()
            Triple(own, others, read("practice/voci.txt")?.let(SmallWords::parse).orEmpty())
        }.let { (own, others, people) ->
            written = own
            core = others
            real = people
        }
    }

    fun hear(file: File, at: Float) {
        if (verdict == null) hearings++
        tts.playFiles(listOf(file), at)
    }

    fun show(at: Int) {
        tts.stop()
        index = at
        speed = SmallWords.SPEEDS[(ladder.stage - 1).coerceIn(SmallWords.SPEEDS.indices)]
        sound = null
        voiceless = false
        hearings = 0
        typed = ""
        verdict = null
    }

    fun start() {
        gaps = SmallWords.round(written, core, level ?: "B1", DrillMemory.of(MemoryDrill.SMALL, memory.all.value), today, real = real)
        missed = 0
        phase = SmallPhase.ASKING
        show(0)
    }

    fun check(gap: SmallGap) {
        if (verdict != null || typed.isBlank()) return
        val v = SmallWords.judge(typed, gap)
        verdict = v
        val right = v != SmallVerdict.WRONG
        if (!right) missed++
        scope.launch {
            container.settings.setSmallLadder(SmallWords.next(ladder, right, hearings))
            memory.record(MemoryDrill.SMALL, gap.id, right, today)
        }
    }

    CountAnswers(if (phase == SmallPhase.ASKING) index + (if (verdict != null) 1 else 0) else 0)

    LaunchedEffect(phase, index, gaps) {
        val gap = gaps.getOrNull(index)
        if (phase != SmallPhase.ASKING || gap == null) return@LaunchedEffect
        val file = soundOf(gap, tts, context)
        sound = file
        voiceless = file == null
        if (file != null) hear(file, speed)
    }

    DrillScaffold("Parole piccole", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                SmallPhase.SETUP -> {
                    Text("Quello che sparisce", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "When Italians speak fast, the little words melt together: gliel'ho, ce n'è, me lo, con i. " +
                            "Hear a sentence and write only the ones left open. As you catch them, the next ones come quicker. From B1 on, some are said by real people.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    SpeedLine(ladder.stage)
                    DrillMemoryNote(MemoryDrill.SMALL, written.size + core.size + real.size)
                    Text(
                        "The real people read aloud for FLEURS (Google, licence CC BY 4.0, huggingface.co/datasets/google/fleurs). Pauses are cut and the loudness is evened out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CheckButton(enabled = written.isNotEmpty() && level != null, onClick = { start() }, label = "Inizia")
                }

                SmallPhase.ASKING -> {
                    val gap = gaps[index]
                    val result = verdict
                    val file = sound
                    ProgressBar(progress = { index.toFloat() / gaps.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${index + 1} of ${gaps.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (gap.clip != null) {
                        Text(
                            "Una persona vera, not one of the app's voices",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (voiceless) {
                        Text(
                            "This needs an Italian voice. Download the recorded voices in Impostazioni, Voci e audio, or install Italian for the phone's own voice in Android settings.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        return@Column
                    }
                    FilledTonalButton(
                        onClick = { file?.let { hear(it, speed) } },
                        enabled = file != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(if (file == null) "Un attimo…" else "Ascolta di nuovo") }
                    if (result == null) {
                        Text(
                            gap.before + OPEN + gap.after,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.semantics { contentDescription = gap.before + " puntini " + gap.after },
                        )
                        AnswerField(
                            value = typed,
                            onValueChange = { typed = it },
                            enabled = true,
                            onDone = { check(gap) },
                            label = if (gap.words == 1) "One small word" else "${gap.words} small words",
                        )
                        CheckButton(enabled = typed.isNotBlank(), onClick = { check(gap) }, label = "Controlla")
                    } else {
                        VerdictLine(
                            when (result) {
                                SmallVerdict.RIGHT -> if (hearings <= 1) "Al primo colpo!" else "Giusto!"
                                SmallVerdict.SAME_SOUND -> "Orecchio giusto! Si scrive «${gap.answer}»."
                                SmallVerdict.WRONG -> "Era «${gap.answer}»."
                            },
                            good = result != SmallVerdict.WRONG,
                        )
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Sentence(gap)
                                if (result != SmallVerdict.RIGHT) {
                                    Text("You wrote: $typed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        SmallWords.note(gap)?.let { note ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                                Text(note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { file?.let { hear(it, SLOW) } }, modifier = Modifier.weight(1f)) { Text("Piano") }
                            OutlinedButton(onClick = { file?.let { hear(it, SmallWords.SPEEDS.last()) } }, modifier = Modifier.weight(1f)) { Text("Veloce") }
                        }
                        CheckButton(
                            enabled = true,
                            onClick = {
                                tts.stop()
                                if (index + 1 < gaps.size) show(index + 1) else phase = SmallPhase.SUMMARY
                            },
                            label = "Continua",
                        )
                    }
                }

                SmallPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("You caught ${gaps.size - missed} of ${gaps.size}.", style = MaterialTheme.typography.bodyLarge)
                    SpeedLine(ladder.stage)
                    DrillMemorySummary(missed)
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Read how it works",
                        onChange = { phase = SmallPhase.SETUP },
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
private fun SpeedLine(stage: Int) {
    val at = stage.coerceIn(1, SmallWords.SPEEDS.size)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Speed $at of ${SmallWords.SPEEDS.size}", style = MaterialTheme.typography.titleMedium)
        ProgressBar(progress = { at.toFloat() / SmallWords.SPEEDS.size }, modifier = Modifier.fillMaxWidth())
    }
}

/** The whole sentence, with what was left open in colour. */
@Composable
private fun Sentence(gap: SmallGap) {
    val accent = MaterialTheme.colorScheme.primary
    val text = remember(gap, accent) {
        buildAnnotatedString {
            append(gap.text)
            addStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold), gap.gap.first, gap.gap.last + 1)
        }
    }
    LookupText(text, style = MaterialTheme.typography.titleLarge)
}

/** The real person or the recorded voice saying the sentence, or the phone's own voice; null when there is none. */
private suspend fun soundOf(gap: SmallGap, tts: TtsManager, context: Context): File? {
    gap.clip?.let { clip -> realVoice(clip, context)?.let { return it } }
    val text = gap.text
    val second = AudioKey.autoVoice(text) == AudioKey.VOICE_SECOND
    tts.talkerFile(text, if (second) 'b' else 'a')?.let { return it }
    val file = File(context.cacheDir, "small.wav")
    return file.takeIf { tts.write(text, second, it) }
}

/** The player reads files only, so the recording is copied out of the app first. */
private suspend fun realVoice(clip: String, context: Context): File? = withContext(Dispatchers.IO) {
    runCatching {
        val file = File(context.cacheDir, "real.ogg")
        context.assets.open("voices/real/$clip.ogg").use { from -> file.outputStream().use { from.copyTo(it) } }
        file
    }.getOrNull()
}

private const val OPEN = "_____"
private const val SLOW = 0.7f
