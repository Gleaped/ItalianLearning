package com.gleaped.italianlearning.ui.components

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import java.util.WeakHashMap

/** How many parts of a window want its screen on; one letting go must not switch it off for the others. */
private val holders = WeakHashMap<View, Int>()

private fun hold(view: View, change: Int) {
    val count = ((holders[view] ?: 0) + change).coerceAtLeast(0)
    holders[view] = count
    view.keepScreenOn = count > 0
}

/**
 * Keeps the screen on while [active]: during a recording, a timed preparation, a hands-free talk.
 * A phone that goes to sleep silences the microphone, and the silence would look like the learner's pause.
 */
@Composable
fun KeepScreenOn(active: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, active) {
        if (active) hold(view, 1)
        onDispose { if (active) hold(view, -1) }
    }
}
