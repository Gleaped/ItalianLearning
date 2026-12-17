package com.gleaped.italianlearning.content

import com.gleaped.italianlearning.domain.speech.AudioKey

/**
 * Speaking items (say it, shadow, answer aloud, say the word) alternate through each unit
 * between the woman's voice and the man's voice, so the learner imitates both about equally.
 * tools/audio/render_pack.py applies the same rule, so each item's audio is rendered in its voice.
 */
object SpeakingVoices {
    val TYPES = setOf("speak_repeat", "shadow", "speak_respond", "minimal_pair_say")

    /** 0 or 1: whether a unit's first speaking item is the woman's or the man's, so the course comes out about even. */
    fun start(unitId: String): Int = AudioKey.key(unitId, "speak").first().digitToInt(16) % 2

    fun assign(e: Exercise, man: Boolean): Exercise = when (e) {
        is SpeakRepeat -> e.copy(manVoice = man)
        is Shadow -> e.copy(manVoice = man)
        is SpeakRespond -> e.copy(manVoice = man)
        is MinimalPairSay -> e.copy(manVoice = man)
        else -> e
    }
}
