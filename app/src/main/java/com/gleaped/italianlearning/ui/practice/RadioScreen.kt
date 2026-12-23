package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.content.ListenTranscribe
import com.gleaped.italianlearning.domain.practice.Radio
import com.gleaped.italianlearning.domain.practice.RadioLine
import com.gleaped.italianlearning.speech.RadioPlayer
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import kotlinx.coroutines.flow.first

/**
 * "Radio": the listening recordings of finished lessons, one after another at natural speed,
 * with no questions. Text hidden by default: listen first, look only if lost.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val radio = remember { RadioPlayer(context, container.tts) }
    DisposableEffect(Unit) {
        container.tts.stop()
        onDispose { radio.shutdown() }
    }
    val current by radio.current.collectAsState()
    val playing by radio.playing.collectAsState()
    val finished by radio.finished.collectAsState()
    val voiceless by radio.voiceless.collectAsState()

    var all by remember { mutableStateOf<List<RadioLine>?>(null) }
    var episodeNo by remember { mutableIntStateOf(0) }
    var showText by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val done = container.learning.completedLessonIds.first()
        val units = container.content.load().units.values
        all = units.flatMap { unit ->
            unit.lessons.filter { it.id in done }.flatMap { lesson ->
                lesson.exercises.mapNotNull { e ->
                    when (e) {
                        is ListenChoose -> e.audioText
                        is ListenTranscribe -> e.audioText
                        else -> null
                    }?.let { RadioLine(lesson.id, unit.level, it) }
                }
            }
        }
    }
    val episode = remember(all, episodeNo) { all?.let { Radio.episode(it) }.orEmpty() }
    // Collected, not read as state: an episode often ends with the screen off.
    LaunchedEffect(episode) {
        radio.finished.collect { done -> if (done && radio.audible) container.learning.recordExtraPractice(episode.size) }
    }
    ScreenOffListening(
        title = "Radio",
        playing = radio.playing,
        onPlay = {
            val from = if (radio.finished.value) 0 else radio.current.value.coerceAtLeast(0)
            radio.play(episode.map { it.text }, from, slow, Radio.PAUSE_MS)
        },
        onPause = { radio.stop() },
    )

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Radio") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                all == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                voiceless && !container.tts.hasRecordings -> Text(
                    "Radio needs an Italian voice. Download the recorded voices in Impostazioni, Voci e audio, or install Italian for the phone's own voice in Android settings.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
                episode.isEmpty() -> Text(
                    "Radio plays the recordings of lessons you have finished. Finish a lesson with listening in it and come back.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        "${episode.size} recordings from lessons you've finished, at natural speed, about ${Radio.minutes(episode)} min. " +
                            "No questions: just listen, with the screen off if you like. Hearing what you already understand, again and again, is how listening gets fast.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = showText, onClick = { showText = !showText }, label = { Text("Show text") })
                        FilterChip(
                            selected = slow,
                            onClick = {
                                slow = !slow
                                if (playing) radio.play(episode.map { it.text }, current.coerceAtLeast(0), slow, Radio.PAUSE_MS)
                            },
                            label = { Text("Slower") },
                        )
                    }
                    val progress = when {
                        finished -> 1f
                        current < 0 -> 0f
                        else -> (current + 1f) / episode.size
                    }
                    ProgressBar(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    if (current in episode.indices && !finished) {
                        Text("${current + 1} of ${episode.size}", style = MaterialTheme.typography.labelMedium)
                        if (showText) {
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                LookupText(episode[current].text, modifier = Modifier.padding(16.dp))
                            }
                        }
                    }
                    if (finished) {
                        Text("Fine della puntata.", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        Button(onClick = {
                            radio.reset()
                            episodeNo++
                        }, modifier = Modifier.fillMaxWidth()) { Text("Next episode") }
                        OutlinedButton(onClick = { radio.play(episode.map { it.text }, 0, slow, Radio.PAUSE_MS) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Play it again")
                        }
                    } else if (playing) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { radio.stop() }, modifier = Modifier.weight(1f)) { Text("Pause") }
                            OutlinedButton(
                                onClick = { radio.play(episode.map { it.text }, (current + 1).coerceAtMost(episode.lastIndex), slow, Radio.PAUSE_MS) },
                                modifier = Modifier.weight(1f),
                            ) { Text("Skip") }
                        }
                        OutlinedButton(
                            onClick = { radio.play(episode.map { it.text }, current.coerceAtLeast(0), slow, Radio.PAUSE_MS) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Again") }
                    } else {
                        Button(
                            onClick = { radio.play(episode.map { it.text }, current.coerceAtLeast(0), slow, Radio.PAUSE_MS) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (current > 0) "Resume" else "Play") }
                    }
                }
            }
        }
    }
}
