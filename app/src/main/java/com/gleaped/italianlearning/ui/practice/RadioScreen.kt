package com.gleaped.italianlearning.ui.practice

import androidx.compose.runtime.mutableFloatStateOf
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import com.gleaped.italianlearning.ui.components.Loading
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.Radio
import com.gleaped.italianlearning.domain.practice.RadioLine
import com.gleaped.italianlearning.domain.practice.TableTalks
import com.gleaped.italianlearning.domain.practice.VoiceNotes
import com.gleaped.italianlearning.domain.reading.ReadAlong
import com.gleaped.italianlearning.speech.RadioPlayer
import com.gleaped.italianlearning.speech.RoomNoise
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * "Radio": the recordings of finished lessons, and the texts and episodes read, one after another at natural
 * speed, with no questions. Text hidden by default: listen first, look only if lost. When an episode is over
 * the next one begins by itself, except as a step of the day's session ([onFinished]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(onBack: () -> Unit, onFinished: (() -> Unit)? = null, finishLabel: String = "Finish") {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val radio = remember {
        // Words are counted line by line, because most rounds end when the bus does; the visit counts once.
        var counted = false
        RadioPlayer(context, container.tts) { line ->
            GuidedSessionHolder.touch()
            val first = !counted
            counted = true
            container.appScope.launch {
                if (first) container.learning.recordExtraPractice(1)
                container.settings.addRadioWords(line.words, LocalDate.now().toEpochDay())
            }
        }
    }
    DisposableEffect(Unit) {
        container.tts.stop()
        onDispose { radio.shutdown() }
    }
    val current by radio.current.collectAsState()
    val playing by radio.playing.collectAsState()
    val finished by radio.finished.collectAsState()
    val voiceless by radio.voiceless.collectAsState()

    var all by remember { mutableStateOf<List<RadioLine>?>(null) }
    var episode by remember { mutableStateOf<List<RadioLine>>(emptyList()) }
    var showText by remember { mutableStateOf(false) }
    var pace by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(Unit) {
        val done = container.learning.completedLessonIds.first()
        val units = container.content.load().units.values
        val lines = withContext(Dispatchers.Default) {
            units.flatMap { unit ->
                unit.lessons.filter { it.id in done }.flatMap { lesson ->
                    lesson.exercises.mapNotNull { e ->
                        when (e) {
                            is ListenChoose -> RadioLine(lesson.id, unit.level, e.audioText)
                            is ListenTranscribe -> RadioLine(lesson.id, unit.level, e.audioText)
                            // A text with gaps to fill is not one to listen to.
                            is Reading -> if (ReadAlong.canBeRead(e.passage)) {
                                RadioLine(lesson.id, unit.level, e.passage, ReadAlong.sentences(e.passage), lesson.title)
                            } else {
                                null
                            }
                            else -> null
                        }
                    }
                }
            }
        }
        // What was overheard once in Dal vivo, at the table and in the radio play comes by again, without questions.
        val memory = DrillMemoryRepository.get(context)
        memory.load()
        val talk = withContext(Dispatchers.IO) {
            fun read(path: String) = runCatching { context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrDefault("")
            fun met(drill: MemoryDrill) = DrillMemory.of(drill, memory.all.value).keys
            Radio.talk(LiveListening.parse(read("practice/dalvivo.txt")), met(MemoryDrill.LIVE)) +
                Radio.talk(TableTalks.parse(read("practice/tavolata.txt")).map { it.piece }, met(MemoryDrill.TABLE)) +
                Radio.talk(TableTalks.parse(read("practice/radiodramma.txt")).map { it.piece }, met(MemoryDrill.DRAMA)) +
                Radio.talk(VoiceNotes.parse(read("practice/vocali.txt")).map { it.piece }, met(MemoryDrill.NOTES))
        }
        episode = Radio.episode(lines + talk)
        all = lines + talk
    }

    // People and cups around the radio, on demand: understanding in a quiet room is only half of it.
    val noise = remember { RoomNoise(context, container.tts) }
    var noisy by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { noise.release() } }
    LaunchedEffect(noisy) {
        if (noisy) radio.playing.collect { if (it) noise.start() else noise.stop() } else noise.stop()
    }

    // Episodes that have followed by themselves since the learner last touched anything.
    var inARow by remember { mutableIntStateOf(1) }
    fun newEpisode(): List<RadioLine> = Radio.episode(all.orEmpty(), heard = episode.map { it.text }.toSet()).also { episode = it }
    fun play(from: Int) {
        inARow = 1
        radio.play(episode, from.coerceAtLeast(0), pace, Radio.PAUSE_MS)
    }
    fun nextEpisode() {
        radio.reset()
        newEpisode()
        play(0)
    }
    val inSession = onFinished != null
    DisposableEffect(inSession) {
        // Asked by the player itself, not by the screen: an episode often ends with the screen off.
        radio.onEnd = { if (inSession || inARow >= Radio.IN_A_ROW) null else newEpisode().also { inARow++ } }
        onDispose { radio.onEnd = { null } }
    }
    LaunchedEffect(all) {
        // A step of the session begins by itself: the phone is about to go back into the pocket.
        if (inSession && episode.isNotEmpty() && radio.current.value < 0) play(0)
    }
    ScreenOffListening(
        title = "Radio",
        playing = radio.playing,
        onPlay = { if (!radio.finished.value) play(radio.current.value) else if (inSession) play(0) else nextEpisode() },
        onPause = { radio.stop() },
        onNext = { if (radio.finished.value && !inSession) nextEpisode() else radio.skip() },
        onAgain = { play(radio.current.value) },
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
                all == null -> Loading(Modifier.align(Alignment.Center))
                voiceless && !container.tts.hasRecordings -> Text(
                    "Radio needs an Italian voice. Download the recorded voices in Impostazioni, Voci e audio, or install Italian for the phone's own voice in Android settings.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
                episode.isEmpty() -> Text(
                    "Radio plays the recordings and texts of lessons you have finished. Finish a lesson with listening in it and come back.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        "About ${Radio.minutes(episode)} minutes from lessons you’ve finished, at natural speed. No questions: just listen, with the screen off if you like.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChip(selected = showText, onClick = { showText = !showText }, label = { Text("Show text") })
                        listOf(SLOWER to "Slower", FASTER to "Faster").forEach { (speed, label) ->
                            ChoiceChip(
                                selected = pace == speed,
                                onClick = {
                                    pace = if (pace == speed) 1f else speed
                                    if (playing) play(current)
                                },
                                label = { Text(label) },
                            )
                        }
                        ChoiceChip(selected = noisy, onClick = { noisy = !noisy }, label = { Text("In a bar") })
                    }
                    val progress = when {
                        finished -> 1f
                        current < 0 -> 0f
                        else -> (current + 1f) / episode.size
                    }
                    ProgressBar(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    if (current in episode.indices && !finished) {
                        Text("${current + 1} of ${episode.size}", style = MaterialTheme.typography.labelMedium)
                        if (episode[current].title.isNotEmpty()) Text(episode[current].title, style = MaterialTheme.typography.titleMedium)
                        if (showText) {
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                LookupText(episode[current].text, modifier = Modifier.padding(16.dp))
                            }
                        }
                    }
                    if (finished) {
                        Text("Fine della puntata.", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        if (onFinished != null) {
                            Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) { Text(finishLabel) }
                        } else {
                            Button(onClick = { nextEpisode() }, modifier = Modifier.fillMaxWidth()) { Text("Next episode") }
                        }
                        OutlinedButton(onClick = { play(0) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Play it again")
                        }
                    } else if (playing) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { radio.stop() }, modifier = Modifier.weight(1f)) { Text("Pause") }
                            OutlinedButton(
                                onClick = { radio.skip() },
                                modifier = Modifier.weight(1f),
                            ) { Text("Skip") }
                        }
                        OutlinedButton(
                            onClick = { play(current) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Again") }
                    } else {
                        Button(
                            onClick = { play(current) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (current > 0) "Continua" else "Play") }
                    }
                }
            }
        }
    }
}

private const val SLOWER = 0.8f

/** About as fast as friends talk among themselves. */
private const val FASTER = 1.25f
