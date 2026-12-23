package com.gleaped.italianlearning.ui.progress

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.content.reference.GrammarReference
import com.gleaped.italianlearning.domain.feedback.MistakeNotebook
import com.gleaped.italianlearning.domain.feedback.NotedMistake
import com.gleaped.italianlearning.ui.components.ItalianText
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import java.time.LocalDate

private const val RECENT = 5
private const val PATTERNS = 3

/** "Quaderno degli errori": the rules slipped on more than once, then the latest mistakes, each with its reason. */
@Composable
fun NotebookSection(onOpenRule: (topicId: String) -> Unit) {
    val container = LocalAppContainer.current
    val notebook by produceState<List<NotedMistake>?>(null, container) { value = container.mistakes.all() }
    val reference by produceState<GrammarReference?>(null, container) { value = container.reference.load() }
    val all = notebook ?: return
    Text("Quaderno degli errori", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    if (all.isEmpty()) {
        Text(
            "Nothing here yet. When a typed answer goes wrong, or the check finds a slip in what you wrote or said, it is kept here with the reason.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val patterns = MistakeNotebook.patterns(all, LocalDate.now().toEpochDay())
        .mapNotNull { p -> reference?.topic(p.topicId)?.let { it to p } }
        .take(PATTERNS)
    if (patterns.isNotEmpty()) {
        Text("Rules that catch you out most this month. Tap one to read it again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        patterns.forEach { (topic, pattern) ->
            Card(onClick = { onOpenRule(topic.id) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(topic.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${pattern.count} times", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val newestFirst = MistakeNotebook.answers(all)
    val shown = if (showAll) newestFirst else newestFirst.take(RECENT)
    Text("Latest", style = MaterialTheme.typography.titleSmall)
    OutlinedCard(Modifier.fillMaxWidth()) {
        shown.forEachIndexed { i, slips ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val first = slips.first()
                if (first.sentence.isNotEmpty()) ItalianText(first.sentence, style = MaterialTheme.typography.bodyLarge)
                else Text("Your words: “${first.given}”", style = MaterialTheme.typography.bodyLarge)
                slips.forEach { Text(it.why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (slips.all { it.fixed }) {
                    Text("You put it right yourself on the second try.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    if (newestFirst.size > RECENT) {
        TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show fewer" else "Show all ${newestFirst.size}") }
    }
}
