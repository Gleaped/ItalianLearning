package com.gleaped.italianlearning.speech

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** One prompt of a hands-free round: the English cue, then the Italian answer. */
data class SpokenPrompt(
    val english: String,
    val italian: String,
    /** Said in place of the second hearing. */
    val example: String? = null,
    val question: SpokenQuestion? = null,
)

/** For a prompt that is a question in Italian: its cue is said in Italian, and the answer comes once, with time to say it after. */
data class SpokenQuestion(val manVoice: Boolean, val answerVoice: Boolean?, val answerPauseMs: Long, val echoPauseMs: Long)

enum class HandsFreeStatus { STARTING, READY, NO_ITALIAN, UNAVAILABLE }

/**
 * Plays a hands-free round prompt by prompt: the English cue in the phone's voice, a silence to
 * answer in, then the Italian twice, in the natural recorded voices when the word has a recording
 * and else in the phone's Italian voice. Once started it needs no further calls from the screen,
 * and [current] follows what is being said.
 */
class HandsFreeVoice(
    context: Context,
    private val shared: TtsManager,
    /** The prompt at this place was asked and answered. */
    private val onHeard: (Int) -> Unit = {},
) {
    private val handler = Handler(Looper.getMainLooper())
    private val player = VoicePlayer()
    private var generation = 0
    private var round: Round? = null

    /** What [play] was asked for. */
    private class Round(
        val prompts: List<SpokenPrompt>,
        val rate: Float,
        val answerPauseMs: Long,
        val repeatPauseMs: Long,
        val afterPauseMs: Long,
    )

    /** What to do when the phrase being spoken ends, by the id it was spoken under. */
    private var whenSpoken: Pair<String, () -> Unit>? = null

    private val _status = MutableStateFlow(HandsFreeStatus.STARTING)
    val status: StateFlow<HandsFreeStatus> = _status.asStateFlow()

    /** Index of the prompt being spoken, or -1 before the first; [stop] keeps it, for resuming. */
    private val _current = MutableStateFlow(-1)
    val current: StateFlow<Int> = _current.asStateFlow()

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    /** True once the last prompt of the round has finished. */
    private val _finished = MutableStateFlow(false)
    val finished: StateFlow<Boolean> = _finished.asStateFlow()

    /** True when no English voice is installed: cues are then shown on screen only. */
    var englishMissing = false
        private set

    /** True when only the recorded voices speak Italian here: [canSay] tells which answers they have. */
    var italianMissing = false
        private set

    fun canSay(text: String, second: Boolean? = null): Boolean = !italianMissing || shared.packFiles(text, second) != null

    /** True from the moment the answer is given, so the screen does not show it before. */
    private val _answered = MutableStateFlow(false)
    val answered: StateFlow<Boolean> = _answered.asStateFlow()

    private val italian = Locale.forLanguageTag("it-IT")
    private var english: Locale? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { result -> onInit(result) }

    private fun onInit(result: Int) {
        if (result != TextToSpeech.SUCCESS) {
            _status.value = HandsFreeStatus.UNAVAILABLE
            return
        }
        if (tts.isLanguageAvailable(italian) < TextToSpeech.LANG_AVAILABLE) {
            // The recorded voices can say the answers on their own.
            if (!shared.hasRecordings) {
                _status.value = HandsFreeStatus.NO_ITALIAN
                return
            }
            italianMissing = true
        }
        english = listOf(Locale.UK, Locale.US, Locale.ENGLISH).firstOrNull { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
        englishMissing = english == null
        // Media volume, like a podcast, so it plays through earbuds at the level the learner set.
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = spoken(utteranceId)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = spoken(utteranceId)
        })
        _status.value = HandsFreeStatus.READY
    }

    /** Plays [prompts] from [from] on; anything already playing is replaced. */
    fun play(prompts: List<SpokenPrompt>, from: Int, rate: Float, answerPauseMs: Long, repeatPauseMs: Long, afterPauseMs: Long) {
        if (_status.value != HandsFreeStatus.READY || from !in prompts.indices) return
        halt()
        round = Round(prompts, rate, answerPauseMs, repeatPauseMs, afterPauseMs)
        _finished.value = false
        _playing.value = true
        cue(from, generation)
    }

    private fun cue(index: Int, mine: Int) {
        val r = round ?: return
        if (mine != generation) return
        if (index > r.prompts.lastIndex) {
            _finished.value = true
            _playing.value = false
            return
        }
        _answered.value = false
        _current.value = index
        val prompt = r.prompts[index]
        if (prompt.question != null) {
            sayItalian(prompt.english, prompt.question.manVoice, r.rate, "h$mine-$index-cue") {
                after(prompt.question.answerPauseMs, mine) { answer(index, mine, again = true) }
            }
            return
        }
        val en = english
        if (en == null) {
            // No English voice: the cue is on screen, so leave a little longer to read it.
            after(r.answerPauseMs + 1_500, mine) { answer(index, mine, again = false) }
            return
        }
        say(r.prompts[index].english, en, r.rate, "h$mine-$index-cue") {
            after(r.answerPauseMs, mine) { answer(index, mine, again = false) }
        }
    }

    private fun answer(index: Int, mine: Int, again: Boolean) {
        val r = round ?: return
        if (mine != generation) return
        val prompt = r.prompts[index]
        val text = prompt.example?.takeIf { again && shared.packFiles(it) != null } ?: prompt.italian
        val next = {
            if (again) {
                onHeard(index)
                after(prompt.question?.echoPauseMs ?: r.afterPauseMs, mine) { cue(index + 1, mine) }
            } else {
                after(r.repeatPauseMs, mine) { answer(index, mine, again = true) }
            }
        }
        _answered.value = true
        sayItalian(text, prompt.question?.answerVoice, r.rate, "h$mine-$index-$again", next)
    }

    /** In the recorded voice when there is one, else in the phone's. */
    private fun sayItalian(text: String, second: Boolean?, rate: Float, id: String, onDone: () -> Unit) {
        val files = shared.packFiles(text, second)
        if (files != null) {
            player.play(files, speed = (rate / 0.9f).coerceIn(0.6f, 1.4f), onDone = onDone)
        } else if (italianMissing) {
            onDone()
        } else {
            say(text, italian, rate, id, onDone)
        }
    }

    private fun after(delayMs: Long, mine: Int, block: () -> Unit) {
        handler.postDelayed({ if (mine == generation) block() }, delayMs)
    }

    private fun say(text: String, locale: Locale, rate: Float, id: String, onDone: () -> Unit) {
        whenSpoken = id to onDone
        tts.setLanguage(locale)
        tts.setSpeechRate(rate)
        // A phrase the engine refuses must not end the round.
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.ERROR) spoken(id)
        // Nor may an engine that was closed halfway and never says that it has finished.
        handler.postDelayed({ spoken(id) }, STALL_MS + (text.length * STALL_MS_PER_LETTER / rate.coerceAtLeast(0.3f)).toLong())
    }

    /** Called on the engine's own thread; the round goes on on the main thread. */
    private fun spoken(utteranceId: String?) {
        handler.post {
            val waiting = whenSpoken ?: return@post
            if (waiting.first != utteranceId) return@post
            whenSpoken = null
            waiting.second()
        }
    }

    private fun halt() {
        generation++
        whenSpoken = null
        handler.removeCallbacksAndMessages(null)
        player.stop()
        runCatching { tts.stop() }
    }

    /** On to the next prompt; after the last one the round is over. */
    fun skip() {
        if (round == null || _finished.value) return
        halt()
        _playing.value = true
        cue(_current.value + 1, generation)
    }

    /** Stops at once; [current] keeps its value for resuming. */
    fun stop() {
        halt()
        _playing.value = false
    }

    /** Back to the start, for a new round. */
    fun reset() {
        stop()
        _current.value = -1
        _finished.value = false
    }

    fun shutdown() {
        stop()
        runCatching { tts.shutdown() }
    }

    private companion object {
        /** Far longer than any voice needs for a phrase: only a silent engine takes this long. */
        const val STALL_MS = 8_000L
        const val STALL_MS_PER_LETTER = 200L
    }
}
