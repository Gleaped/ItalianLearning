package com.gleaped.italianlearning.speech

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** One prompt of a hands-free round: the English cue, then the Italian answer. */
data class SpokenPrompt(val english: String, val italian: String)

enum class HandsFreeStatus { STARTING, READY, NO_ITALIAN, UNAVAILABLE }

/**
 * Its own TextToSpeech for the hands-free round, so a whole round can be queued at once,
 * English cues and Italian answers alternating with silences to answer in. Once queued it
 * needs no further calls from the screen, and [current] follows what is being said.
 */
class HandsFreeVoice(context: Context) {
    private val _status = MutableStateFlow(HandsFreeStatus.STARTING)
    val status: StateFlow<HandsFreeStatus> = _status.asStateFlow()

    /** Index of the prompt being spoken, or -1 before the first and after [stop]. */
    private val _current = MutableStateFlow(-1)
    val current: StateFlow<Int> = _current.asStateFlow()

    /** True once the last prompt of the queued round has finished. */
    private val _finished = MutableStateFlow(false)
    val finished: StateFlow<Boolean> = _finished.asStateFlow()

    /** True when no English voice is installed: cues are then shown on screen only. */
    var englishMissing = false
        private set

    private val italian = Locale.forLanguageTag("it-IT")
    private var english: Locale? = null
    private var lastIndex = -1

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { result -> onInit(result) }

    private fun onInit(result: Int) {
        if (result != TextToSpeech.SUCCESS) {
            _status.value = HandsFreeStatus.UNAVAILABLE
            return
        }
        if (tts.isLanguageAvailable(italian) < TextToSpeech.LANG_AVAILABLE) {
            _status.value = HandsFreeStatus.NO_ITALIAN
            return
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
            override fun onStart(utteranceId: String?) {
                val id = utteranceId ?: return
                id.substringAfter('s').substringBefore('-').toIntOrNull()?.let { _current.value = it }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == "s$lastIndex-end") _finished.value = true
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = Unit
        })
        _status.value = HandsFreeStatus.READY
    }

    /** Queues [prompts] from [from] on; anything already playing is replaced. */
    fun play(prompts: List<SpokenPrompt>, from: Int, rate: Float, answerPauseMs: Long, repeatPauseMs: Long, afterPauseMs: Long) {
        if (_status.value != HandsFreeStatus.READY || from !in prompts.indices) return
        _finished.value = false
        lastIndex = prompts.lastIndex
        tts.setSpeechRate(rate)
        var first = true
        fun mode(): Int = (if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD).also { first = false }
        for (i in from..prompts.lastIndex) {
            val p = prompts[i]
            val en = english
            if (en != null) {
                tts.setLanguage(en)
                tts.speak(p.english, mode(), null, "s$i-cue")
                tts.playSilentUtterance(answerPauseMs, mode(), "s$i-wait")
            } else {
                // No English voice: the cue is on screen, so leave a little longer to read it.
                tts.playSilentUtterance(answerPauseMs + 1_500, mode(), "s$i-wait")
            }
            tts.setLanguage(italian)
            tts.speak(p.italian, mode(), null, "s$i-answer")
            tts.playSilentUtterance(repeatPauseMs, mode(), "s$i-gap")
            tts.speak(p.italian, mode(), null, "s$i-again")
            tts.playSilentUtterance(afterPauseMs, mode(), "s$i-end")
        }
    }

    fun stop() {
        tts.stop()
    }

    fun shutdown() {
        runCatching { tts.stop() }
        runCatching { tts.shutdown() }
    }
}
