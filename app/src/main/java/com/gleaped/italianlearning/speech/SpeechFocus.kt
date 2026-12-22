package com.gleaped.italianlearning.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/**
 * Asks other apps to go quiet while a hands-free talk runs, and says when something more important,
 * such as a phone call, takes the sound back.
 */
class SpeechFocus(context: Context, private val onLost: () -> Unit) {
    private val manager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setOnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) onLost()
        }
        .build()

    fun take() {
        runCatching { manager?.requestAudioFocus(request) }
    }

    fun release() {
        runCatching { manager?.abandonAudioFocusRequest(request) }
    }
}
