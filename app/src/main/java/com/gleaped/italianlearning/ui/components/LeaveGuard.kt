package com.gleaped.italianlearning.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/**
 * Work on screen that leaving would throw away: a conversation under way, an oral exam. Whatever wants
 * to go elsewhere (a tapped reminder, say) asks here first. At most one screen guards at a time.
 */
object LeaveGuards {
    private var guard: ((() -> Unit) -> Unit)? = null

    fun set(ask: (() -> Unit) -> Unit) {
        guard = ask
    }

    fun clear(ask: (() -> Unit) -> Unit) {
        if (guard === ask) guard = null
    }

    /** Runs [go] at once, or after the learner has agreed to leave what is on screen. */
    fun ask(go: () -> Unit) {
        val asking = guard
        if (asking == null) go() else asking(go)
    }
}

/**
 * While [active], Back asks "[title]" before [onLeave] runs. Returns what the arrow in the top bar
 * should call, so it and the back gesture do the same.
 */
@Composable
fun rememberLeaveGuard(active: Boolean, title: String, text: String, onLeave: () -> Unit): () -> Unit {
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val leave by rememberUpdatedState(onLeave)
    BackHandler(enabled = active) { pending = { leave() } }
    DisposableEffect(active) {
        val ask: (() -> Unit) -> Unit = { go -> pending = go }
        if (active) LeaveGuards.set(ask)
        onDispose { LeaveGuards.clear(ask) }
    }
    pending?.let { go ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    go()
                }) { Text("Leave") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Keep going") } },
        )
    }
    return { if (active) pending = { leave() } else leave() }
}
