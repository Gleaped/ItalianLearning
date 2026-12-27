package com.gleaped.italianlearning.speech

import android.os.Looper
import android.os.Handler
import com.gleaped.italianlearning.domain.speech.VoiceChoiceCodes
import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.RecordedVoice
import com.gleaped.italianlearning.domain.speech.RecordedVoices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    /** Installed packs that have newer recordings on the server. */
    val updates: Set<String> = emptySet(),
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

    @Volatile
    private var cancelled = false

    init {
        // A full set of voices is tens of thousands of files: listed in the background, not at the first frame.
        CoroutineScope(Dispatchers.IO).launch { refresh() }
    }

    /** The standard pack keeps its old folder name, so an installed pack keeps working after the update. */
    private fun dirFor(pack: String): File = File(root, pack.removeSuffix(".zip"))

    /** The audio file of [text] in [voice], or null when no pack has it. */
    fun fileFor(text: String, voice: String): File? {
        if (known.isEmpty()) return null
        return known[AudioKey.key(text, voice) + ".m4a"]
    }

    /** Any [count] recordings as long as a sentence. */
    fun some(count: Int): List<File> {
        val files = known.values.toList()
        if (files.isEmpty()) return emptyList()
        return generateSequence { files.random() }.take(count * 40).filter { it.length() > SENTENCE_BYTES }.distinct().take(count).toList()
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
        withContext(Dispatchers.IO) { refresh() }
        for (voice in RecordedVoices.packsOf(choice).filterNot(::has)) {
            if (!download(voice) && cancelled) return
        }
    }

    fun has(voice: RecordedVoice): Boolean = voice.code in _state.value.voices

    fun refresh() {
        val files = RecordedVoices.all.map { it.pack }.distinct()
            .flatMap { pack -> dirFor(pack).listFiles { f -> AudioKey.isPackFile(f.name) }.orEmpty().toList() }
        known = files.associateBy { it.name }
        val voices = RecordedVoices.all.filter { fileFor(RecordedVoices.SAMPLE, it.code) != null }.map { it.code }.toSet()
        _state.update { it.copy(
            installed = files.isNotEmpty(),
            files = files.size,
            megabytes = (files.sumOf { it.length() } / (1024 * 1024)).toInt(),
            voices = voices,
            outdated = files.isNotEmpty() && voices.isEmpty(),
        ) }
    }

    /** Downloads and unpacks the pack holding [voice]. Returns true on success; the reason is in [state] otherwise. */
    suspend fun download(voice: RecordedVoice): Boolean = withContext(Dispatchers.IO) {
        cancelled = false
        _state.update { it.copy(downloading = voice.pack, percent = 0, error = null) }
        val zip = File(cache, "download-" + voice.pack)
        val dir = dirFor(voice.pack)
        val fresh = File(root, dir.name + ".new")
        val onPercent: (Int) -> Unit = { p -> if (p != _state.value.percent) _state.update { it.copy(percent = p) } }
        try {
            if (patch(voice.pack, dir, onPercent)) {
                refresh()
                _state.update { it.copy(downloading = null, percent = 100, updates = it.updates - voice.pack) }
                return@withContext true
            }
            val download = ResumableDownload(RecordedVoices.BASE_URL + voice.pack, zip)
            download.run(onPercent, cancelled = { cancelled })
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
            if (download.etag.isNotEmpty()) File(fresh, VERSION_FILE).writeText(download.etag)
            dir.deleteRecursively()
            if (!fresh.renameTo(dir)) error("The voices could not be saved.")
            refresh()
            _state.update { it.copy(downloading = null, percent = 100, updates = it.updates - voice.pack) }
            true
        } catch (e: Exception) {
            fresh.deleteRecursively()
            val stopped = cancelled
            _state.update {
                it.copy(
                    downloading = null,
                    error = if (stopped) "Stopped. It carries on from here next time." else "Could not download the voices (${e.message ?: "no connection"}). Try again on Wi-Fi: it carries on from where it stopped.",
                )
            }
            false
        } finally {
            zip.delete()
        }
    }

    /** Fetches only the new recordings of a pack that is already here. False when the whole pack has to come. */
    private fun patch(pack: String, dir: File, onPercent: (Int) -> Unit): Boolean {
        if (dir.listFiles { f -> AudioKey.isPackFile(f.name) }.isNullOrEmpty()) return false
        val patch = PackPatch(RecordedVoices.BASE_URL + pack, dir)
        if (!patch.run(onPercent, cancelled = { cancelled })) return false
        File(dir, VERSION_FILE).writeText(patch.etag)
        return true
    }

    /** Asks the server whether newer recordings exist for the packs on this phone. Quiet when offline. */
    suspend fun checkUpdates() = withContext(Dispatchers.IO) {
        val newer = RecordedVoices.all.filter(::has).map { it.pack }.distinct().filter { pack ->
            val remote = ResumableDownload.look(RecordedVoices.BASE_URL + pack) ?: return@filter false
            val dir = dirFor(pack)
            val mine = runCatching { File(dir, VERSION_FILE).readText() }.getOrNull()
            // Packs from before the version was kept go by date.
            if (mine != null) remote.etag.isNotEmpty() && remote.etag != mine else remote.modifiedMillis > dir.lastModified()
        }.toSet()
        _state.update { it.copy(updates = newer) }
    }

    /** Stops the download under way; what has arrived is kept for next time. */
    fun cancelDownload() {
        cancelled = true
    }

    fun deleteAll() {
        RecordedVoices.all.map { it.pack }.distinct().forEach { pack ->
            dirFor(pack).deleteRecursively()
            listOf("", ".part", ".etag").forEach { File(cache, "download-$pack$it").delete() }
        }
        refresh()
    }

    private companion object {
        /** Kept in each pack's folder: the server's tag of the recordings in it. */
        const val VERSION_FILE = "version.txt"

        /** A recording of about three seconds. */
        const val SENTENCE_BYTES = 20_000L
    }
}

/** Plays pre-rendered lines one after another. */
class VoicePlayer {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var generation = 0

    val isPlaying: Boolean get() = player != null

    /** Plays [files] in order at [speed] (1.0 is normal), with [gapMs] of quiet between them; [onDone] runs after the last, not after a [stop]. */
    fun play(files: List<File>, speed: Float = 1.0f, gapMs: Long = 0, onDone: () -> Unit = {}) {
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
                    if (gapMs > 0 && index < files.lastIndex) handler.postDelayed({ next(index + 1) }, gapMs) else next(index + 1)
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
