package com.gleaped.italianlearning.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/**
 * Asks other apps to go quiet while the app speaks, and says when something more important,
 * such as a phone call, takes the sound back. With [duck] they only turn down, which is enough for one line.
 */
class SpeechFocus(context: Context, duck: Boolean = false, private val onLost: () -> Unit) {
    private val manager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val request = AudioFocusRequest.Builder(
        if (duck) AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK else AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
    )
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
