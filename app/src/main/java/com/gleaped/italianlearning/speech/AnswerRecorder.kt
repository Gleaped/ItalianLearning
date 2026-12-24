package com.gleaped.italianlearning.speech

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Records one spoken answer to a temporary file and plays it back. The recording is overwritten
 * by the next one and removed with [release]; nothing is sent anywhere, and nothing is kept unless
 * the learner asks for it ([keepAs]).
 */
class AnswerRecorder(private val context: Context, name: String = "oral-answer.m4a") {
    private val file = File(context.cacheDir, name)
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var onEnd: (() -> Unit)? = null
    private val focus = SpeechFocus(context) { interrupt() }

    /** True once a recording has been made and can be played. */
    var hasRecording: Boolean = false
        private set

    /** The recording itself, while there is one. */
    val recording: File? get() = file.takeIf { hasRecording }

    /** Starts recording; false when the microphone could not be opened. */
    fun start(): Boolean {
        stopPlayback()
        hasRecording = false
        return try {
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(96_000)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            true
        } catch (e: Exception) {
            releaseRecorder()
            false
        }
    }

    /** The loudest level since the last call, 0 to 32767; 0 when not recording. Used to see pauses. */
    fun level(): Int = try {
        recorder?.maxAmplitude ?: 0
    } catch (e: Exception) {
        0
    }

    /** Stops recording; true when there is something to play. */
    fun stop(): Boolean {
        val r = recorder ?: return hasRecording
        hasRecording = try {
            r.stop()
            file.exists() && file.length() > 0
        } catch (e: RuntimeException) {
            // Stopped straight after starting: no audio was captured.
            false
        }
        releaseRecorder()
        return hasRecording
    }

    /** Plays the recording; [onDone] runs when it ends. False when there is nothing to play. */
    fun play(onDone: () -> Unit): Boolean {
        if (!hasRecording) return false
        return playKept(file, onDone)
    }

    /** Copies the recording to [target], for the few places that keep one because the learner asked; false on a full disk. */
    fun keepAs(target: File): Boolean = hasRecording && runCatching {
        target.parentFile?.mkdirs()
        file.copyTo(target, overwrite = true)
    }.onFailure { target.delete() }.isSuccess

    /** Plays a kept recording; [onDone] runs when it ends. */
    fun playKept(source: File, onDone: () -> Unit): Boolean {
        stopPlayback()
        return try {
            val p = MediaPlayer()
            p.setDataSource(source.absolutePath)
            p.setOnCompletionListener {
                stopPlayback()
                onDone()
            }
            p.prepare()
            p.start()
            player = p
            onEnd = onDone
            focus.take()
            playing = this
            true
        } catch (e: Exception) {
            stopPlayback()
            false
        }
    }

    fun stopPlayback() {
        val p = player ?: return
        player = null
        onEnd = null
        focus.release()
        if (playing === this) playing = null
        runCatching { p.stop() }
        runCatching { p.release() }
    }

    /** A call, pulled-out earbuds or leaving the app: the recording stops and its button goes back to "play". */
    private fun interrupt() {
        val done = onEnd
        stopPlayback()
        done?.invoke()
    }

    private fun releaseRecorder() {
        val r = recorder ?: return
        recorder = null
        runCatching { r.release() }
    }

    /** Stops everything and deletes the recording. */
    fun release() {
        stopPlayback()
        releaseRecorder()
        hasRecording = false
        runCatching { file.delete() }
    }

    companion object {
        /** The one recording being played; used on the main thread only. */
        private var playing: AnswerRecorder? = null

        /** Stops whatever recording is playing, whichever screen it belongs to. */
        fun interruptPlayback() {
            playing?.interrupt()
        }
    }
}
