package com.gleaped.italianlearning.speech

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.gleaped.italianlearning.domain.speech.Endpointer
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.domain.speech.WhisperText
import com.gleaped.italianlearning.domain.speech.WhisperTuning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The Whisper models the learner can choose between; all are 5-bit quantised multilingual models. */
enum class WhisperModel(val id: String, val label: String, val fileName: String, val approxMb: Int) {
    BASE("base", "Base", "ggml-base-q5_1.bin", 60),
    SMALL("small", "Small", "ggml-small-q5_1.bin", 190),

    /** large-v3-turbo: close to Whisper's best accuracy; suits a recent phone. */
    TURBO("turbo", "Turbo", "ggml-large-v3-turbo-q5_0.bin", 574);

    val url: String get() = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/$fileName"

    companion object {
        fun of(id: String): WhisperModel = entries.firstOrNull { it.id == id } ?: BASE

        /** Most accurate first, for re-checking a transcript. */
        val byAccuracy: List<WhisperModel> get() = listOf(TURBO, SMALL, BASE)
    }
}

data class WhisperState(
    /** False when the native library did not load (for example a 32-bit phone). */
    val supported: Boolean = true,
    val installed: Set<WhisperModel> = emptySet(),
    val downloading: WhisperModel? = null,
    val percent: Int = 0,
    val error: String? = null,
)

/** Audio captured for Whisper: 16 kHz mono samples in -1..1. */
class Recording(val samples: FloatArray, val heardSpeech: Boolean)

/**
 * Optional on-device recogniser. Nothing here runs unless the learner switched Whisper on in Settings and
 * downloaded a model; the phone's own recogniser is used otherwise. Audio never leaves the phone.
 */
class WhisperEngine(context: Context) {
    private val dir = File(context.applicationContext.filesDir, "whisper")

    private val _state = MutableStateFlow(WhisperState(supported = WhisperNative.available))
    val state: StateFlow<WhisperState> = _state.asStateFlow()

    private val lock = Mutex()
    private var handle = 0L
    private var loaded: WhisperModel? = null

    init {
        refresh()
    }

    fun file(model: WhisperModel) = File(dir, model.fileName)

    fun isReady(model: WhisperModel): Boolean = WhisperNative.available && model in _state.value.installed

    fun refresh() {
        WhisperModel.entries.forEach { ResumableDownload.forget(File(dir, it.fileName + ".download")) }
        _state.value = _state.value.copy(installed = WhisperModel.entries.filter { validModel(file(it)) }.toSet())
    }

    /** A whole ggml file starts with the magic "lmgg" and is megabytes long; a failed download is neither. */
    private fun validModel(f: File): Boolean {
        if (!f.isFile || f.length() < 10L * 1024 * 1024) return false
        return runCatching {
            f.inputStream().use { input ->
                val head = ByteArray(4)
                input.read(head) == 4 && String(head, Charsets.ISO_8859_1) == "lmgg"
            }
        }.getOrDefault(false)
    }

    suspend fun download(model: WhisperModel): Boolean = withContext(Dispatchers.IO) {
        _state.value = _state.value.copy(downloading = model, percent = 0, error = null)
        dir.mkdirs()
        // Kept when the line drops, so the next attempt carries on from there.
        val partial = File(dir, model.fileName + ".download")
        File(dir, model.fileName + ".part").delete()
        try {
            ResumableDownload(model.url, partial, spare = 0).run(
                onPercent = { p -> if (p != _state.value.percent) _state.value = _state.value.copy(percent = p) },
                cancelled = { false },
            )
            if (!validModel(partial)) error("the file was not a Whisper model")
            lock.withLock { releaseLocked() }
            file(model).delete()
            if (!partial.renameTo(file(model))) error("the model could not be saved")
            refresh()
            _state.value = _state.value.copy(downloading = null, percent = 100)
            true
        } catch (e: Exception) {
            partial.delete()
            _state.value = _state.value.copy(
                downloading = null,
                error = "Could not download the model (${e.message ?: "no connection"}). Try again on Wi-Fi: it carries on from where it stopped.",
            )
            false
        }
    }

    suspend fun delete(model: WhisperModel) {
        lock.withLock { if (loaded == model) releaseLocked() }
        file(model).delete()
        refresh()
    }

    /** Transcribes Italian speech. Returns null if the model could not be loaded. */
    suspend fun transcribe(model: WhisperModel, samples: FloatArray): String? = withContext(Dispatchers.Default) {
        lock.withLock {
            if (!loadLocked(model)) return@withLock null
            WhisperText.clean(
                WhisperNative.transcribe(handle, samples, "it", threads, WhisperTuning.audioCtx(samples.size), WhisperTuning.PROMPT),
            )
        }
    }

    /**
     * Loads [model] ahead of time, so the first answer is not kept waiting while a file of up to
     * 190 MB is read. Called when a speaking step appears; does nothing if the model is already loaded.
     */
    suspend fun warm(model: WhisperModel) = withContext(Dispatchers.Default) {
        lock.withLock { loadLocked(model) }
    }

