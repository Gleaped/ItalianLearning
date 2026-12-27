package com.gleaped.italianlearning.speech

import com.gleaped.italianlearning.domain.speech.SpeakerGender
import android.speech.tts.UtteranceProgressListener
import android.os.Looper
import android.os.SystemClock
import android.os.Handler
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import androidx.core.content.ContextCompat
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.NameInAudio
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.speech.RecordedVoice
import com.gleaped.italianlearning.domain.speech.RecordedVoices
import com.gleaped.italianlearning.domain.speech.VoiceChoice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

enum class TtsStatus { INITIALISING, READY, NO_ITALIAN_VOICE, UNAVAILABLE }

/** An installed Italian voice the learner can choose in Settings. */
data class VoiceOption(val name: String, val label: String)

/**
 * Wraps Android TextToSpeech with an Italian (it-IT) voice. Created lazily and kept for
 * the app's lifetime; speech is offline when the device has the Italian voice data.
 *
 * The main voice is the learner's choice, or else the best-quality Italian voice installed.
 * Dialogues use a second voice for the other speaker; with only one voice installed, the
 * same voice is pitched lower instead so the speakers can still be told apart.
 */
class TtsManager(context: Context, private val pack: VoicePack? = null) {
    private val packPlayer = VoicePlayer()
    private val main = Handler(Looper.getMainLooper())

    /** Music turns down while a line is spoken; a call or another app that takes the sound ends it. */
    private val focus = SpeechFocus(context, duck = true) { if (isSpeaking && !soundHeldByTalk) stop() }
    private var focusTaken = false

    /**
     * A hands-free talk holds the sound for its whole length, so its lines must not ask for it again. It is given
     * back here before the talk takes it: otherwise the talk's own request would cut off the line being spoken.
     */
    var soundHeldByTalk = false
        set(value) {
            field = value
            if (value && focusTaken) {
                main.removeCallbacks(giveBack)
                focusTaken = false
                focus.release()
            }
        }

    private val _unplugged = MutableStateFlow(0)

    /** Goes up each time earbuds are pulled out: a talk that goes on by itself should wait. */
    val unplugged: StateFlow<Int> = _unplugged.asStateFlow()

    private val _started = MutableStateFlow(0)

    /** Goes up each time the app starts to speak: an open microphone would hear it. */
    val started: StateFlow<Int> = _started.asStateFlow()

    private val giveBack = object : Runnable {
        override fun run() {
            if (isSpeaking) {
                main.postDelayed(this, FOCUS_CHECK_MS)
            } else if (focusTaken) {
                focusTaken = false
                focus.release()
            }
        }
    }

    init {
        // Earbuds pulled out: the lesson does not go on aloud for everyone around.
        ContextCompat.registerReceiver(
            context.applicationContext,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    _unplugged.value++
                    stop()
                    AnswerRecorder.interruptPlayback()
                }
            },
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /** Before anything is spoken. */
    private fun aboutToSpeak() {
        _started.value++
        if (soundHeldByTalk) return
        focusTaken = true
        focus.take()
        main.removeCallbacks(giveBack)
        main.postDelayed(giveBack, FOCUS_CHECK_MS)
    }

    /** The last utterance of a phone-voice sequence, and what to run once it has been said. */
    @Volatile
    private var afterSequence: Pair<String, () -> Unit>? = null
    private val _status = MutableStateFlow(TtsStatus.INITIALISING)
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    private val _voices = MutableStateFlow<List<VoiceOption>>(emptyList())

    /** Installed Italian voices that work offline, best first. */
    val voices: StateFlow<List<VoiceOption>> = _voices.asStateFlow()

    private var baseRate = 0.9f

    /** What was asked for while the phone's voice was still starting. */
    private var pending: (() -> Unit)? = null
    private var restartedAt = -RESTART_EVERY_MS
    private val italian: Locale = Locale.forLanguageTag("it-IT")
    private var installed: List<Voice> = emptyList()
    private var preferredName: String = ""
    private var mainVoice: Voice? = null
    private var secondVoice: Voice? = null

    private val appContext = context.applicationContext
    private var tts: TextToSpeech = newEngine()

    private fun newEngine() = TextToSpeech(appContext) { result -> onInit(result) }

    /** Runs what was asked for while the voice was starting; without a voice this only lets a talk go on. */
    private fun sayPending() {
        val waiting = pending
        pending = null
        waiting?.invoke()
    }

