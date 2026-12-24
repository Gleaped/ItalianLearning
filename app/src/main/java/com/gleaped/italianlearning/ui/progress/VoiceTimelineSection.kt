package com.gleaped.italianlearning.ui.progress

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gleaped.italianlearning.domain.progress.VoiceTake
import com.gleaped.italianlearning.domain.progress.VoiceTimeline
import com.gleaped.italianlearning.speech.AnswerRecorder
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "La tua voce nel tempo": one question, answered again every few weeks, with the first take and the
 * latest side by side. Nothing is recorded until the learner taps, and each take can be deleted.
 */
@Composable
fun VoiceTimelineSection(
    /** On a screen of its own, which has the title already and nothing else to do. */
    asStep: Boolean = false,
    onRecorded: () -> Unit = {},
) {
    val context = LocalContext.current
    val tts = LocalAppContainer.current.tts
    val scope = rememberCoroutineScope()
    val folder = remember { File(context.filesDir, VoiceTimeline.FOLDER) }
    val recorder = remember { AnswerRecorder(context, "voice-take.m4a") }
    val today = LocalDate.now().toEpochDay()
    var takes by remember { mutableStateOf<List<VoiceTake>?>(null) }
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<VoiceTake?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        takes = withContext(Dispatchers.IO) { VoiceTimeline.takes(folder.list()?.toList().orEmpty()) }
    }
    LaunchedEffect(Unit) { reload() }
    DisposableEffect(Unit) { onDispose { recorder.release() } }

    fun start() {
        tts.stop()
        playing = null
        seconds = 0
        recording = recorder.start()
        problem = if (recording) null else "The microphone could not be opened."
    }

    fun finish() {
        if (!recording) return
        recording = false
        if (!recorder.stop()) return
        scope.launch {
            val kept = withContext(Dispatchers.IO) { recorder.keepAs(File(folder, VoiceTimeline.fileName(today))) }
            if (!kept) problem = "The recording could not be saved."
            reload()
            if (kept) onRecorded()
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else problem = "Recording needs the microphone."
    }
    LaunchedEffect(recording) {
        while (recording && seconds < VoiceTimeline.MAX_SECONDS) {
            delay(1_000)
            seconds++
        }
        finish()
    }
    // A call or a switch to another app ends the take instead of recording on unseen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        finish()
        recorder.stopPlayback()
        playing = null
    }

    val all = takes ?: return
    if (!asStep) Text("La tua voce nel tempo", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    Text(
        if (all.isEmpty()) {
            "Answer one question now and again in a few weeks, and hear how far you have come. The recordings stay on this phone."
        } else {
            "The same question every few weeks. Only on this phone."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        LookupText(VoiceTimeline.QUESTION, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        SpeakerButton(VoiceTimeline.QUESTION)
    }
    // The first and the latest are what one compares; those between them would only be a list.
    listOfNotNull(all.firstOrNull(), all.lastOrNull().takeIf { all.size > 1 }).forEachIndexed { i, take ->
        val label = if (i == 0) "Allora" else "Adesso"
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(if (all.size > 1) label else "La prima volta", style = MaterialTheme.typography.titleMedium)
                Text(
                    LocalDate.ofEpochDay(take.epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                enabled = !recording,
                onClick = {
                    if (playing == take.fileName) {
                        recorder.stopPlayback()
                        playing = null
                    } else {
                        tts.stop()
                        playing = take.fileName.takeIf { recorder.playKept(File(folder, it)) { playing = null } }
                    }
                },
            ) { Text(if (playing == take.fileName) "Stop" else "Listen") }
            TextButton(enabled = !recording, onClick = { deleting = take }) { Text("Delete") }
        }
    }
    val next = VoiceTimeline.nextDay(all, today)
    when {
        recording -> Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) {
            Text("Stop  ·  $seconds of ${VoiceTimeline.MAX_SECONDS} seconds")
        }
        next == null -> {
            val record = {
                val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (allowed) start() else permission.launch(Manifest.permission.RECORD_AUDIO)
            }
            if (asStep) {
                Button(onClick = record, modifier = Modifier.fillMaxWidth()) { Text("Record your answer, up to a minute") }
            } else {
                OutlinedButton(onClick = record, modifier = Modifier.fillMaxWidth()) { Text("Record your answer, up to a minute") }
            }
        }
        else -> Text(
            "The next one is worth making from ${LocalDate.ofEpochDay(next).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }

    deleting?.let { take ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this recording?") },
            text = { Text("It is the only copy, so it cannot be brought back.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    recorder.stopPlayback()
                    playing = null
                    scope.launch {
                        withContext(Dispatchers.IO) { File(folder, take.fileName).delete() }
                        reload()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep it") } },
        )
    }
}
