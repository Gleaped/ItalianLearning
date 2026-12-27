package com.gleaped.italianlearning.ui.lesson

import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.domain.oral.ExamTask
import com.gleaped.italianlearning.domain.oral.Fluency
import com.gleaped.italianlearning.domain.oral.FluencyMeter
import com.gleaped.italianlearning.domain.oral.OralFeedback
import com.gleaped.italianlearning.domain.progress.ExamClock
import com.gleaped.italianlearning.speech.AnswerRecorder
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gleaped.italianlearning.ui.components.RichText
import com.gleaped.italianlearning.ui.oral.WrittenDown
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A good retelling runs one to two minutes, like the summary in the CELI oral. */
private val RETELLING = ExamTask(kind = "text", title = "Racconta il testo", examiner = emptyList(), minSeconds = 45, maxSeconds = 120)

private val RETELLING_HEARD = RETELLING.copy(title = "Racconta quello che hai sentito", minSeconds = 20)

/** "Racconta il testo": after a reading, tell it back in your own words and compare with the text. */
@Composable
fun RetellCard(text: Reading) {
    TellItCard(
        task = RETELLING,
        fileName = "retelling.m4a",
        invitation = "Tell it in your own words for about a minute, without looking. Then listen back and compare. It isn't scored.",
        cue = "Chi, dove, che cosa è successo, e che cosa ne pensi.",
        compareLabel = "Compare with the text",
        original = { RichText(text.passage) },
    )
}

/** The same after a listening lesson: tell what the recording said, then compare with its words. */
@Composable
fun RetellHeardCard(recording: String) {
    TellItCard(
        task = RETELLING_HEARD,
        fileName = "retelling.m4a",
        invitation = "Tell what you heard in your own words. Then listen to yourself and compare. It isn't scored.",
        cue = "Chi parla, di che cosa, e che cosa succede.",
        compareLabel = "Compare with the recording",
        original = {
            SpeakerButton(recording)
            LookupText(recording, style = MaterialTheme.typography.bodyLarge)
        },
    )
}

private val TELLING_NEWS = RETELLING.copy(title = "Hai sentito?", minSeconds = 15, maxSeconds = 90)

/** After the news: pass one piece of it on, as one does at dinner. */
@Composable
fun TellNewsCard(news: String) {
    TellItCard(
        task = TELLING_NEWS,
        fileName = "retelling.m4a",
        invitation = "Choose one piece of news and tell it to a friend, starting with Hai sentito? Say what you think of it too. It isn't scored.",
        cue = "Hai sentito? Pare che… Secondo me…",
        compareLabel = "Compare with the news",
        original = { LookupText(news, style = MaterialTheme.typography.bodyLarge) },
    )
}

/** Two words a second: an easy speaking pace, so a text of [words] words takes about this long to say. */
private fun secondsToSay(words: Int): Int = (words / 2).coerceIn(15, 90)

/** "Adesso dillo a voce": after a writing task, say the same thing aloud without reading it out. */
@Composable
fun SayWhatYouWroteCard(written: String, words: Int) {
    val task = remember(words) {
        ExamTask(kind = "text", title = "Adesso dillo a voce", examiner = emptyList(), minSeconds = secondsToSay(words), maxSeconds = 150)
    }
    TellItCard(
        task = task,
        fileName = "say-it.m4a",
        invitation = "Say the same thing aloud, without reading it out. Your own words will come faster the second time. It isn't scored.",
        cue = "Di' le stesse cose con parole tue.",
        compareLabel = "Compare with my text",
        original = { Text(written, style = MaterialTheme.typography.bodyLarge) },
    )
}

/** "Le tue storie": tell a story of one's own; [onTold] when a take is finished. A new [key] starts afresh. */
@Composable
fun TellStoryCard(text: String, words: Int, key: String, onTold: () -> Unit) {
    val task = remember(words) {
        ExamTask(kind = "text", title = "Raccontala", examiner = emptyList(), minSeconds = secondsToSay(words), maxSeconds = 240)
    }
    androidx.compose.runtime.key(key) {
        TellItCard(
            task = task,
            fileName = "story.m4a",
            invitation = "Tell it aloud and listen back. The recording stays on the phone and goes when you leave.",
            cue = "Come se parlassi con una persona.",
            compareLabel = "Compare with my text",
            original = { Text(text, style = MaterialTheme.typography.bodyLarge) },
            onTold = onTold,
        )
    }
}

/**
 * Tell something aloud, listen to yourself and compare with the [original]. The recording stays on
 * the phone and is deleted on leaving. Never scored.
 */
@Composable
private fun TellItCard(
    task: ExamTask,
    fileName: String,
    invitation: String,
    cue: String,
    compareLabel: String,
    original: @Composable () -> Unit,
    onTold: () -> Unit = {},
) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val recorder = remember { AnswerRecorder(context, fileName) }
    DisposableEffect(Unit) { onDispose { recorder.release() } }
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var meter by remember { mutableStateOf(FluencyMeter()) }
    var result by remember { mutableStateOf<Fluency?>(null) }
    var playing by remember { mutableStateOf(false) }
    var showText by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(recording) {
        var frames = 0
        while (recording) {
            delay(FluencyMeter.FRAME_MILLIS.toLong())
            meter.add(recorder.level())
            frames++
            seconds = frames * FluencyMeter.FRAME_MILLIS / 1000
        }
    }

    fun begin() {
        container.tts.stop()
        recorder.stopPlayback()
        playing = false
        showText = false
        result = null
        seconds = 0
        meter = FluencyMeter()
        if (recorder.start()) {
            problem = null
            recording = true
        } else {
            problem = "The microphone could not be opened. Another app may be using it."
        }
    }

    fun finish() {
        recording = false
        if (recorder.stop()) {
            result = meter.result()
            onTold()
            container.appScope.launch { container.learning.recordExtraPractice(1) }
        } else {
            problem = "Nothing was recorded. Try once more."
        }
    }

    KeepScreenOn(recording)
    // Leaving the app ends the take: the phone would record silence from there on.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (recording) finish() }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else problem = "The microphone is not allowed. You can allow it in the phone's app settings."
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            val done = result
            when {
                recording -> {
                    Text(ExamClock.format(seconds), style = MaterialTheme.typography.headlineSmall)
                    Text(cue, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Ho finito") }
                }
                done != null -> {
                    OralFeedback.comments(done, task).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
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
                    ) { Text(if (playing) "Stop" else "Riascolta") }
                    WrittenDown(recorder, take = done, seconds = done.seconds)
                    TextButton(onClick = { showText = !showText }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (showText) "Hide the text" else compareLabel)
                    }
                    if (showText) original()
                    TextButton(onClick = { begin() }, modifier = Modifier.fillMaxWidth()) { Text("Ancora una volta") }
                }
                else -> {
                    Text(
                        invitation,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                begin()
                            } else {
                                permission.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Comincia a parlare") }
                }
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}
