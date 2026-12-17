package com.gleaped.italianlearning.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.ActiveSession

/** A slim bar above a session step: where you are in the session, with a way to move on or stop. */
@Composable
fun SessionStrip(session: ActiveSession, onSkip: () -> Unit, onEnd: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Sessione · ${session.index + 1} of ${session.steps.size} · ${session.current?.label.orEmpty()}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onSkip) { Text("Skip") }
                TextButton(onClick = onEnd) { Text("End") }
            }
            LinearProgressIndicator(
                progress = { session.index.toFloat() / session.steps.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
            )
        }
    }
}
