package com.gleaped.italianlearning.speech

import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.RadioLine
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.SpeakerGender
import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.gleaped.italianlearning.domain.speech.SpeakableText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Plays a list of recordings one after another with a pause between them: the natural-voice
 * pack when it has a recording, else its own Italian TextToSpeech (dialogue turns in two pitches).
 * [current] follows the line being played; [finished] turns true after the last.
 */
class RadioPlayer(
    context: Context,
    private val shared: TtsManager,
    /** A line was heard to its end. */
    private val onHeard: (RadioLine) -> Unit = {},
) {
    private val handler = Handler(Looper.getMainLooper())
    private val player = VoicePlayer()
    private var generation = 0
    private var lines: List<RadioLine> = emptyList()
    private var pace = 1f
    private var pauseMs = 1_400L
    private var ttsReady = false

    /** True once it is known that the phone itself has no Italian voice. */
    private val _voiceless = MutableStateFlow(false)
    val voiceless: StateFlow<Boolean> = _voiceless.asStateFlow()

    /**
     * Asked at the end of a list for the next one, which then begins by itself; null ends the round. The player
     * counts as playing in between, so the phone stays awake for it and a pause then is a pause.
     */
    var onEnd: () -> List<RadioLine>? = { null }

    /** Whether the line being played, and any line of this round, could be heard: without a voice they only pass by on screen. */
    private var audible = false
    private var anyAudible = false

    private val _current = MutableStateFlow(-1)
    val current: StateFlow<Int> = _current.asStateFlow()
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()
    private val _finished = MutableStateFlow(false)
    val finished: StateFlow<Boolean> = _finished.asStateFlow()

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status -> onInit(status) }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _voiceless.value = true
            return
        }
        ttsReady = tts.setLanguage(Locale.forLanguageTag("it-IT")) >= TextToSpeech.LANG_AVAILABLE
        _voiceless.value = !ttsReady
        tts.setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = lineDone(utteranceId)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = lineDone(utteranceId)
        })
    }

    /** [pace] 1 is the speed the lines were recorded at. */
    fun play(lines: List<RadioLine>, from: Int, pace: Float, pauseMs: Long) {
        stop()
        if (from !in lines.indices) return
        this.lines = lines
        anyAudible = false
        this.pace = pace
        this.pauseMs = pauseMs
        _finished.value = false
        _playing.value = true
        playAt(from, generation)
    }

    private fun playAt(index: Int, mine: Int) {
        if (mine != generation) return
        if (index > lines.lastIndex) {
            val more = if (anyAudible) onEnd() else null
            if (!more.isNullOrEmpty()) {
                lines = more
                _current.value = -1
                handler.postDelayed({ playAt(0, mine) }, NEXT_LIST_MS)
                return
            }
            _playing.value = false
            _finished.value = true
            return
        }
        _current.value = index
        val line = lines[index]
        val text = line.text
        val files = runCatching {
            if (line.turns.isNotEmpty()) line.turns.map { shared.talkerFile(it.text, it.voice) }.takeIf { null !in it }?.filterNotNull()
            else if (line.sentences.isEmpty()) shared.packFiles(text) else shared.textFiles(line.sentences, text)
        }.getOrNull()
        audible = files != null || ttsReady
        if (audible) anyAudible = true
        if (files != null) {
            shared.stop()
            player.play(files, speed = pace, gapMs = if (line.turns.isNotEmpty()) TURN_GAP_MS else if (line.sentences.isEmpty()) 0 else SENTENCE_GAP_MS) { next(index, mine) }
            return
        }
        if (!ttsReady) {
            // Not recorded, and the phone cannot say it: the rest goes on. With no voice at all, the text shows for a reading-speed moment.
            if (anyAudible) handler.post { playAt(index + 1, mine) } else handler.postDelayed({ next(index, mine) }, 400L + text.length * 60L)
            return
        }
        tts.setSpeechRate(0.95f * pace)
        // A text is one voice from beginning to end.
        val turns = line.turns.map { it.text }.ifEmpty { line.sentences.ifEmpty { SpeakableText.dialogueTurns(text) } }
        val second = line.sentences.isEmpty() && turns.size > 1 && SpeakerGender.startsSecond(turns)
        turns.forEachIndexed { t, turn ->
            val low = if (line.turns.isNotEmpty()) line.turns[t].voice in LiveListening.MEN else line.sentences.isEmpty() && AudioKey.voiceForTurn(t, second) == AudioKey.VOICE_SECOND
            tts.setPitch(if (low) 0.8f else 1.0f)
            val id = if (t == turns.lastIndex) "r$mine-$index-end" else "r$mine-$index-$t"
            tts.speak(turn, if (t == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        }
        tts.setPitch(1.0f)
    }

    private fun lineDone(utteranceId: String?) {
        val id = utteranceId ?: return
        if (!id.endsWith("-end")) return
        val parts = id.removePrefix("r").split('-')
        val mine = parts.getOrNull(0)?.toIntOrNull() ?: return
        val index = parts.getOrNull(1)?.toIntOrNull() ?: return
        handler.post { next(index, mine) }
    }

    private fun next(index: Int, mine: Int) {
        if (mine != generation) return
        if (audible) onHeard(lines[index])
        handler.postDelayed({ playAt(index + 1, mine) }, pauseMs)
    }

    /** On to the next line; after the last one the round ends as if it had been heard out. */
    fun skip() {
        if (_finished.value || lines.isEmpty()) return
        stop()
        _playing.value = true
        playAt(_current.value + 1, generation)
    }

    /** Stops after the current line is cut short; [current] keeps its value for resuming. */
    fun stop() {
        generation++
        handler.removeCallbacksAndMessages(null)
        player.stop()
        runCatching { tts.stop() }
        _playing.value = false
    }

    private companion object {
        const val SENTENCE_GAP_MS = 350L
        const val TURN_GAP_MS = 150L
        const val NEXT_LIST_MS = 3_000L
    }

    /** Back to the start, for a new list. */
    fun reset() {
        stop()
        _current.value = -1
        _finished.value = false
    }

    fun shutdown() {
        stop()
        runCatching { tts.shutdown() }
    }
}
