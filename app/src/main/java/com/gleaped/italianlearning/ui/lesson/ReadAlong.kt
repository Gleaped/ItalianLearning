package com.gleaped.italianlearning.ui.lesson

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.gleaped.italianlearning.ui.components.ChoiceChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.reading.ReadAlong
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText

/**
 * "Leggi e ascolta": the passage is heard one sentence at a time while the sentence being heard
 * is highlighted. The learner sets the pace: each tap on Avanti plays the next sentence, and
 * any sentence can be heard again (or slowly) before moving on. The rest of the passage stays
 * visible and dimmed, and words can still be long-pressed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadAlongPassage(passage: String) {
    val tts = LocalAppContainer.current.tts
    val sentences = remember(passage) { ReadAlong.sentences(passage) }
    val ranges = remember(passage) { ReadAlong.ranges(passage) }
    var index by remember(passage) { mutableIntStateOf(-1) }
    var slow by remember { mutableStateOf(false) }
    DisposableEffect(passage) { onDispose { tts.stop() } }

    fun play(i: Int) {
        index = i
        // One voice reads the whole text: a new one at every sentence would sound like a crowd.
        sentences.getOrNull(i)?.let { tts.speakSequence(listOf(it), slow = slow, second = null, partOf = passage) }
    }

    val current = MaterialTheme.colorScheme.primaryContainer
    val onCurrent = MaterialTheme.colorScheme.onPrimaryContainer
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val text = remember(passage, index, current, dim) {
        buildAnnotatedString {
            append(passage)
            if (index >= 0) {
                ranges.forEachIndexed { i, r ->
                    when {
                        i == index -> addStyle(SpanStyle(background = current, color = onCurrent, fontWeight = FontWeight.Medium), r.first, r.last + 1)
                        i > index -> addStyle(SpanStyle(color = dim), r.first, r.last + 1)
                    }
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LookupText(text, style = MaterialTheme.typography.bodyLarge)
        val done = index >= sentences.lastIndex && index >= 0
        Text(
            when {
                index < 0 -> "Tap Inizia: each sentence is read aloud while you follow it."
                done -> "Last sentence. Hear it again, or read the questions."
                else -> "Sentence ${index + 1} of ${sentences.size}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (index > 0) TextButton(onClick = { play(index - 1) }) { Text("Indietro") }
            if (index >= 0) TextButton(onClick = { play(index) }) { Text("Ancora") }
            ChoiceChip(selected = slow, onClick = { slow = !slow }, label = { Text("Lento") })
            if (!done) {
                FilledTonalButton(onClick = { play(index + 1) }) { Text(if (index < 0) "Inizia" else "Avanti") }
            } else {
                FilledTonalButton(onClick = { play(0) }) { Text("Da capo") }
            }
        }
    }
}
