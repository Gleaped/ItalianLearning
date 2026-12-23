package com.gleaped.italianlearning.ui.lesson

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
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.RichText
import com.gleaped.italianlearning.ui.oral.WrittenDown
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A good retelling runs one to two minutes, like the summary in the CELI oral. */
private val RETELLING = ExamTask(kind = "text", title = "Racconta il testo", examiner = emptyList(), minSeconds = 45, maxSeconds = 120)

/**
 * "Racconta il testo": after a reading, tell it back in your own words, listen to yourself and
 * compare with the text. The recording stays on the phone and is deleted on leaving. Never scored.
 */
@Composable
fun RetellCard(text: Reading) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val recorder = remember { AnswerRecorder(context, "retelling.m4a") }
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
            container.appScope.launch { container.learning.recordExtraPractice(1) }
        } else {
            problem = "Nothing was recorded. Try once more."
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else problem = "The microphone is not allowed. You can allow it in the phone's app settings."
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Racconta il testo", style = MaterialTheme.typography.titleMedium)
            val done = result
            when {
                recording -> {
                    Text(ExamClock.format(seconds), style = MaterialTheme.typography.headlineSmall)
                    Text("Chi, dove, che cosa è successo, e che cosa ne pensi.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Ho finito") }
                }
                done != null -> {
                    OralFeedback.comments(done, RETELLING).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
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
                        Text(if (showText) "Hide the text" else "Compare with the text")
                    }
                    if (showText) RichText(text.passage)
                    TextButton(onClick = { begin() }, modifier = Modifier.fillMaxWidth()) { Text("Ancora una volta") }
                }
                else -> {
                    Text(
                        "Tell it in your own words for about a minute, without looking. Then listen back and compare. It isn't scored.",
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
