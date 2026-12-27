package com.gleaped.italianlearning.ui.components

import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.speech.SpeechFocus
import kotlinx.coroutines.delay
import java.io.File

/** A recording of some minutes that can be paused, wound back and slowed down. For one line there is [com.gleaped.italianlearning.speech.TtsManager.playFiles]. */
class ClipState(context: Context) {
    private var player: MediaPlayer? = null
    private val focus = SpeechFocus(context) { pause() }

    var playing by mutableStateOf(false)
        private set

    /** Milliseconds; 0 before a recording is open. */
    var length by mutableIntStateOf(0)
        private set
    var at by mutableIntStateOf(0)
        private set
    var speed by mutableFloatStateOf(1f)
        private set

    /** False when the phone cannot play [file]. */
    fun open(file: File): Boolean {
        close()
        val p = MediaPlayer()
        return try {
            p.setDataSource(file.absolutePath)
            p.setOnCompletionListener {
                playing = false
                at = 0
                runCatching { it.seekTo(0) }
                focus.release()
            }
            p.prepare()
            player = p
            length = p.duration.coerceAtLeast(0)
            true
        } catch (e: Exception) {
            p.release()
            false
        }
    }

    fun play() {
        val p = player ?: return
        focus.take()
        runCatching {
            // Setting a speed starts the player by itself, so it is only done here.
            p.playbackParams = PlaybackParams().setSpeed(speed)
            p.start()
        }
        playing = true
    }

    fun pause() {
        if (!playing) return
        runCatching { player?.pause() }
        playing = false
        focus.release()
    }

    fun seek(to: Int) {
        val p = player ?: return
        at = to.coerceIn(0, length)
        runCatching { p.seekTo(at.toLong(), MediaPlayer.SEEK_CLOSEST) }
    }

    fun back() = seek(at - BACK_MS)

    fun playAt(newSpeed: Float) {
        speed = newSpeed
        if (playing) runCatching { player?.let { it.playbackParams = PlaybackParams().setSpeed(newSpeed) } }
    }

    internal fun look() {
        if (playing) runCatching { player?.let { at = it.currentPosition } }
    }

    fun close() {
        pause()
        runCatching { player?.release() }
        player = null
        length = 0
        at = 0
    }

    private companion object {
        const val BACK_MS = 8_000
    }
}

@Composable
fun rememberClip(): ClipState {
    val context = LocalContext.current
    val clip = remember { ClipState(context) }
    DisposableEffect(clip) { onDispose { clip.close() } }
    LaunchedEffect(clip.playing) {
        while (clip.playing) {
            clip.look()
            delay(LOOK_MS)
        }
    }
    return clip
}

/** Play and pause, eight seconds back, where it is, and three speeds. */
@Composable
fun ClipControls(clip: ClipState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { if (clip.playing) clip.pause() else clip.play() }, enabled = clip.length > 0, modifier = Modifier.weight(1f)) {
                Text(if (clip.playing) "Pausa" else if (clip.at > 0) "Continua" else "Ascolta")
            }
            OutlinedButton(onClick = { clip.back() }, enabled = clip.length > 0, modifier = Modifier.weight(1f)) { Text("Indietro 8 s") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Slider(
                value = clip.at.toFloat(),
                onValueChange = { clip.seek(it.toInt()) },
                valueRange = 0f..clip.length.coerceAtLeast(1).toFloat(),
                enabled = clip.length > 0,
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = "Place in the recording"
                    stateDescription = clock(clip.at)
                },
            )
            Text("${clock(clip.at)} / ${clock(clip.length)}", style = MaterialTheme.typography.labelMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SPEEDS.forEach { (speed, name) -> ChoiceChip(selected = clip.speed == speed, onClick = { clip.playAt(speed) }, label = { Text(name) }) }
        }
    }
}

private fun clock(ms: Int): String = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

private val SPEEDS = listOf(0.8f to "Piano", 1f to "Normale", 1.25f to "Veloce")
private const val LOOK_MS = 250L
