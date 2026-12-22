package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.WalkCard
import com.gleaped.italianlearning.domain.practice.WalkRound
import com.gleaped.italianlearning.speech.HandsFreeStatus
import com.gleaped.italianlearning.speech.HandsFreeVoice
import com.gleaped.italianlearning.speech.SpokenPrompt
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import java.time.LocalDate

/**
 * "In cammino": a hands-free round for a walk or the commute. The phone says an English cue,
 * leaves a pause to say the Italian aloud, then says the Italian twice. Nothing to tap or read.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalkScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val voice = remember { HandsFreeVoice(context) }
    DisposableEffect(Unit) {
        container.tts.stop()
        onDispose { voice.shutdown() }
    }
    val status by voice.status.collectAsState()
    val current by voice.current.collectAsState()
    val finished by voice.finished.collectAsState()

    var cards by remember { mutableStateOf<List<WalkCard>?>(null) }
    var round by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var pausedAt by remember { mutableIntStateOf(0) }
    var rate by remember { mutableStateOf(0.9f) }
    LaunchedEffect(round) {
        rate = container.settings.current().speechRate
        val all = container.learning.walkCards()
        // A fresh round leaves out the words of the last one, so "another round" is new material.
        val previous = cards?.map { it.id }?.toSet().orEmpty()
        val fresh = all.filter { it.id !in previous }
        cards = WalkRound.choose(fresh.ifEmpty { all }, LocalDate.now().toEpochDay())
        playing = false
        pausedAt = 0
    }
    val chosen = cards
    val steps = remember(chosen) { WalkRound.sequence(chosen?.size ?: 0) }
    val prompts = remember(chosen, steps) {
        chosen?.let { c -> steps.map { SpokenPrompt(c[it.card].english, c[it.card].italian) } }.orEmpty()
    }
    LaunchedEffect(finished) {
        if (finished) {
            playing = false
            container.learning.recordExtraPractice(prompts.size)
        }
    }

    // The round is listened to, not looked at, but the screen must stay on for it to keep playing.
    val view = LocalView.current
    DisposableEffect(playing) {
        view.keepScreenOn = playing
        onDispose { view.keepScreenOn = false }
    }

    fun start(from: Int) {
        voice.play(prompts, from, rate, WalkRound.ANSWER_PAUSE_MS, WalkRound.REPEAT_PAUSE_MS, WalkRound.AFTER_PAUSE_MS)
        playing = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("In cammino") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                chosen == null || status == HandsFreeStatus.STARTING ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                status != HandsFreeStatus.READY -> WalkMessage(
                    "Hands-free practice needs the phone's Italian voice. Install it in Android settings " +
                        "(Text-to-speech output, Speech Services by Google, Install voice data, Italian), then come back.",
                )
                chosen.isEmpty() -> WalkMessage(
                    "Nothing to practise yet. Words join this round once you have reviewed them at least once.",
                )
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val minutes = ((prompts.size * 9_000L) / 60_000L).coerceAtLeast(1)
                    Text(
                        "Put your earbuds in. You'll hear a word in English, then a pause: say the Italian " +
                            "out loud, then listen to the answer, twice. ${chosen.size} words, each three times, about $minutes min.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    if (voice.englishMissing) {
                        Text(
                            "No English voice is installed, so the English cues appear on screen instead of being spoken.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    val index = current.coerceIn(0, prompts.lastIndex)
                    val progress = if (finished) 1f else if (current < 0) 0f else (current + 1f) / prompts.size
                    ProgressBar(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                    when {
                        finished -> {
                            Text("Fatto!", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "${chosen.size} words, ${prompts.size} recalls out loud.",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                            )
                            Button(onClick = { round++ }, modifier = Modifier.fillMaxWidth()) { Text("Another round, new words") }
                            OutlinedButton(onClick = { start(0) }, modifier = Modifier.fillMaxWidth()) { Text("Same words again") }
                        }
                        current >= 0 -> {
                            Text(prompts[index].english, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                            // The answer is shown small and late: the point is to say it before hearing it.
                            Text(
                                prompts[index].italian,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                            Text("${index + 1} of ${prompts.size}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    if (!finished) {
                        if (playing) {
                            OutlinedButton(
                                onClick = {
                                    pausedAt = current.coerceAtLeast(0)
                                    voice.stop()
                                    playing = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Pause") }
                        } else {
                            Button(onClick = { start(pausedAt) }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (pausedAt > 0) "Resume" else "Start")
                            }
                        }
                    }
                    Text(
                        "Extra practice: your review schedule is not changed. Keep the app open with the screen on while it plays.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun WalkMessage(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
}
