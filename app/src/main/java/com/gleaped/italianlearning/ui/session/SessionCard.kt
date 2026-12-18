package com.gleaped.italianlearning.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.ActiveSession
import com.gleaped.italianlearning.domain.practice.GuidedSession
import com.gleaped.italianlearning.domain.practice.SessionStep

/**
 * The top of Today: start the day's session with one tap, pick it up again, or see that it is done.
 * Shows nothing when there is nothing to plan.
 */
@Composable
fun SessionCard(
    active: ActiveSession?,
    planned: List<SessionStep>,
    doneToday: Boolean,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
) {
    if (active == null && planned.isEmpty() && !doneToday) return
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                active != null -> {
                    Text(if (active.daily) "La sessione di oggi" else "Ripassa tutto", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    StepList(active.steps, doneCount = active.index)
                    Button(onClick = onResume, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text("Carry on: ${active.current?.label.orEmpty()}")
                    }
                    TextButton(onClick = onEnd, modifier = Modifier.fillMaxWidth()) { Text("End the session here") }
                }
                doneToday && planned.isEmpty() -> {
                    Text("Sessione completata ✓", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("That's today's work done. Anything more is a bonus.", style = MaterialTheme.typography.bodyMedium)
                }
                else -> {
                    Text(
                        if (doneToday) "Un'altra sessione?" else "La sessione di oggi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "About ${GuidedSession.minutes(planned)} min. One tap and the app takes you through it, step by step.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    StepList(planned, doneCount = 0)
                    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(if (doneToday) "Start another" else "Inizia")
                    }
                }
            }
        }
    }
}

@Composable
private fun StepList(steps: List<SessionStep>, doneCount: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        steps.forEachIndexed { i, step ->
            val done = i < doneCount
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (done) "✓" else "${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    "${step.label} · ${step.minutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = if (i == doneCount) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
