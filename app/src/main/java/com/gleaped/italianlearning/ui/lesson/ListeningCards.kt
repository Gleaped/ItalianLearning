package com.gleaped.italianlearning.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.domain.practice.ListeningStrategy
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText

/** Before a recording with several questions: read them all and guess what you will hear. */
@Composable
fun PreListenCard(questions: List<String>, onReady: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Prima di ascoltare", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Read the ${questions.size} questions first. What will you listen for: a time, a price, a place, a reason? " +
                "Good listeners predict, then listen for those words.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                questions.forEachIndexed { i, q ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1}.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        LookupText(q, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Button(onClick = onReady, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("Pronto, ascolto", style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** After the last question: the transcript, with the sentence that held each answer marked. */
@Composable
fun TranscriptCard(questions: List<ListenChoose>) {
    val text = questions.firstOrNull()?.audioText ?: return
    val tts = LocalAppContainer.current.tts
    val sentences = remember(text) { ListeningStrategy.sentences(text) }
    // Sentence index to the question numbers answered there.
    val marks = remember(questions) {
        questions.mapIndexedNotNull { i, q ->
            q.options.getOrNull(q.answer)?.let { ListeningStrategy.answerSentence(text, it) }?.let { it to i + 1 }
        }.groupBy({ it.first }, { it.second })
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Trascrizione", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                "Listen once more and read along. The numbers show where each answer was.",
                style = MaterialTheme.typography.bodySmall,
            )
            sentences.forEachIndexed { i, sentence ->
                val nums = marks[i]
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        nums?.joinToString(",").orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(28.dp).padding(top = 2.dp),
                    )
                    LookupText(
                        sentence,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (nums != null) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
            FilledTonalButton(onClick = { tts.speak(text, dialogue = true) }, modifier = Modifier.fillMaxWidth()) {
                Text("Ascolta di nuovo con il testo")
            }
        }
    }
}
