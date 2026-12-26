package com.gleaped.italianlearning.ui.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.launch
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

    DisposableEffect(Unit) { onDispose { tts.stop() } }

    DrillScaffold("Che hanno detto?", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (heard.isBlank()) {
                Text("Troppo veloce?", style = MaterialTheme.typography.titleLarge)
                Text(
                    "The television, the radio, an announcement, a joke at the table: hold the phone near it and tap the microphone. " +
                        "What was said appears as text. The sound itself is not kept.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            SpeechCapture(
                enabled = true,
                onResult = { found ->
                    found.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { new ->
                        problem = null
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
            if (heard.isBlank()) return@Column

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
                OutlinedButton(onClick = { tts.speak(heard.substringBefore("\n\n"), slow = true) }, modifier = Modifier.weight(1f)) { Text("Piano") }
                OutlinedButton(
                    onClick = {
                        tts.stop()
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
