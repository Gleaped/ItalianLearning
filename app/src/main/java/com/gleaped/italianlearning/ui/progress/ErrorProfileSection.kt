package com.gleaped.italianlearning.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import java.time.LocalDate

/** "I tuoi errori": what kind of mistakes the learner makes in typed answers, and a round on the commonest. */
@Composable
fun ErrorProfileSection(onDrill: () -> Unit) {
    val container = LocalAppContainer.current
    val log by container.settings.errorLog.collectAsStateWithLifecycle(emptyList())
    val profile = ErrorLog.profile(log, LocalDate.now().toEpochDay())
    Text("I tuoi errori", style = MaterialTheme.typography.titleLarge)
    if (profile.isEmpty()) {
        Text(
            "Not enough yet. Each wrong typed answer is sorted by kind (article, preposition, ending and so on) " +
                "and after a few the pattern shows here, with a round to work on it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Text(
        "Your typed mistakes of the last ${ErrorLog.WINDOW_DAYS} days, by kind. Most learners slip in a few places again and again, " +
            "so working on the top one pays off most.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        profile.take(5).forEach { share ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(share.kind.italian, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(140.dp))
                LinearProgressIndicator(progress = { share.percent / 100f }, modifier = Modifier.weight(1f))
                Text("${share.percent}%", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    val top = profile.first().kind
    Text(top.tip, style = MaterialTheme.typography.bodyMedium)
    Button(onClick = onDrill, modifier = Modifier.fillMaxWidth()) { Text("Practise: ${top.italian.lowercase()}") }
}
