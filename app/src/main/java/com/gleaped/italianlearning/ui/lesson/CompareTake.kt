package com.gleaped.italianlearning.ui.lesson

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gleaped.italianlearning.domain.speech.ListenFor
import com.gleaped.italianlearning.domain.speech.LongRecording
import com.gleaped.italianlearning.domain.speech.TakeLook
import com.gleaped.italianlearning.speech.AnswerRecorder
import com.gleaped.italianlearning.speech.AudioSamples
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * "Registra e confronta": after a repeat or shadowing item, record yourself and play the model and
 * your take one after the other. Hearing the gap between them is what the recogniser cannot tell
 * you: vowel length, double consonants, the melody of the sentence.
 */
@Composable
fun CompareTake(text: String, second: Boolean? = null) {
    val context = LocalContext.current
    val tts = LocalAppContainer.current.tts
    val recorder = remember(text) { AnswerRecorder(context, "compare-take.m4a") }
    var recording by remember(text) { mutableStateOf(false) }
    var hasTake by remember(text) { mutableStateOf(false) }
    var takes by remember(text) { mutableIntStateOf(0) }
    var look by remember(text) { mutableStateOf<TakeLook?>(null) }
    var problem by remember(text) { mutableStateOf<String?>(null) }
    val here = remember(text) { AtomicBoolean(true) }
    DisposableEffect(text) {
        onDispose {
            here.set(false)
            recorder.stop()
            recorder.stopPlayback()
        }
    }
    // Leaving the app closes the microphone; what was said so far can still be heard.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (recording) {
            hasTake = recorder.stop()
            recording = false
        }
    }
    LaunchedEffect(takes) {
        val mine = recorder.recording?.takeIf { takes > 0 } ?: return@LaunchedEffect
        // A picture of the two is a bonus: whatever goes wrong here, the recordings still play.
        look = withContext(Dispatchers.Default) {
            runCatching {
                val model = tts.recordingFor(text, second)?.let(AudioSamples::decode) ?: return@runCatching null
                AudioSamples.decode(mine)?.let { TakeLook.of(text, model, it, LongRecording.RATE) }
            }.getOrNull()
        }
    }
    // The model first, then the learner: heard back to back, the difference is plain.
    fun playBoth() {
        recorder.stopPlayback()
        tts.speakSequence(listOf(text), second = second) { if (here.get()) recorder.play {} }
    }
    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    if (!allowed) return

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Registra e confronta", style = MaterialTheme.typography.titleSmall)
            Text(
                if (hasTake && !recording) ListenFor.of(text) else "Record yourself, then hear the model and your own voice one after the other.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recording) {
                    Button(onClick = {
                        hasTake = recorder.stop()
                        recording = false
                        if (hasTake) {
                            takes++
                            playBoth()
                        }
                    }, modifier = Modifier.weight(1f)) { Text("■ Stop") }
                } else {
                    OutlinedButton(onClick = {
                        tts.stop()
                        recorder.stopPlayback()
                        look = null
                        recording = recorder.start()
                        problem = if (recording) null else "The microphone could not be opened."
                    }, modifier = Modifier.weight(1f)) { Text(if (hasTake) "● Again" else "● Record") }
                }
            }
            look?.takeIf { hasTake && !recording }?.let { TakeStrips(it) }
            if (hasTake && !recording) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { playBoth() }, modifier = Modifier.weight(1f)) { Text("Both") }
                    OutlinedButton(onClick = {
                        recorder.stopPlayback()
                        tts.speak(text, second = second)
                    }, modifier = Modifier.weight(1f)) { Text("▶ Model") }
                    OutlinedButton(onClick = {
                        tts.stop()
                        recorder.play {}
                    }, modifier = Modifier.weight(1f)) { Text("▶ You") }
                }
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** The model and the learner's take, each as a row of bars as tall as the voice is loud, on one scale of time. */
@Composable
fun TakeStrips(look: TakeLook) {
    val longest = maxOf(look.model.size, look.mine.size)
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "The loudness of the model and of your recording, one above the other." },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Strip("Model", look.model, longest, MaterialTheme.colorScheme.primary)
        Strip("You", look.mine, longest, MaterialTheme.colorScheme.tertiary)
        Text(
            look.melody ?: look.caption,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Strip(label: String, bars: List<Float>, longest: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.widthIn(min = 48.dp))
        Canvas(Modifier.weight(1f).height(32.dp)) {
            val step = size.width / longest
            val width = step * 0.6f
            bars.forEachIndexed { i, loud ->
                val tall = (size.height * loud).coerceAtLeast(width)
                drawRoundRect(color, Offset(i * step, (size.height - tall) / 2), Size(width, tall), CornerRadius(width / 2))
            }
        }
    }
}
