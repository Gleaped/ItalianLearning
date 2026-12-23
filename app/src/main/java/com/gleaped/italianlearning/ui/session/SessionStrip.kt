package com.gleaped.italianlearning.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.practice.ActiveSession

/**
 * A slim bar above a session step: where you are in the session, with a way to move on or stop.
 * No progress bar of its own: "2 of 4" says it, and the step below usually has its own bar.
 */
@Composable
fun SessionStrip(session: ActiveSession, onSkip: () -> Unit, onEnd: () -> Unit, onPause: () -> Unit) {
    var stopping by remember { mutableStateOf(false) }
    var skipping by remember { mutableStateOf(false) }
    val talking by GuidedSessionHolder.talking.collectAsStateWithLifecycle()
    if (stopping) {
        AlertDialog(
            onDismissRequest = { stopping = false },
            title = { Text("Stop for today?") },
            text = {
                Text(
                    if (talking) "This conversation isn't finished, so it won't be kept. The steps before it count."
                    else "What you did counts. You can also take a break and carry on from here later today.",
                )
            },
            confirmButton = { TextButton(onClick = { stopping = false; onEnd() }) { Text("Stop for today") } },
            dismissButton = { TextButton(onClick = { stopping = false; onPause() }) { Text("Take a break") } },
        )
    }
    if (skipping) {
        AlertDialog(
            onDismissRequest = { skipping = false },
            title = { Text("Leave this conversation?") },
            text = { Text("It isn't finished, so it won't be kept.") },
            confirmButton = { TextButton(onClick = { skipping = false; onSkip() }) { Text("Skip it") } },
            dismissButton = { TextButton(onClick = { skipping = false }) { Text("Keep talking") } },
        )
    }
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${session.index + 1} of ${session.steps.size} · ${session.current?.label.orEmpty()}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { if (talking) skipping = true else onSkip() }) { Text("Skip") }
                TextButton(onClick = { stopping = true }) { Text("Stop") }
            }
        }
    }
}
