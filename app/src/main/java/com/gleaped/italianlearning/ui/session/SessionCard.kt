package com.gleaped.italianlearning.ui.session

import com.gleaped.italianlearning.ui.components.ChoiceChip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.ActiveSession
import com.gleaped.italianlearning.domain.practice.GuidedSession
import com.gleaped.italianlearning.domain.practice.SessionLength
import com.gleaped.italianlearning.domain.practice.SessionStep

/**
 * The one thing to do on Today: choose how long, then start with one tap. Afterwards it picks the
 * session up again, or says that today is done. Shows nothing when there is nothing to plan.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionCard(
    active: ActiveSession?,
    planned: List<SessionStep>,
    length: SessionLength,
    onLength: (SessionLength) -> Unit,
    doneToday: Boolean,
    /** What to look forward to in the next session, for "Domani". */
    tomorrow: String?,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    /** Starts a session for busy hands instead of the plan; null when there is nothing to hear yet. */
    onOutside: (() -> Unit)? = null,
) {
    if (active == null && planned.isEmpty() && !doneToday) return
    var more by rememberSaveable { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                active != null -> {
                    Title(if (active.outAndAbout) "In giro" else if (active.daily) "La sessione di oggi" else "Ripassa tutto")
                    StepList(active.steps, doneCount = active.index)
                    BigButton("Continua", onResume)
                    TextButton(onClick = onEnd, modifier = Modifier.fillMaxWidth()) { Text("Stop for today") }
                }
                doneToday && !more -> {
                    Title("Per oggi è fatta")
                    Text("You're done for today.", style = MaterialTheme.typography.bodyMedium)
                    if (tomorrow != null) Text("Domani: $tomorrow", style = MaterialTheme.typography.bodyLarge)
                    if (planned.isNotEmpty()) TextButton(onClick = { more = true }, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) { Text("Ancora un po'? A little more") }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Title("La sessione di oggi") }
                        Text("circa ${GuidedSession.minutes(planned)} min", style = MaterialTheme.typography.labelLarge)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SessionLength.entries.forEach { l ->
                            ChoiceChip(
                                selected = l == length,
                                onClick = { onLength(l) },
                                label = { Text("${l.label} · ${l.minutes} min") },
                                modifier = Modifier.semantics { contentDescription = "${l.label}, ${l.minutes} minutes" },
                            )
                        }
                    }
                    StepList(planned, doneCount = 0)
                    BigButton("Inizia", onStart)
                    if (onOutside != null) {
                        TextButton(onClick = onOutside, modifier = Modifier.fillMaxWidth()) { Text("In giro? Ascolta e parla") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun BigButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(text) }
}

@Composable
private fun StepList(steps: List<SessionStep>, doneCount: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        steps.forEachIndexed { i, step ->
            val done = i < doneCount
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (done) "✓" else "${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    step.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = if (i == doneCount) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