    private fun loadLocked(model: WhisperModel): Boolean {
        if (!WhisperNative.available || model !in _state.value.installed) return false
        if (loaded == model) return true
        releaseLocked()
        val h = WhisperNative.init(file(model).absolutePath)
        if (h == 0L) return false
        handle = h
        loaded = model
        return true
    }

    /** Big cores only; see [WhisperTuning.threads]. */
    private val threads: Int by lazy {
        val cores = Runtime.getRuntime().availableProcessors()
        val freqs = (0 until cores).map { i ->
            runCatching { File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq").readText().trim().toLong() }.getOrDefault(0L)
        }
        WhisperTuning.threads(freqs, cores)
    }

    /** Frees the model's memory (about the size of the file). Called when the app is done with speech. */
    suspend fun release() = lock.withLock { releaseLocked() }

    private fun releaseLocked() {
        if (handle != 0L) WhisperNative.free(handle)
        handle = 0L
        loaded = null
    }
}

/**
 * The recording as it grows, so it can be transcribed while the learner is still speaking. The recorder
 * writes [buffer] and then publishes how many samples are ready; readers copy only that many.
 */
class LiveAudio(patience: Patience = Patience.REPEATING) {
    val buffer = FloatArray(WhisperRecorder.bufferSamples(patience))

    @Volatile var ready: Int = 0
        private set

    @Volatile var heardSpeech: Boolean = false
        private set

    /** How long it has been quiet since the last speech. */
    @Volatile var quietMillis: Int = 0
        private set

    fun publish(count: Int, speech: Boolean, quietMs: Int) {
        ready = count
        heardSpeech = speech
        quietMillis = quietMs
    }

    fun snapshot(): FloatArray = buffer.copyOf(ready)
}

/** Records the microphone at 16 kHz until the learner stops, goes quiet, or time runs out. */
object WhisperRecorder {
    private const val RATE = 16_000
    private const val FRAME = RATE / 10
    /** A second more than the endpointer allows. */
    fun bufferSamples(patience: Patience): Int = RATE * (patience.maxMs / 1000 + 1)

    /**
     * Hands over the microphone's sound a tenth of a second at a time until the caller is cancelled. False when it
     * could not be opened or was taken away. [onFrame] must be quick: it runs between two readings.
     */
    @SuppressLint("MissingPermission") // the caller checks RECORD_AUDIO first
    suspend fun stream(onFrame: (FloatArray) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val minBuffer = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return@withContext false
        val recorder = try {
            AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(minBuffer, RATE * 2))
        } catch (_: Exception) {
            return@withContext false
        }
        val buffer = ShortArray(FRAME)
        try {
            if (recorder.state != AudioRecord.STATE_INITIALIZED) return@withContext false
            recorder.startRecording()
            while (coroutineContext.isActive) {
                var got = 0
                while (got < FRAME) {
                    val n = recorder.read(buffer, got, FRAME - got)
                    if (n <= 0) return@withContext false
                    got += n
                }
                onFrame(FloatArray(FRAME) { buffer[it] / 32768f })
            }
            true
        } catch (_: IllegalStateException) {
            false
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }
    }

    /** Returns null if the microphone could not be opened. [stopRequested] is polled every 100 ms. */
    @SuppressLint("MissingPermission") // the caller checks RECORD_AUDIO first
    suspend fun record(
        onLevel: (Float) -> Unit,
        stopRequested: () -> Boolean,
        live: LiveAudio? = null,
        patience: Patience = Patience.REPEATING,
    ): Recording? = withContext(Dispatchers.IO) {
        val minBuffer = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return@withContext null
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, max(minBuffer, FRAME * 2 * 4),
            )
        } catch (_: Exception) {
            return@withContext null
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext null
        }
        val endpointer = Endpointer(silenceMs = patience.silenceMs, maxMs = patience.maxMs)
        val all = live?.buffer ?: FloatArray(bufferSamples(patience))
        var count = 0
        val buffer = ShortArray(FRAME)
        try {
            recorder.startRecording()
            while (coroutineContext.isActive) {
                var got = 0
                while (got < FRAME) {
                    val n = recorder.read(buffer, got, FRAME - got)
                    if (n <= 0) return@withContext if (count > 0) finish(all, count, endpointer) else null
                    got += n
                }
                var sum = 0.0
                for (i in 0 until FRAME) {
                    val v = buffer[i] / 32768f
                    all[count + i] = v
                    sum += v * v
                }
                count += FRAME
                val rms = sqrt(sum / FRAME)
                onLevel(min(1f, (rms * 12).toFloat()))
                val decision = endpointer.onFrame(rms)
                live?.publish(count, endpointer.heardSpeech, endpointer.trailingQuietFrames * 100)
                if (stopRequested() || decision != Endpointer.Decision.CONTINUE) break
            }
            finish(all, count, endpointer)
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }
    }

    private fun finish(all: FloatArray, count: Int, endpointer: Endpointer): Recording {
        // Keep a third of a second of the trailing quiet so the last word is not clipped.
        val trim = max(0, endpointer.trailingQuietFrames - 3) * FRAME
        return Recording(all.copyOf(max(0, count - trim)), endpointer.heardSpeech)
    }
}
