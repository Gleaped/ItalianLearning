package com.gleaped.italianlearning.domain.speech

/**
 * A pair of recorded voices the learner can choose in Settings: one for the main voice, one for
 * the second speaker (partner, examiner). Each cast is rendered by tools/audio/render_pack.py
 * from the descriptions in tools/audio/voices.json and published as its own zip, so the learner
 * downloads only the casts they want. Keep the codes and pack names in step with voices.json
 * (VoiceCastsTest checks it).
 */
data class VoiceCast(
    /** Stored in Settings as the voice style; "" is the standard cast. */
    val id: String,
    val name: String,
    val description: String,
    val main: String,
    val second: String,
    /** The release asset that holds this cast's recordings. */
    val pack: String,
) {
    /** The pack code that speaks [voice] (a main- or second-speaker code) in this cast. */
    fun codeFor(voice: String): String = when (voice) {
        AudioKey.VOICE_MAIN -> main
        AudioKey.VOICE_SECOND -> second
        else -> voice
    }
}

object VoiceCasts {
    /** Every voice records this line, so Settings can play the real voice before the learner picks it. */
    const val SAMPLE = "Ciao! Sono la voce delle tue lezioni di italiano. Ascoltiamo e parliamo insieme, un passo alla volta."

    const val BASE_URL = "https://github.com/Gleaped/ItalianLearning/releases/download/voicepack/"

    val STANDARD = VoiceCast(
        id = "",
        name = "Chiara e Marco",
        description = "Clear, friendly standard Italian, like a good teacher. Also has the extra talkers for sound training.",
        main = AudioKey.VOICE_MAIN,
        second = AudioKey.VOICE_SECOND,
        pack = "voicepack.zip",
    )

    val all: List<VoiceCast> = listOf(
        STANDARD,
        VoiceCast(
            id = "velluto",
            name = "Velluto",
            description = "Warm, low and unhurried: a soft, velvety contralto and a deep, calm bass, like late-night radio.",
            main = "g",
            second = "h",
            pack = "voicepack-velluto.zip",
        ),
        VoiceCast(
            id = "vivace",
            name = "Vivace",
            description = "Young, bright and lively: two Romans in their twenties, quick and expressive, like chatting with friends.",
            main = "i",
            second = "j",
            pack = "voicepack-vivace.zip",
        ),
    )

    fun byId(id: String): VoiceCast = all.firstOrNull { it.id == id } ?: STANDARD
}
