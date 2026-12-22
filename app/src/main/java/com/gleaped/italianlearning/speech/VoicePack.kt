package com.gleaped.italianlearning.speech

import com.gleaped.italianlearning.domain.speech.VoiceChoiceCodes
import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.RecordedVoice
import com.gleaped.italianlearning.domain.speech.RecordedVoices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/** What the learner sees of the natural-voice packs in Settings. */
data class VoicePackState(
    val installed: Boolean = false,
    val files: Int = 0,
    val megabytes: Int = 0,
    /** Voice codes whose current recordings are installed. */
    val voices: Set<String> = emptySet(),
    /** True when only recordings from before the current voices are installed. */
    val outdated: Boolean = false,
    /** The pack being downloaded, or null. */
    val downloading: String? = null,
    /** 0 to 100 while downloading. */
    val percent: Int = 0,
    val error: String? = null,
)

/**
 * Natural-voice audio rendered ahead of time (tools/audio) and downloaded per voice. Each pack
 * lives in its own folder of the app's private storage, works offline afterwards and is
 * optional: any line the packs lack is read by the phone's own voice instead.
 */
class VoicePack(context: Context) {
    private val root = context.applicationContext.filesDir
    private val cache = context.applicationContext.cacheDir
    private val assets = context.applicationContext.assets

    private val _state = MutableStateFlow(VoicePackState())
    val state: StateFlow<VoicePackState> = _state.asStateFlow()

    @Volatile
    private var known: Map<String, File> = emptyMap()

    init {
        refresh()
    }

    /** The standard pack keeps its old folder name, so an installed pack keeps working after the update. */
    private fun dirFor(pack: String): File = File(root, pack.removeSuffix(".zip"))

    /** The audio file of [text] in [voice], or null when no pack has it. */
    fun fileFor(text: String, voice: String): File? {
        if (known.isEmpty()) return null
        return known[AudioKey.key(text, voice) + ".m4a"]
    }

    /** The sample line in [voice]: from its pack, else the short copy inside the app, so it can be heard before the download. */
    fun sampleOf(voice: RecordedVoice): File? = fileFor(RecordedVoices.SAMPLE, voice.code) ?: runCatching {
        val name = AudioKey.key(RecordedVoices.SAMPLE, voice.code) + ".m4a"
        val copy = File(cache, "sample-$name")
        if (!copy.isFile || copy.length() == 0L) {
            assets.open("voices/$name").use { input -> copy.outputStream().use { input.copyTo(it) } }
        }
        copy
    }.getOrNull()

    /** Downloads what [choice] needs and is not there yet, one pack after another. */
    suspend fun downloadAll(choice: VoiceChoiceCodes) {
        RecordedVoices.packsOf(choice).filterNot(::has).forEach { download(it) }
    }

    fun has(voice: RecordedVoice): Boolean = voice.code in _state.value.voices

    fun refresh() {
        val files = RecordedVoices.all.map { it.pack }.distinct()
            .flatMap { pack -> dirFor(pack).listFiles { f -> AudioKey.isPackFile(f.name) }.orEmpty().toList() }
        known = files.associateBy { it.name }
        val voices = RecordedVoices.all.filter { fileFor(RecordedVoices.SAMPLE, it.code) != null }.map { it.code }.toSet()
        _state.value = _state.value.copy(
            installed = files.isNotEmpty(),
            files = files.size,
            megabytes = (files.sumOf { it.length() } / (1024 * 1024)).toInt(),
            voices = voices,
            outdated = files.isNotEmpty() && voices.isEmpty(),
        )
    }

    /** Downloads and unpacks the pack holding [voice]. Returns true on success; the reason is in [state] otherwise. */
    suspend fun download(voice: RecordedVoice): Boolean = withContext(Dispatchers.IO) {
        _state.value = _state.value.copy(downloading = voice.pack, percent = 0, error = null)
        val zip = File(cache, "voicepack-download.zip")
        val dir = dirFor(voice.pack)
        val fresh = File(root, dir.name + ".new")
        try {
            fetch(RecordedVoices.BASE_URL + voice.pack, zip)
            fresh.deleteRecursively()
            fresh.mkdirs()
            var count = 0
            ZipInputStream(zip.inputStream().buffered()).use { zin ->
                while (true) {
                    val entry = zin.nextEntry ?: break
                    // Only the audio files are taken, under their own names: nothing else can be written.
                    if (!entry.isDirectory && AudioKey.isPackFile(entry.name)) {
                        File(fresh, entry.name).outputStream().use { zin.copyTo(it) }
                        count++
                    }
                }
            }
            if (count == 0) error("The download held no audio.")
            dir.deleteRecursively()
            if (!fresh.renameTo(dir)) error("The voices could not be saved.")
            refresh()
            _state.value = _state.value.copy(downloading = null, percent = 100)
            true
        } catch (e: Exception) {
            fresh.deleteRecursively()
            _state.value = _state.value.copy(
                downloading = null,
                error = "Could not download the voices (${e.message ?: "no connection"}). Try again on Wi-Fi.",
            )
            false
        } finally {
            zip.delete()
        }
    }

    private fun fetch(url: String, target: File) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        try {
            if (connection.responseCode == 404) error("these voices are not published yet")
            if (connection.responseCode != 200) error("server answered ${connection.responseCode}")
            val total = connection.contentLengthLong
            var done = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (total > 0) _state.value = _state.value.copy(percent = (done * 100 / total).toInt())
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    fun deleteAll() {
        RecordedVoices.all.map { it.pack }.distinct().forEach { dirFor(it).deleteRecursively() }
        refresh()
    }
}

/** Plays pre-rendered lines one after another. */
class VoicePlayer {
    private var player: MediaPlayer? = null
    private var generation = 0

    val isPlaying: Boolean get() = player != null

    /** Plays [files] in order at [speed] (1.0 is normal); [onDone] runs after the last, not after a [stop]. */
    fun play(files: List<File>, speed: Float = 1.0f, onDone: () -> Unit = {}) {
        stop()
        val mine = generation
        fun next(index: Int) {
            if (mine != generation) return
            if (index >= files.size) {
                onDone()
                return
            }
            val p = MediaPlayer()
            try {
                p.setDataSource(files[index].absolutePath)
                p.setOnCompletionListener {
                    release(p)
                    next(index + 1)
                }
                p.setOnErrorListener { _, _, _ ->
                    release(p)
                    next(index + 1)
                    true
                }
                p.prepare()
                if (speed != 1.0f) runCatching { p.playbackParams = PlaybackParams().setSpeed(speed) }
                p.start()
                player = p
            } catch (e: Exception) {
                release(p)
                next(index + 1)
            }
        }
        next(0)
    }

    fun stop() {
        generation++
        player?.let { release(it) }
        player = null
    }

    private fun release(p: MediaPlayer) {
        runCatching { p.stop() }
        runCatching { p.release() }
        if (player === p) player = null
    }
}
