package com.gleaped.italianlearning.speech

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import com.gleaped.italianlearning.domain.speech.WhisperText
import com.gleaped.italianlearning.domain.speech.WhisperTuning
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class ParakeetState(
    /** False on a phone that cannot run it: not 64-bit ARM, or too little memory. */
    val supported: Boolean = true,
    /** Why it is not supported, for Settings. */
    val unsupportedReason: String? = null,
    val installed: Boolean = false,
    val downloading: Boolean = false,
    val percent: Int = 0,
    val error: String? = null,
)

/**
 * NVIDIA Parakeet TDT 0.6B v3 (CC-BY-4.0), run on the phone by sherpa-onnx. Far more accurate in Italian
 * than Whisper Base or Small and fast on a recent phone, at the cost of a large one-off download.
 * Nothing here runs unless the learner chose it in Settings; audio never leaves the phone.
 */
class ParakeetEngine(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.filesDir, "parakeet")

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<ParakeetState> = _state.asStateFlow()

    private val lock = Mutex()
    private var recognizer: OfflineRecognizer? = null

    private fun initialState(): ParakeetState {
        ResumableDownload.forget(File(app.filesDir, "parakeet.tar.bz2"))
        val reason = when {
            "arm64-v8a" !in Build.SUPPORTED_ABIS -> "Parakeet needs a 64-bit ARM phone."
            totalMemoryBytes() in 1 until MIN_MEMORY_BYTES ->
                "Parakeet needs a phone with at least 4 GB of memory; it uses about 1 GB while listening."
            else -> null
        }
        return ParakeetState(supported = reason == null, unsupportedReason = reason, installed = installedOnDisk())
    }

    /** True on phones where a second model beside this one could get the app closed. */
    val shortOfMemory: Boolean by lazy { totalMemoryBytes() < ROOMY_MEMORY_BYTES }

    private fun totalMemoryBytes(): Long = runCatching {
        val info = ActivityManager.MemoryInfo()
        (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        info.totalMem
    }.getOrDefault(0L)

    private fun installedOnDisk(): Boolean =
        FILES.all { (name, minBytes) -> File(dir, name).let { it.isFile && it.length() >= minBytes } }

    fun isReady(): Boolean = _state.value.supported && _state.value.installed

    /**
     * Downloads the upstream release archive, about 490 MB, and unpacks its four model files, 640 MB. With room
     * for both, the archive is kept until then, so a dropped line only costs the rest; on a fuller phone the
     * files are unpacked as they arrive.
     */
    suspend fun download(): Boolean = withContext(Dispatchers.IO) {
        _state.value = _state.value.copy(downloading = true, percent = 0, error = null)
        val staging = File(app.filesDir, "parakeet.part")
        val archive = File(app.filesDir, "parakeet.tar.bz2")
        val archivePart = File(app.filesDir, "parakeet.tar.bz2.part")
        var unpacking = false
        try {
            staging.deleteRecursively()
            staging.mkdirs()
            val free = StatFs(app.filesDir.absolutePath).availableBytes
            // A download carried on needs less than one begun: what has arrived already takes its place.
            if (free + archive.length() + archivePart.length() < NEEDED_FREE_BYTES) {
                error("it needs about ${NEEDED_FREE_BYTES / 1_000_000} MB free and the phone has ${free / 1_000_000} MB")
            }
            if (free >= FREE_BYTES_FOR_ARCHIVE || archive.exists() || archivePart.exists()) {
                ResumableDownload(URL_ARCHIVE, archive).run(onPercent = { showPercent(it * 9 / 10) }, cancelled = { false })
                val room = StatFs(app.filesDir.absolutePath).availableBytes
                if (room < UNPACKED_BYTES) error("it needs ${UNPACKED_BYTES / 1_000_000} MB free to unpack and the phone has ${room / 1_000_000} MB")
                val total = archive.length()
                unpacking = true
                unpack(Counting(BufferedInputStream(archive.inputStream(), 1 shl 16)) { done -> showPercent((90 + done * 10 / total).toInt()) }, staging)
            } else {
                unpackAsItArrives(staging)
            }
            FILES.forEach { (name, minBytes) ->
                if (File(staging, name).length() < minBytes) error("the archive did not hold $name")
            }
            lock.withLock {
                releaseLocked()
                dir.deleteRecursively()
                if (!staging.renameTo(dir)) error("the model could not be saved")
            }
            archive.delete()
            _state.value = _state.value.copy(downloading = false, percent = 100, installed = true)
            true
        } catch (e: Exception) {
            staging.deleteRecursively()
            // An archive that cannot be unpacked is of no use; one that only lacked a connection or room is kept for the next attempt.
            if (unpacking) archive.delete()
            _state.value = _state.value.copy(
                downloading = false,
                error = "Could not download Parakeet (${e.message ?: "no connection"}). Try again on Wi-Fi.",
            )
            false
        }
    }

    private fun showPercent(p: Int) {
        if (p != _state.value.percent) _state.value = _state.value.copy(percent = p)
    }

    private fun unpackAsItArrives(staging: File) {
        val connection = URL(URL_ARCHIVE).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = true
        try {
            if (connection.responseCode != 200) error("server answered ${connection.responseCode}")
            val total = connection.contentLengthLong
            unpack(Counting(BufferedInputStream(connection.inputStream, 1 shl 16)) { done -> if (total > 0) showPercent((done * 100 / total).toInt()) }, staging)
        } finally {
            connection.disconnect()
        }
    }

    private fun unpack(input: InputStream, staging: File) {
        TarArchiveInputStream(BZip2CompressorInputStream(input)).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = entry.name.substringAfterLast('/')
                if (FILES.none { it.first == name }) continue
                File(staging, name).outputStream().use { out -> tar.copyTo(out, 1 shl 16) }
            }
        }
    }

    suspend fun delete() {
        lock.withLock {
            releaseLocked()
            withContext(Dispatchers.IO) { dir.deleteRecursively() }
        }
        _state.value = _state.value.copy(installed = false)
    }

    /** Loads the model ahead of the learner's answer (a second or two from flash). */
    suspend fun warm() = withContext(Dispatchers.Default) { lock.withLock { loadLocked() } }

    /** Transcribes 16 kHz mono speech. Returns null if the model could not be loaded. */
    suspend fun transcribe(samples: FloatArray): String? = withContext(Dispatchers.Default) {
        lock.withLock {
            val r = loadLocked() ?: return@withLock null
            val stream = r.createStream()
            try {
                stream.acceptWaveform(samples, SAMPLE_RATE)
                r.decode(stream)
                WhisperText.clean(r.getResult(stream).text)
            } finally {
                stream.release()
            }
        }
    }

    /** Frees the model's memory (about 1 GB). Called when the app goes to the background. */
    suspend fun release() = lock.withLock { releaseLocked() }

    private fun loadLocked(): OfflineRecognizer? {
        recognizer?.let { return it }
        if (!isReady()) return null
        val config = OfflineRecognizerConfig(
            // sherpa-onnx reads the NeMo model's own feature size from its metadata.
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE),
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = File(dir, ENCODER).absolutePath,
                    decoder = File(dir, DECODER).absolutePath,
                    joiner = File(dir, JOINER).absolutePath,
                ),
                tokens = File(dir, TOKENS).absolutePath,
                modelType = "nemo_transducer",
                numThreads = threads,
            ),
            decodingMethod = "greedy_search",
        )
        return runCatching { OfflineRecognizer(config = config) }.getOrNull()?.also { recognizer = it }
    }

    private fun releaseLocked() {
        recognizer?.release()
        recognizer = null
    }

    private val threads: Int by lazy {
        val cores = Runtime.getRuntime().availableProcessors()
        val freqs = (0 until cores).map { i ->
            runCatching { File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq").readText().trim().toLong() }.getOrDefault(0L)
        }
        WhisperTuning.threads(freqs, cores)
    }

    /** Reports how many compressed bytes have been read, for the progress bar. */
    private class Counting(input: InputStream, private val onCount: (Long) -> Unit) : FilterInputStream(input) {
        private var count = 0L

        override fun read(): Int = super.read().also { if (it >= 0) onCount(++count) }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it > 0) { count += it; onCount(count) } }
    }

    companion object {
        /** Id stored in the recogniser-model setting. */
        const val ID = "parakeet"
        const val LABEL = "Parakeet"
        const val APPROX_MB = 640

        private const val SAMPLE_RATE = 16_000
        private const val MIN_MEMORY_BYTES = 3_500_000_000L
        private const val NEEDED_FREE_BYTES = 900_000_000L

        /** The four files, and a little over. */
        private const val UNPACKED_BYTES = 680_000_000L
        private const val FREE_BYTES_FOR_ARCHIVE = 1_400_000_000L

        /** Below this the phone does not hold Parakeet and Whisper at the same time. */
        private const val ROOMY_MEMORY_BYTES = 7_000_000_000L
        private const val URL_ARCHIVE =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2"
        private const val ENCODER = "encoder.int8.onnx"
        private const val DECODER = "decoder.int8.onnx"
        private const val JOINER = "joiner.int8.onnx"
        private const val TOKENS = "tokens.txt"

        /** Files and a lower bound on their size, so a cut-off download is never taken as installed. */
        private val FILES = listOf(
            ENCODER to 500_000_000L,
            DECODER to 1_000_000L,
            JOINER to 1_000_000L,
            TOKENS to 10_000L,
        )
    }
}
