package com.gleaped.italianlearning.speech

import android.util.Log
import com.gleaped.italianlearning.data.dictionary.DictionaryRepository
import com.gleaped.italianlearning.data.settings.Settings
import com.gleaped.italianlearning.domain.speech.LanguageCheck
import com.gleaped.italianlearning.domain.speech.LongRecording
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Writes down a recorded answer with the recogniser that is on the phone (Whisper or Parakeet).
 * Android's own recogniser only listens to the microphone, so without one of these nothing is offered.
 */
class RecordingTranscriber(
    private val whisper: WhisperEngine,
    private val parakeet: ParakeetEngine,
    private val dictionary: DictionaryRepository,
) {
    /** Whether [transcribe] can work now. */
    fun available(): Boolean = parakeet.isReady() || bestWhisper() != null

    private fun bestWhisper(): WhisperModel? = WhisperModel.byAccuracy.firstOrNull { whisper.isReady(it) }

    /** The words in the first [maxSeconds] of [file], or null when it could not be read or no recogniser could start. */
    suspend fun transcribe(file: File, settings: Settings, maxSeconds: Int = Int.MAX_VALUE): String? = withContext(Dispatchers.Default) {
        val samples = try {
            AudioSamples.decode(file, maxSeconds = maxSeconds)
        } catch (e: Exception) {
            Log.w("RecordingTranscriber", "Recording not readable", e)
            null
        } ?: return@withContext null
        transcribe(samples, settings)
    }

    /** The words in [samples] (16 kHz, one channel), or null when no recogniser could start. */
    suspend fun transcribe(samples: FloatArray, settings: Settings): String? = withContext(Dispatchers.Default) {
        val chosen = WhisperModel.of(settings.whisperModel).takeIf { settings.whisperModel != ParakeetEngine.ID && whisper.isReady(it) }
        val out = StringBuilder()
        for (piece in LongRecording.pieces(samples)) {
            ensureActive()
            val text = when {
                chosen != null -> whisper.transcribe(chosen, piece)
                parakeet.isReady() -> parakeet.transcribe(piece)?.let { inItalian(it, piece) }
                else -> bestWhisper()?.let { whisper.transcribe(it, piece) }
            } ?: return@withContext null
            if (text.isNotBlank()) out.append(text.trim()).append(' ')
        }
        out.toString().trim()
    }

    /** Parakeet picks the language itself; a piece that does not look Italian is heard again by Whisper, if there is one. */
    private suspend fun inItalian(text: String, piece: FloatArray): String {
        val model = bestWhisper() ?: return text
        if (text.isBlank()) return text
        val known = dictionary.ranks(LanguageCheck.forms(text)).keys
        if (!LanguageCheck.looksForeign(text, known)) return text
        val again = whisper.transcribe(model, piece)
        if (parakeet.shortOfMemory) whisper.release()
        return again?.takeIf { it.isNotBlank() } ?: text
    }
}
