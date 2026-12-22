package com.gleaped.italianlearning.ui.progress

import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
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
            "Nothing yet. After a few slips the pattern shows here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Text(
        "By kind, over the last ${ErrorLog.WINDOW_DAYS} days.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        profile.take(5).forEach { share ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(share.kind.italian, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(140.dp))
                ProgressBar(progress = { share.percent / 100f }, modifier = Modifier.weight(1f))
                Text("${share.percent}%", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    val top = profile.first().kind
    Text(top.tip, style = MaterialTheme.typography.bodyMedium)
    Button(onClick = onDrill, modifier = Modifier.fillMaxWidth()) { Text("Practise: ${top.italian.lowercase()}") }
}