    /**
     * Android sometimes closes the phone's voice behind the app's back, and from then on it refuses every
     * line. It is started afresh and asked again through [retry]; false when that was tried just now.
     */
    private fun restart(retry: () -> Unit): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - restartedAt < RESTART_EVERY_MS) return false
        restartedAt = now
        runCatching { tts.shutdown() }
        _status.value = TtsStatus.INITIALISING
        pending = retry
        tts = newEngine()
        return true
    }

    private fun onInit(result: Int) {
        if (result != TextToSpeech.SUCCESS) {
            _status.value = TtsStatus.UNAVAILABLE
            sayPending()
            return
        }
        val lang = tts.setLanguage(italian)
        _status.value = if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
            TtsStatus.NO_ITALIAN_VOICE
        } else {
            TtsStatus.READY
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = sequenceEnded(utteranceId)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = sequenceEnded(utteranceId)
        })
        refreshVoices()
        sayPending()
    }

    /** Lines being written to a file by the phone's voice, by utterance. */
    private val writing = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    /**
     * The phone's voice saying [text], written to [file]: for places that need the sound itself and have no
     * recording of the line. False when the phone has no Italian voice or does not answer.
     */
    suspend fun write(text: String, second: Boolean, file: File): Boolean {
        val ready = withTimeoutOrNull(WRITE_MS) { status.first { it != TtsStatus.INITIALISING } }
        if (ready != TtsStatus.READY) return false
        val id = "file-${file.name}"
        val done = CompletableDeferred<Unit>()
        writing[id] = done
        tts.setSpeechRate(1f)
        useVoice(second)
        val asked = runCatching { tts.synthesizeToFile(text, null, file, id) }.getOrDefault(TextToSpeech.ERROR)
        val finished = asked == TextToSpeech.SUCCESS && withTimeoutOrNull(WRITE_MS) { done.await() } != null
        writing.remove(id)
        return finished && file.length() > 0
    }

    /** The recording of [text] by talker [code] ('a' to 'f'), or null when it has not been downloaded. */
    fun talkerFile(text: String, code: Char): File? = when (code) {
        'a' -> recordingFor(text, second = false)
        'b' -> recordingFor(text, second = true)
        else -> runCatching { pack?.fileFor(text, code.toString()) }.getOrNull()
    }

    /** Other recordings, any [count] of them long enough to be a sentence: the people at the next table. */
    fun someRecordings(count: Int): List<File> = pack?.some(count).orEmpty()

    /** Plays [files] at exactly [speed], whatever the voice's usual pace. [onDone] runs after the last, not after a [stop]. */
    fun playFiles(files: List<File>, speed: Float, gapMs: Long = 0, onDone: () -> Unit = {}) {
        stop()
        aboutToSpeak()
        packPlayer.play(files, speed, gapMs, onDone)
    }

    /** Called on the engine's own thread; a sequence cut short by [stop] never gets here. */
    private fun sequenceEnded(utteranceId: String?) {
        writing[utteranceId.orEmpty()]?.complete(Unit)
        main.post {
            val waiting = afterSequence
            if (waiting != null && waiting.first == utteranceId) {
                afterSequence = null
                waiting.second()
            }
        }
    }

    /**
     * Whether [text] can be spoken in the same voice as the recorded lines around it: always true
     * when no recordings are installed, since the phone's voice then reads everything.
     */
    fun hasVoiceFor(text: String, second: Boolean): Boolean {
        val voicePack = pack?.takeIf { it.state.value.installed } ?: return true
        val voice = if (second) AudioKey.VOICE_SECOND else AudioKey.VOICE_MAIN
        return runCatching { fileFor(voicePack, text, voice) }.getOrNull() != null
    }

    /** Re-reads the installed voices; called when Settings opens, as voices can be added at any time. */
    fun refreshVoices() {
        if (_status.value != TtsStatus.READY) return
        // Some engines throw or return null here; the engine's default voice is then used.
        val all = runCatching { tts.voices }.getOrNull().orEmpty().filterNotNull()
        val usable = all.filter { v ->
            v.locale?.language == "it" &&
                !v.isNetworkConnectionRequired &&
                v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }
        val order = VoiceChoice.rank(usable.map { VoiceChoice.Candidate(it.name, it.quality, it.locale?.country == "IT") })
        installed = order.mapNotNull { name -> usable.firstOrNull { it.name == name } }
        _voices.value = installed.mapIndexed { index, v ->
            VoiceOption(v.name, "Voce ${index + 1}" + if (v.quality >= Voice.QUALITY_HIGH) " (high quality)" else "")
        }
        choose()
    }

    /** The voice chosen in Settings by name; blank means the best one installed. */
    fun setPreferredVoice(name: String) {
        preferredName = name
        choose()
    }

    private fun choose() {
        val names = installed.map { it.name }
        mainVoice = VoiceChoice.main(names, preferredName)?.let { n -> installed.firstOrNull { it.name == n } }
        secondVoice = VoiceChoice.second(names, mainVoice?.name)?.let { n -> installed.firstOrNull { it.name == n } }
    }

    /** The chosen recorded voices, as stored in Settings (see [RecordedVoices.parse]); see [fileFor]. */
    @Volatile
    var voiceStyle: String = ""

    /** The learner's name as lessons show it (LearnerName.clean), to find the recordings of lines that greet them. */
    @Volatile
    var learnerName: String = ""

    /** Whether the recorded voices are on this phone. */
    val hasRecordings: Boolean get() = pack?.state?.value?.installed == true

    /**
     * The natural-voice recordings of [text] read as a dialogue (turns alternate voices), in the
     * chosen style; null unless the pack has every turn. Used by players that sequence lines themselves.
     */
    fun packFiles(text: String, second: Boolean? = null): List<java.io.File>? {
        val voicePack = pack ?: return null
        return runCatching { turnFiles(voicePack, SpeakableText.dialogueTurns(text), second) }.getOrNull()
    }

    /** The recordings of a whole [text], sentence by sentence in its one voice; null unless the pack has them all. */
    fun textFiles(sentences: List<String>, text: String): List<java.io.File>? {
        val voicePack = pack ?: return null
        return sentences.map { fileFor(voicePack, it, null, partOf = text) ?: return null }
    }

    /** One recording for each of [turns], or null unless the pack has them all. */
    private fun turnFiles(voicePack: VoicePack, turns: List<String>, second: Boolean?): List<java.io.File>? {
        fun starting(man: Boolean?): List<java.io.File>? =
            turns.mapIndexed { index, turn -> fileFor(voicePack, turn, turnVoice(index, turns, man)) ?: return null }
        starting(second)?.let { return it }
        if (second != null || turns.size == 1) return null
        // A pack made by an older app may start with the other voice, or hold the whole text as one line.
        return starting(!SpeakerGender.startsSecond(turns)) ?: fileFor(voicePack, turns.joinToString(" "), null)?.let { listOf(it) }
    }

    /**
     * The recording of [text] in [voice], in the chosen voice when its pack has it, else the default voice.
     * [voice] null: the line has no set speaker, and its voice follows from the recorded text ([AudioKey.autoVoice]),
     * or from [partOf], the whole text it was taken from.
     */
    private fun fileFor(voicePack: VoicePack, text: String, voice: String?, partOf: String? = null): java.io.File? {
        fun own(form: String) = AudioKey.autoVoice(partOf ?: form)
        val forms = listOf(text) + NameInAudio.recordedForms(text, learnerName)
        for (form in forms) {
            recordingOf(voicePack, form, voice ?: own(form))?.let { return it }
        }
        // Older packs hold such a line in the woman's voice only, or a sentence in a voice of its own.
        if (voice == null) {
            for (form in forms) {
                val other = if (own(form) == AudioKey.VOICE_MAIN) AudioKey.VOICE_SECOND else AudioKey.VOICE_MAIN
                recordingOf(voicePack, form, other)?.let { return it }
            }
        }
        return null
    }

    /** The recording that [speakSequence] plays for the single line [text], or null when the phone's voice reads it. */
    fun recordingFor(text: String, second: Boolean?): java.io.File? {
        val voicePack = pack ?: return null
        val voice = second?.let { if (it) AudioKey.VOICE_SECOND else AudioKey.VOICE_MAIN }
        return runCatching { fileFor(voicePack, text, voice) }.getOrNull()
    }

    /** The voice of turn [index]: a lone line with no set speaker goes by [AudioKey.autoVoice]; a dialogue alternates, from [SpeakerGender.startsSecond]. */
    private fun turnVoice(index: Int, turns: List<String>, second: Boolean?): String? =
        if (second == null && turns.size == 1) null else AudioKey.voiceForTurn(index, second ?: SpeakerGender.startsSecond(turns))

    private fun recordingOf(voicePack: VoicePack, text: String, voice: String): java.io.File? {
        val code = RecordedVoices.parse(voiceStyle).codeFor(voice)
        if (code != voice) voicePack.fileFor(text, code)?.let { return it }
        return voicePack.fileFor(text, voice)
    }

    /**
     * Plays the sample line in [voice], so the learner hears the real voice before choosing or
     * downloading it. False when there is no recording of it.
     */
    fun playSample(voice: RecordedVoice): Boolean {
        val voicePack = pack ?: return false
        val files = listOfNotNull(voicePack.sampleOf(voice))
        if (files.isEmpty()) return false
        if (_status.value == TtsStatus.READY) tts.stop()
        aboutToSpeak()
        packPlayer.play(files, speed = (baseRate / 0.9f).coerceIn(0.6f, 1.4f))
        return true
    }

    fun setRate(rate: Float) {
        baseRate = rate.coerceIn(0.5f, 1.5f)
    }

    /**
     * Speaks [text]. With [second] true the man's voice is used, false the woman's; null (no set
     * speaker) lets the line's text choose, so such lines split evenly ([AudioKey.autoVoice]).
     * With [dialogue], lines separated by a dash are read by alternating voices; so are a short question
     * and its answer that nobody gave a speaker ([SpeakableText.quickTurns]).
     */
    fun speak(text: String, slow: Boolean = false, second: Boolean? = null, dialogue: Boolean = false, fast: Boolean = false) {
        // The recordings are a bonus: any failure there falls through to the phone's voice.
        pending = null
        if (runCatching { speakFromPack(text, slow, second, dialogue, fast) }.getOrDefault(false)) return
        when (_status.value) {
            TtsStatus.INITIALISING -> pending = { speak(text, slow, second, dialogue, fast) }
            TtsStatus.READY -> {
                packPlayer.stop()
                aboutToSpeak()
                tts.setSpeechRate(if (slow) baseRate * 0.7f else if (fast) baseRate * FAST_FACTOR else baseRate)
                val turns = turnsOf(text, second, dialogue)
                turns.forEachIndexed { index, turn ->
                    useVoice(second = (turnVoice(index, turns, second) ?: AudioKey.autoVoice(turn)) == AudioKey.VOICE_SECOND)
                    val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    val r = tts.speak(turn, mode, null, "it-${text.hashCode()}-$index")
                    if (r == TextToSpeech.ERROR) {
                        Log.w("TtsManager", "speak failed")
                        restart { speak(text, slow, second, dialogue, fast) }
                        return
                    }
                }
            }
            TtsStatus.NO_ITALIAN_VOICE, TtsStatus.UNAVAILABLE -> Unit
        }
    }

    /**
     * Plays [text] recorded by talker [talker] (0 = main voice; see [TALKER_VOICES]). Returns false when
     * the pack has no such recording, so the caller can fall back to [speak].
     */
    fun speakTalker(text: String, talker: Int, slow: Boolean = false): Boolean {
        val voicePack = pack ?: return false
        val code = TALKER_VOICES.getOrNull(talker)?.toString() ?: return false
        val file = runCatching { voicePack.fileFor(text, code) }.getOrNull() ?: return false
        if (_status.value == TtsStatus.READY) tts.stop()
        aboutToSpeak()
        packPlayer.play(listOf(file), speed = (if (slow) 0.75f else 1.0f) * (baseRate / 0.9f).coerceIn(0.6f, 1.4f))
        return true
    }

    private fun turnsOf(text: String, second: Boolean?, dialogue: Boolean): List<String> = when {
        dialogue -> SpeakableText.dialogueTurns(text)
        second == null -> SpeakableText.quickTurns(text)
        else -> listOf(text)
    }

    /**
     * Plays the natural-voice recording of the text when the downloaded pack has every line of it.
     * A text that is only partly in the pack is read by the phone's voice as a whole, so one
     * sentence never switches voice halfway.
     */
    private fun speakFromPack(text: String, slow: Boolean, second: Boolean?, dialogue: Boolean, fast: Boolean = false): Boolean {
        val voicePack = pack ?: return false
        // An older pack holds a question and its answer as one line.
        val files = turnFiles(voicePack, turnsOf(text, second, dialogue), second) ?: turnFiles(voicePack, listOf(text), second) ?: return false
        if (_status.value == TtsStatus.READY) tts.stop()
        aboutToSpeak()
        packPlayer.play(
            files,
            speed = (if (slow) 0.75f else if (fast) FAST_FACTOR else 1.0f) * (baseRate / 0.9f).coerceIn(0.6f, 1.4f),
        )
        return true
    }

    /**
     * Speaks several lines one after another, all in the main or all in the second voice: the
     * partner's reaction and next question, for example; [second] null gives each line its own
     * voice ([AudioKey.autoVoice]), or all of them the voice of [partOf], the text they come from. Natural-voice recordings are used only when the pack has every
     * line; otherwise the phone's voice reads them all. [onDone] runs on the main thread after the last
     * line, also when nothing could be spoken, but not when the speech is stopped.
     */
    fun speakSequence(lines: List<String>, slow: Boolean = false, second: Boolean? = true, partOf: String? = null, onDone: () -> Unit = {}) {
        val spoken = lines.filter { it.isNotBlank() }
        afterSequence = null
        pending = null
        if (spoken.isEmpty()) {
            onDone()
            return
        }
        val voice = when (second) {
            null -> null
            true -> AudioKey.VOICE_SECOND
            false -> AudioKey.VOICE_MAIN
        }
        val played = runCatching {
            val files = spoken.map { pack?.let { p -> fileFor(p, it, voice, partOf) } }
            if (files.none { it == null }) {
                if (_status.value == TtsStatus.READY) tts.stop()
                aboutToSpeak()
                packPlayer.play(files.filterNotNull(), speed = (if (slow) 0.75f else 1.0f) * (baseRate / 0.9f).coerceIn(0.6f, 1.4f), onDone = onDone)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (played) return
        if (_status.value == TtsStatus.INITIALISING) {
            pending = { speakSequence(lines, slow, second, partOf, onDone) }
            return
        }
        if (_status.value != TtsStatus.READY) {
            onDone()
            return
        }
        packPlayer.stop()
        aboutToSpeak()
        tts.setSpeechRate(if (slow) baseRate * 0.7f else baseRate)
        useVoice(second ?: (AudioKey.autoVoice(partOf ?: spoken.first()) == AudioKey.VOICE_SECOND))
        spoken.forEachIndexed { index, line ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val id = "seq-${line.hashCode()}-$index"
            if (index == spoken.lastIndex) afterSequence = id to onDone
            val r = tts.speak(line, mode, null, id)
            if (r == TextToSpeech.ERROR) {
                afterSequence = null
                if (!restart { speakSequence(lines, slow, second, partOf, onDone) }) onDone()
                return
            }
        }
    }

    /**
     * Two people talking to each other: every line in its own voice, one after another. Without a recording of each, the
     * phone's voices take turns. [onDone] as in [speakSequence].
     */
    fun speakTurns(turns: List<Pair<String, Boolean>>, slow: Boolean = false, onDone: () -> Unit = {}) {
        val first = turns.firstOrNull()
        if (first == null) {
            onDone()
            return
        }
        val files = runCatching { turns.map { (line, man) -> pack?.let { fileFor(it, line, if (man) AudioKey.VOICE_SECOND else AudioKey.VOICE_MAIN) } } }.getOrDefault(listOf(null))
        if (files.any { it == null }) {
            // Neighbouring lines of one voice go together.
            val same = turns.takeWhile { it.second == first.second }
            speakSequence(same.map { it.first }, slow, second = first.second) { speakTurns(turns.drop(same.size), slow, onDone) }
            return
        }
        afterSequence = null
        pending = null
        if (_status.value == TtsStatus.READY) tts.stop()
        aboutToSpeak()
        packPlayer.play(files.filterNotNull(), speed = (if (slow) 0.75f else 1.0f) * (baseRate / 0.9f).coerceIn(0.6f, 1.4f), onDone = onDone)
    }

    private fun useVoice(second: Boolean) {
        val other = secondVoice
        val voice = if (second && other != null) other else mainVoice
        // A failure here leaves the engine's current voice in place, which is still Italian.
        if (voice != null) runCatching { tts.setVoice(voice) }
        tts.setPitch(if (second && other == null) SECOND_SPEAKER_PITCH else 1.0f)
    }

    val isSpeaking: Boolean
        get() = packPlayer.isPlaying || (_status.value == TtsStatus.READY && tts.isSpeaking)

    fun stop() {
        afterSequence = null
        pending = null
        packPlayer.stop()
        if (_status.value == TtsStatus.READY) tts.stop()
    }

    private companion object {
        const val SECOND_SPEAKER_PITCH = 0.8f

        /** The phone's voice is started afresh at most this often. */
        const val RESTART_EVERY_MS = 20_000L

        /** How long the phone's voice may take over one line written to a file. */
        const val WRITE_MS = 10_000L

        /** How soon after the last word other apps get their sound back. */
        const val FOCUS_CHECK_MS = 800L

        /** Voice codes of the extra talkers in the pack: a and b are the main and second voice. */
        const val TALKER_VOICES = "abcdef"

        /** "Faster": real conversation is quicker than lesson speech, so listening is trained at this speed too. */
        const val FAST_FACTOR = 1.25f
    }
}
