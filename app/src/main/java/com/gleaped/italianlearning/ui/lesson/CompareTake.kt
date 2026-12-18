package com.gleaped.italianlearning.ui.lesson

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gleaped.italianlearning.speech.AnswerRecorder
import com.gleaped.italianlearning.ui.components.LocalAppContainer

/**
 * "Registra e confronta": after a repeat or shadowing item, record yourself and play the model and
 * your take one after the other. Hearing the gap between them is what the recogniser cannot tell
 * you: vowel length, double consonants, the melody of the sentence.
 */
@Composable
fun CompareTake(text: String, second: Boolean = false) {
    val context = LocalContext.current
    val tts = LocalAppContainer.current.tts
    val recorder = remember(text) { AnswerRecorder(context, "compare-take.m4a") }
    var recording by remember(text) { mutableStateOf(false) }
    var hasTake by remember(text) { mutableStateOf(false) }
    var problem by remember(text) { mutableStateOf<String?>(null) }
    DisposableEffect(text) {
        onDispose {
            recorder.stop()
            recorder.stopPlayback()
        }
    }
    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    if (!allowed) return

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Registra e confronta", style = MaterialTheme.typography.titleSmall)
            Text(
                "Record yourself, then play the model and your take. Listen for long and short consonants and the melody.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recording) {
                    Button(onClick = {
                        hasTake = recorder.stop()
                        recording = false
                    }, modifier = Modifier.weight(1f)) { Text("■ Stop") }
                } else {
                    OutlinedButton(onClick = {
                        tts.stop()
                        recorder.stopPlayback()
                        recording = recorder.start()
                        problem = if (recording) null else "The microphone could not be opened."
                    }, modifier = Modifier.weight(1f)) { Text(if (hasTake) "● Again" else "● Record") }
                }
            }
            if (hasTake && !recording) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
