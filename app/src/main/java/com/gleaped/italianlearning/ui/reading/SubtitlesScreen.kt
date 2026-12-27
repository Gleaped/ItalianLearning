package com.gleaped.italianlearning.ui.reading

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gleaped.italianlearning.domain.speech.LivePieces
import com.gleaped.italianlearning.speech.WhisperRecorder
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.practice.DrillScaffold
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * "Sottotitoli": the phone lies beside the television or on the table and writes down what is said, a few seconds
 * behind. Nothing leaves the phone and the sound is not kept. A tap on a word looks it up.
 */
@Composable
fun SubtitlesScreen(onBack: () -> Unit, onKeep: (String) -> Unit) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val lines = remember { mutableStateListOf<String>() }
    var listening by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    // Pieces heard and not yet read: a slow phone falls behind.
    var waiting by remember { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listening = true else problem = "The app may not use the microphone. You can allow it in Android settings."
    }

    fun begin() {
        problem = null
        container.tts.stop()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            listening = true
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { listening = false }
    KeepScreenOn(listening)

    // Reading goes on after the microphone has closed, until the last words are down.
    val pieces = remember { Channel<FloatArray>(Channel.UNLIMITED) }
    LaunchedEffect(Unit) {
        for (piece in pieces) {
            val text = container.transcriber.transcribe(piece, container.settings.current())
            waiting = (waiting - 1).coerceAtLeast(0)
            if (text == null) {
                problem = "The recogniser on this phone could not start."
                listening = false
            } else if (text.isNotBlank()) {
                lines += text
                while (lines.size > MOST_LINES) lines.removeAt(0)
            }
        }
    }

    fun hand(piece: FloatArray) {
        // Far behind, the newest words matter more than the ones long gone.
        while (waiting >= MOST_WAITING && pieces.tryReceive().isSuccess) waiting--
        waiting++
        pieces.trySend(piece)
    }

    LaunchedEffect(listening) {
        if (!listening) return@LaunchedEffect
        val cutter = LivePieces()
        try {
            val opened = WhisperRecorder.stream { frame -> cutter.add(frame)?.let { piece -> launch { hand(piece) } } }
            if (!opened) {
                problem = "The microphone could not be opened. Another app may be using it."
                listening = false
            }
        } finally {
            cutter.rest()?.let(::hand)
        }
    }

    LaunchedEffect(lines.size, lines.lastOrNull()) {
        // Whoever has scrolled up to read is left there.
        val seen = list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (lines.isNotEmpty() && seen >= lines.lastIndex - 1) list.animateScrollToItem(lines.lastIndex)
    }

    fun leave() {
        listening = false
        onBack()
    }
    BackHandler { leave() }
    DrillScaffold("Sottotitoli", onBack = { leave() }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (lines.isEmpty()) {
                Text(if (listening) "Ascolto…" else "Un film, una partita, una lezione", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Put the phone near the sound. What is said appears here a few seconds later, the words you don't know in colour. " +
                        "Watch first, and look down only when you lose the thread. Music and voices on top of each other make it harder.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            LazyColumn(state = list, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(lines) { _, line -> SubtitleLine(line) }
            }
            if (waiting > 1) {
                Text("A little behind…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            if (lines.isNotEmpty() && !listening) {
                OutlinedButton(onClick = { onKeep(lines.joinToString("\n")) }, modifier = Modifier.fillMaxWidth()) { Text("Go over it: words, voice, keep") }
            }
            CheckButton(
                enabled = true,
                onClick = { if (listening) listening = false else begin() },
                label = if (listening) "Basta" else if (lines.isEmpty()) "Inizia" else "Continua",
            )
        }
    }
}

@Composable
private fun SubtitleLine(text: String) {
    PlainText(text, rememberReckoning(text)?.known)
}

private const val MOST_LINES = 600
private const val MOST_WAITING = 4
