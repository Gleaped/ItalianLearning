package com.gleaped.italianlearning.ui.practice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.gleaped.italianlearning.speech.ListeningControls
import com.gleaped.italianlearning.speech.ListeningService
import kotlinx.coroutines.flow.StateFlow

/**
 * Lets the round on this screen go on with the phone locked, and be paused and resumed from the
 * lock screen or the earbuds. [playing] is collected here rather than read as Compose state,
 * because nothing recomposes while the screen is off.
 */
@Composable
fun ScreenOffListening(
    title: String,
    playing: StateFlow<Boolean>,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onNext: () -> Unit,
    onAgain: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val play by rememberUpdatedState(onPlay)
    val pause by rememberUpdatedState(onPause)
    val next by rememberUpdatedState(onNext)
    val again by rememberUpdatedState(onAgain)
    DisposableEffect(title) {
        val controls = ListeningControls(title, play = { play() }, pause = { pause() }, next = { next() }, again = { again() })
        ListeningService.attach(controls)
        onDispose { ListeningService.detach(context, controls) }
    }
    LaunchedEffect(title, playing) {
        playing.collect { ListeningService.setPlaying(context, it) }
    }
}
