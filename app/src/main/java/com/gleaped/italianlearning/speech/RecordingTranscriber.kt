package com.gleaped.italianlearning.speech

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import com.gleaped.italianlearning.data.dictionary.DictionaryRepository
import com.gleaped.italianlearning.data.settings.AppSettings
import com.gleaped.italianlearning.domain.speech.LanguageCheck
import com.gleaped.italianlearning.domain.speech.LongRecording
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.Buffer
import java.nio.ByteOrder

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

    /** The words in [file], or null when it could not be read or no recogniser could start. */
    suspend fun transcribe(file: File, settings: AppSettings): String? = withContext(Dispatchers.Default) {
        val samples = try {
            decode(file)
        } catch (e: Exception) {
            Log.w("RecordingTranscriber", "Recording not readable", e)
            null
        } ?: return@withContext null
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
        return whisper.transcribe(model, piece)?.takeIf { it.isNotBlank() } ?: text
    }

    /** The recording's sound as 16 kHz mono, or null when the file holds none. */
    private fun decode(file: File): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val decoder = MediaCodec.createDecoderByType(mime).also { codec = it }
            decoder.configure(format, null, null, 0)
            decoder.start()

            var pcm = ShortArray(rate * channels * 60)
            var count = 0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var idle = 0
            while (idle < MAX_IDLE) {
                if (!inputDone) {
                    val slot = decoder.dequeueInputBuffer(WAIT_US)
                    if (slot >= 0) {
                        val buffer = decoder.getInputBuffer(slot) ?: return null
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(slot, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val ready = decoder.dequeueOutputBuffer(info, WAIT_US)
                if (ready == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    rate = decoder.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = decoder.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (ready >= 0) {
                    idle = 0
                    val buffer = decoder.getOutputBuffer(ready)
                    if (buffer != null && info.size > 0) {
                        // As a plain Buffer: ByteBuffer's own versions of these do not exist on older Android.
                        (buffer as Buffer).position(info.offset)
                        (buffer as Buffer).limit(info.offset + info.size)
                        val shorts = buffer.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val size = shorts.remaining()
                        if (count + size > pcm.size) pcm = pcm.copyOf(maxOf(pcm.size * 2, count + size))
                        shorts.get(pcm, count, size)
                        count += size
                    }
                    decoder.releaseOutputBuffer(ready, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                } else {
                    idle++
                }
            }
            if (count == 0) return null
            return LongRecording.toMono16k(pcm.copyOf(count), rate, channels)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }

    private companion object {
        const val WAIT_US = 10_000L

        /** A decoder that gives nothing for this many turns has failed. */
        const val MAX_IDLE = 300
    }
}
