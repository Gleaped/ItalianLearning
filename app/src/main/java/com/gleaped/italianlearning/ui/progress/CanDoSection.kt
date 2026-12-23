package com.gleaped.italianlearning.ui.progress

import com.gleaped.italianlearning.domain.progress.Retention
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.content.CourseContent
import com.gleaped.italianlearning.domain.progress.CanDo
import com.gleaped.italianlearning.domain.progress.HearIt
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import kotlinx.coroutines.flow.map

/** "Cosa so fare": what the learner can now do in Italian, newest first, and what comes next. */
@Composable
fun CanDoSection() {
    val container = LocalAppContainer.current
    val content by produceState<CourseContent?>(null, container) { value = container.content.load() }
    val completed by container.learning.completedLessonIds.collectAsStateWithLifecycle(emptySet())
    val c = content ?: return
    val items = CanDo.items(c.course, c.units, completed)
    val done = items.filter { it.done }.asReversed()
    val attempts by container.learning.attempts.collectAsStateWithLifecycle(emptyList())
    val held by produceState(emptySet<String>(), attempts, c) {
        value = withContext(Dispatchers.Default) {
            val unitOf = c.units.values.flatMap { u -> u.lessons.map { it.id to u.id } }.toMap()
            Retention.heldUnits(attempts, unitOf::get)
        }
    }
    val start by remember { container.settings.settings.map { it.startLevel } }.collectAsStateWithLifecycle(null)
    val next = start?.let { CanDo.next(items, it) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cosa so fare", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                when (done.size) {
                    0 -> "Finish a unit and what it taught you to do shows up here."
                    1 -> "One thing you can now do in Italian:"
                    else -> "${done.size} things you can now do in Italian. The latest, each with an example when you tap it:"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            (if (showAll) done else done.take(4)).forEach { item ->
                val example = remember(item.unitId, c) { c.units[item.unitId]?.let(HearIt::example) }
                val open = opened == item.unitId
                Row(
                    Modifier.fillMaxWidth().then(
                        if (example == null) {
                            Modifier
                        } else {
                            Modifier.clickable(onClickLabel = if (open) "Hide the example" else "Show an example") {
                                opened = if (open) null else item.unitId
                            }
                        },
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(item.text, style = MaterialTheme.typography.bodyLarge)
                        Text(if (item.unitId in held) "${item.level} · still right three weeks later" else item.level, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        if (open && example != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LookupText(example.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                SpeakerButton(example.text, second = example.man)
                            }
                        }
                    }
                }
            }
            if (done.size > 4) {
                TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show fewer" else "Show all ${done.size}") }
            }
            next?.let {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("→", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(16.dp))
                    Text("Next: ${it.text.replaceFirstChar { ch -> ch.lowercase() }}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
