package com.gleaped.italianlearning.speech

import android.content.Context
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.LivePiece
import com.gleaped.italianlearning.domain.practice.LiveStage
import com.gleaped.italianlearning.domain.speech.LiveSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/** A piece ready to be heard: [scene] with everything around it, and [clean], its lines alone. */
data class LiveTake(val scene: File, val clean: List<File>)

/** Records the pieces of "Dal vivo" on the phone itself: the voices from the pack, put into their place. */
class LiveStudio(context: Context, private val tts: TtsManager) {
    private val dir = File(context.applicationContext.cacheDir, "live")
    private val oneAtATime = Mutex()
    private var crowd: List<FloatArray>? = null

    /** Null when the phone has neither the recordings nor an Italian voice of its own. */
    suspend fun take(piece: LivePiece, stage: LiveStage): LiveTake? = oneAtATime.withLock {
        withContext(Dispatchers.Default) {
            dir.mkdirs()
            val lines = recorded(piece) ?: spoken(piece) ?: return@withContext null
            val turns = lines.map { AudioSamples.decode(it, LiveSound.RATE) ?: return@withContext null }
            val around = crowd ?: tts.someRecordings(CROWD).mapNotNull { runCatching { AudioSamples.decode(it, LiveSound.RATE) }.getOrNull() }.also { crowd = it }
            val sound = LiveSound.mix(turns, piece.place, stage.snr, stage.gapMs, around, Random(piece.id.hashCode()))
            val scene = File(dir, "${piece.id}-${stage.number}.wav")
            scene.writeBytes(LiveSound.wav(sound))
            LiveTake(scene, lines)
        }
    }

    /** The recordings of every line; one missing and the phone's voice says them all, so that nobody changes voice halfway. */
    private fun recorded(piece: LivePiece): List<File>? =
        piece.turns.map { tts.talkerFile(it.text, it.voice) ?: return null }

    private suspend fun spoken(piece: LivePiece): List<File>? = piece.turns.mapIndexed { i, turn ->
        val file = File(dir, "${piece.id}-line$i.wav")
        if (!tts.write(turn.text, second = turn.voice in LiveListening.MEN, file)) return null
        file
    }

    /** Takes can be made again at any time. */
    fun clear() {
        dir.deleteRecursively()
    }

    private companion object {
        /** Different recordings the crowd is made of. */
        const val CROWD = 10
    }
}
