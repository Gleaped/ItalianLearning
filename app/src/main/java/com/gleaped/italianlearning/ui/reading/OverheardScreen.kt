package com.gleaped.italianlearning.ui.reading

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.reading.OutsideRepository
import com.gleaped.italianlearning.domain.reading.OutsideText
import com.gleaped.italianlearning.domain.reading.OutsideTexts
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.speech.SpeechCapture
import com.gleaped.italianlearning.speech.SpeechUnavailable
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LocalWordLookup
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.components.WordLookupRequest
import com.gleaped.italianlearning.ui.practice.DrillScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * "Che hanno detto?": the recogniser turned round, to what is said nearby. A sentence from the television or the next
 * table that went past too fast is there to be read, looked up, heard slowly and kept.
 */
@Composable
fun OverheardScreen(onBack: () -> Unit, onKept: () -> Unit) {
    val context = LocalContext.current
    val tts = LocalAppContainer.current.tts
    val scope = rememberCoroutineScope()
    val repo = remember { OutsideRepository.get(context) }
    var heard by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }

    val container = LocalAppContainer.current
    val shared by SharedIn.waiting.collectAsStateWithLifecycle()
    // The voice message or recording that was opened: it can be heard beside its words, until the screen is left.
    var recording by remember { mutableStateOf<File?>(null) }
    var writing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            recording?.delete()
        }
    }

    suspend fun writeDown(uri: Uri) {
        if (writing) return
        problem = null
        tts.stop()
        writing = true
        try {
            val file = withContext(Dispatchers.IO) { copyOf(context, uri) }
            if (file == null) {
                problem = "That recording could not be opened."
                return
            }
            recording?.delete()
            recording = file
            heard = ""
            if (!container.transcriber.available()) {
                problem = "To write recordings down, the app needs a recogniser of its own. Download one in Impostazioni, Parlare. Until then you can hear it slowly here."
                return
            }
            val text = container.transcriber.transcribe(file, container.settings.current(), MAX_SECONDS)
            if (text.isNullOrBlank()) problem = "No words were found in that recording." else heard = text
        } finally {
            writing = false
        }
    }

    LaunchedEffect(shared) {
        val item = shared ?: return@LaunchedEffect
        val audio = item.audio ?: return@LaunchedEffect
        SharedIn.done(item)
        // On the screen's own scope: taking the item ends this effect.
        scope.launch { writeDown(audio) }
    }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) scope.launch { writeDown(uri) } }

    DrillScaffold("Che hanno detto?", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (heard.isBlank()) {
                Text("Troppo veloce?", style = MaterialTheme.typography.titleLarge)
                Text(
                    "The television, the radio, an announcement, a joke at the table: hold the phone near it and tap the microphone. " +
                        "What was said appears as text. The sound itself is not kept.\n\n" +
                        "For a voice message, tap Share in the chat and choose this app.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            SpeechCapture(
                enabled = !writing,
                onResult = { found ->
                    found.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { new ->
                        problem = null
                        recording?.delete()
                        recording = null
                        // What was heard last stands first; the earlier stretches stay underneath.
                        heard = if (heard.isBlank()) new else "$new\n\n$heard"
                    }
                },
                onUnavailable = { why ->
                    problem = when (why) {
                        SpeechUnavailable.PERMISSION_DENIED -> "The app may not use the microphone. You can allow it in Android settings."
                        SpeechUnavailable.NO_RECOGNIZER, SpeechUnavailable.LANGUAGE_UNAVAILABLE ->
                            "This phone has no recogniser for Italian. Download one in Impostazioni, Parlare."
                    }
                },
                patience = Patience.THINKING,
                invitation = if (heard.isBlank()) "Tap, and let them talk" else "Tap to hear more",
                calmly = "Ascolto… (up to a minute and a half)",
            )
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            if (writing) {
                Text("Sto scrivendo…", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            recording?.let { file ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { tts.playFiles(listOf(file), 1f) }, modifier = Modifier.weight(1f)) { Text("Ascolta") }
                    OutlinedButton(onClick = { tts.playFiles(listOf(file), SLOW) }, modifier = Modifier.weight(1f)) { Text("Più piano") }
                }
            }
            if (heard.isBlank()) {
                if (!writing) TextButton(onClick = { chooser.launch(arrayOf("audio/*", "application/ogg")) }) { Text("Open a recording") }
                return@Column
            }

            val reckoning = rememberReckoning(heard)
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) { PlainText(heard, reckoning?.known) }
            }
            LookupHint()
            val lookup = LocalWordLookup.current
            val worth = reckoning?.worth.orEmpty()
            if (worth.isNotEmpty() && lookup != null) {
                Text("Words worth knowing", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    worth.forEach { word ->
                        SuggestionChip(onClick = { lookup(WordLookupRequest(word, OutsideTexts.sentenceWith(word, heard))) }, label = { Text(word) })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // A recording has its own voice, above.
                if (recording == null) {
                    OutlinedButton(onClick = { tts.speak(heard.substringBefore("\n\n"), slow = true) }, modifier = Modifier.weight(1f)) { Text("Piano") }
                }
                OutlinedButton(
                    onClick = {
                        tts.stop()
                        recording?.delete()
                        recording = null
                        heard = ""
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Cancella") }
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val item = OutsideText(UUID.randomUUID().toString(), OutsideTexts.titleOf(heard), heard, "", System.currentTimeMillis())
                        if (repo.save(item)) {
                            heard = ""
                            onKept()
                        } else {
                            problem = "This could not be saved. Free some space on the phone and try again."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Keep it in Dal mondo") }
        }
    }
}

/** The recording as a file of the app's own: the permission to read [uri] does not last. Null when it cannot be read or is no short recording. */
private fun copyOf(context: Context, uri: Uri): File? {
    val file = File(context.cacheDir, "overheard-${System.currentTimeMillis()}")
    return runCatching {
        var size = 0L
        context.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    size += n
                    check(size <= MAX_BYTES)
                    out.write(buffer, 0, n)
                }
            }
        }
        file.takeIf { size > 0 }
    }.getOrNull() ?: null.also { file.delete() }
}

private const val MAX_BYTES = 60L * 1024 * 1024

/** What is written down of a long recording: its first minutes, as much as a phone holds in memory without trouble. */
private const val MAX_SECONDS = 300
private const val SLOW = 0.75f
