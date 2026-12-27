package com.gleaped.italianlearning.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.gleaped.italianlearning.domain.speech.LiveSound
import com.gleaped.italianlearning.domain.speech.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/** A bar going on behind whatever is being played, for as long as it is wanted. Made once on the phone, from its recordings. */
class RoomNoise(context: Context, private val tts: TtsManager) {
    private val file = File(context.applicationContext.cacheDir, "bar.wav")
    private var player: MediaPlayer? = null
    private var released = false

    suspend fun start() {
        if (player != null) return
        val made = withContext(Dispatchers.Default) {
            runCatching {
                if (!file.exists()) {
                    val crowd = tts.someRecordings(CROWD).mapNotNull { runCatching { AudioSamples.decode(it, LiveSound.RATE) }.getOrNull() }
                    // Written beside it first: half a file would be taken for the whole one next time.
                    val part = File(file.path + ".part")
                    part.writeBytes(LiveSound.wav(LiveSound.backdrop(Place.BAR, SECONDS, SNR, crowd, Random.Default)))
                    // Without recordings there are only cups; with the voices downloaded later it is made again.
                    if (crowd.isNotEmpty() && part.renameTo(file)) file else part
                } else {
                    file
                }
            }.onFailure { Log.w("RoomNoise", "No backdrop", it) }.getOrNull()
        } ?: return
        if (released || player != null) return
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            p.setDataSource(made.absolutePath)
            p.isLooping = true
            p.prepare()
            p.start()
            player = p
        } catch (e: Exception) {
            Log.w("RoomNoise", "Backdrop not played", e)
            p.release()
        }
    }

    fun stop() {
        player?.let { p ->
            runCatching { p.stop() }
            p.release()
        }
        player = null
    }

    fun release() {
        released = true
        stop()
    }

    private companion object {
        const val SECONDS = 40
        const val CROWD = 12

        /** Clearly there, and no strain on somebody who listens for ten minutes. */
        const val SNR = 10f
    }
}
