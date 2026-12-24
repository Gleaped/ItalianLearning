package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.components.ChoiceChip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.RectangleShape
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.rememberPracticeLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gleaped.italianlearning.data.practice.FluencyRepository
import com.gleaped.italianlearning.domain.practice.Fluency
import com.gleaped.italianlearning.domain.practice.FluencyMeasure
import com.gleaped.italianlearning.domain.practice.FluencySession
import com.gleaped.italianlearning.domain.progress.ExamClock
import com.gleaped.italianlearning.domain.writing.Diary
import com.gleaped.italianlearning.speech.AnswerRecorder
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gleaped.italianlearning.ui.components.ProgressBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class FluencyPhase { SETUP, SPEAKING, PAUSED, BETWEEN, DONE }

/**
 * Scioltezza: tell the same story three times, in 2:00, 1:30 and 1:00. Each round is measured from
 * the microphone level (how much of the time was speech, how many long pauses), so the learner
 * sees fluency grow within minutes. The audio stays on the phone and only the last round is kept,
 * until the screen is left.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FluencyScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val repo = remember { FluencyRepository.get(context) }
    val recorder = remember { AnswerRecorder(context, "fluency-round.m4a") }
    DisposableEffect(Unit) { onDispose { recorder.release() } }

    val today = LocalDate.now().toEpochDay()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val level = picked ?: rememberPracticeLevel(Diary.LEVELS)
    var shift by rememberSaveable { mutableIntStateOf(0) }
    val prompt = Diary.promptFor(today + PROMPT_OFFSET, level, shift)
    val seconds = Fluency.roundSeconds(level)

    var phase by remember { mutableStateOf(FluencyPhase.SETUP) }
    var round by remember { mutableIntStateOf(0) }
    var elapsed by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<FluencyMeasure>() }
    var last by remember { mutableStateOf<FluencySession?>(null) }
    LaunchedEffect(Unit) { last = repo.sessions().lastOrNull() }

    val limit = seconds.getOrElse(round) { 60 }
    val levels = remember { ArrayList<Int>() }

    fun finishRound() {
        recorder.stop()
        results += Fluency.measure(levels.toList())
        if (round >= seconds.lastIndex) {
            phase = FluencyPhase.DONE
            val session = FluencySession(today, results.toList())
            container.appScope.launch {
                repo.add(session)
                container.learning.recordExtraPractice(session.rounds.size)
            }
        } else {
            phase = FluencyPhase.BETWEEN
        }
    }

    fun beginRound() {
        container.tts.stop()
        recorder.stopPlayback()
        playing = false
        levels.clear()
        elapsed = 0
        if (recorder.start()) {
            problem = null
            phase = FluencyPhase.SPEAKING
        } else {
            problem = "The microphone could not be opened. Another app may be using it."
            // The round is still to be told: it waits, instead of being passed over.
            if (round > 0) phase = FluencyPhase.PAUSED
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            beginRound()
        } else {
            problem = "The microphone is needed to measure your speech. You can allow it in the phone's app settings."
            if (round > 0) phase = FluencyPhase.PAUSED
        }
    }
    fun start() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) beginRound()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(phase, round) {
        if (phase != FluencyPhase.SPEAKING) return@LaunchedEffect
        recorder.level() // reset the peak
        var ticks = 0
        while (ticks * Fluency.SAMPLE_MS < limit * 1000) {
            delay(Fluency.SAMPLE_MS.toLong())
            levels += recorder.level()
            ticks++
            elapsed = ticks * Fluency.SAMPLE_MS / 1000
        }
        finishRound()
    }
    KeepScreenOn(phase == FluencyPhase.SPEAKING)
    // A round cut off by a call or a locked phone is not measured: its silence was not the learner's.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (phase == FluencyPhase.SPEAKING) {
            recorder.stop()
            phase = if (round == 0) FluencyPhase.SETUP else FluencyPhase.PAUSED
            problem = "The round stopped when you left the app, so it doesn't count. Start it again when you're ready."
        }
    }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Scioltezza") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(prompt.italian, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(prompt.english, style = MaterialTheme.typography.bodyMedium)
                    Text("Useful here: ${prompt.focus}", style = MaterialTheme.typography.bodySmall)
                }
            }
            when (phase) {
                FluencyPhase.SETUP -> {
                    Text(
                        "Tell the same story three times: in ${seconds[0]} seconds, then ${seconds[1]}, then ${seconds[2]}. Keep the content and say it faster each time. " +
                            "Repeating under time pressure moves the effort from finding words to saying them, and that is fluency.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "The app listens only for when you speak and when you pause. Nothing is sent anywhere, and the recording is deleted when you leave.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Diary.LEVELS.forEach { l -> ChoiceChip(selected = level == l, onClick = { picked = l; shift = 0 }, label = { Text(l) }) }
                    }
                    TextButton(onClick = { shift++ }, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) { Text("Another topic") }
                    last?.let { s ->
                        val a = s.rounds.first()
                        val b = s.rounds.last()
                        Text(
                            "Last time: spoke ${a.speakingShare}% of round 1 and ${b.speakingShare}% of round ${s.rounds.size}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Round 1 · ${ExamClock.format(seconds[0])}") }
                }
                FluencyPhase.PAUSED -> {
                    Text("Round ${round + 1} of 3", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Start round ${round + 1} again") }
                }
                FluencyPhase.SPEAKING -> {
                    Text("Round ${round + 1} of 3", style = MaterialTheme.typography.titleMedium)
                    Text(ExamClock.format(limit - elapsed), style = MaterialTheme.typography.displayMedium)
                    ProgressBar(progress = { elapsed.toFloat() / limit }, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (round == 0) "Speak in full sentences. If a word won't come, say it another way and keep going."
                        else "Same story, less time. Keep it all in, just faster.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = { finishRound() }, modifier = Modifier.fillMaxWidth()) { Text("I've finished") }
                }
                FluencyPhase.BETWEEN -> {
                    results.lastOrNull()?.let { RoundLine(round + 1, it) }
                    val next = seconds[round + 1]
                    Text("Now the same story again, in ${ExamClock.format(next)}.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { round++; start() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Round ${round + 2} · ${ExamClock.format(next)}")
                    }
                }
                FluencyPhase.DONE -> {
                    Text("Fatto!", style = MaterialTheme.typography.headlineSmall)
                    results.forEachIndexed { i, m -> RoundLine(i + 1, m) }
                    Fluency.verdict(results)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    if (recorder.hasRecording) {
                        OutlinedButton(
                            onClick = {
                                if (playing) {
                                    recorder.stopPlayback()
                                    playing = false
                                } else {
                                    playing = recorder.play { playing = false }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (playing) "Stop" else "Listen to your last round") }
                    }
                    Button(
                        onClick = {
                            results.clear()
                            round = 0
                            shift++
                            phase = FluencyPhase.SETUP
                            scope.launch { last = repo.sessions().lastOrNull() }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Another topic") }
                    if (onFinished != null) {
                        CheckButton(enabled = true, onClick = onFinished, label = finishLabel)
                    } else {
                        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                    }
                }
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun RoundLine(number: Int, m: FluencyMeasure) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Round $number", style = MaterialTheme.typography.titleMedium)
        Text(
            if (m.seconds == 0) "No speech was picked up. Hold the phone a little closer."
            else "Speaking ${m.speakingShare}% of the time · ${m.longPauses} long pauses" +
                if (m.longPauses > 0) " (longest ${m.longestPause} s)" else "",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Days ahead of the diary's question, so that both do not ask the same thing on one day. */
private const val PROMPT_OFFSET = 5L
