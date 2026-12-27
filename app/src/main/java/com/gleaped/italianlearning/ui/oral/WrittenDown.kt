package com.gleaped.italianlearning.ui.oral

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gleaped.italianlearning.domain.oral.SpokenAnswer
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.speech.AnswerRecorder
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * "Leggi quello che hai detto": the recorded answer written down on the phone, with the linking words
 * and structures in it and up to three sure slips. Shown only when a recogniser that can read a
 * recording is installed. [take] tells one recording from the next; [seconds] is its length.
 */
@Composable
fun WrittenDown(recorder: AnswerRecorder, take: Any, seconds: Int?) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val file = recorder.recording ?: return
    if (!remember(take) { container.transcriber.available() }) return
    var working by remember(take) { mutableStateOf(false) }
    var failed by remember(take) { mutableStateOf(false) }
    var answer by remember(take) { mutableStateOf<SpokenAnswer?>(null) }

    // Leaving the app unloads the recogniser; carrying on would load it again in the background.
    var job by remember(take) { mutableStateOf<Job?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        job?.cancel()
        working = false
    }

    // Grammar slips the dictionary can see, on top of the sure ones.
    val grammar by produceState(emptyList<WritingNote>(), answer) {
        value = answer?.let { container.dictionary.checkSpoken(listOf(it.text), it.slips.map { slip -> slip.said }).take(SpokenAnswer.MAX_SLIPS - it.slips.size) }.orEmpty()
        container.mistakes.addOwn(value)
        answer?.let { container.words.record(it.text) }
    }

    val done = answer
    if (done == null) {
        TextButton(
            onClick = {
                working = true
                failed = false
                job = scope.launch {
                    val text = container.transcriber.transcribe(file, container.settings.current())
                    if (text.isNullOrBlank()) failed = true else answer = SpokenAnswer.of(text, seconds)
                    working = false
                }
            },
            enabled = !working,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (working) "Sto scrivendo… (writing it down)" else "Leggi quello che hai detto") }
        if (failed) Text("The words could not be made out this time.", style = MaterialTheme.typography.bodySmall)
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LookupText("«${done.text}»", style = MaterialTheme.typography.bodyMedium)
        Text(
            "As the phone heard it, so a word may be wrong. ${done.words} words" + (done.pace?.let { ", about $it a minute." } ?: "."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (done.connectors.isNotEmpty()) {
            Text("Linking words: ${done.connectors.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
        }
        if (done.structures.isNotEmpty()) {
            Text("You used: ${done.structures.joinToString(", ") { it.label.lowercase() }}", style = MaterialTheme.typography.bodySmall)
        }
        done.slips.forEach { slip ->
            Text("“${slip.said}” → ${slip.better}. ${slip.note}", style = MaterialTheme.typography.bodySmall)
        }
        grammar.forEach { note ->
            Text("“${note.quote}”: ${note.message}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
