package com.gleaped.italianlearning.domain.speech

/**
 * One recorded voice the learner can choose in Settings. Women's voices speak the main lines,
 * men's voices the second speaker (partner, examiner), and the learner picks one of each.
 * Rendered by tools/audio/render_pack.py from tools/audio/voices.json; keep the codes and packs
 * in step with it (RecordedVoicesTest checks it).
 */
data class RecordedVoice(
    /** The voice's code in the pack (part of each file's key, see [AudioKey]). */
    val code: String,
    val name: String,
    val description: String,
    /** The release asset that holds this voice's recordings. */
    val pack: String,
)

/** The learner's choice: [main] speaks the main lines, [second] the other speaker. */
data class VoiceChoiceCodes(val main: String, val second: String) {
    /** The pack code that speaks [voice] (a main- or second-speaker code); talkers stay as they are. */
    fun codeFor(voice: String): String = when (voice) {
        AudioKey.VOICE_MAIN -> main
        AudioKey.VOICE_SECOND -> second
        else -> voice
    }
}

object RecordedVoices {
    /** Every voice records this line, so Settings can play the real voice before the learner picks it. */
    const val SAMPLE = "Ciao! Sono la voce delle tue lezioni di italiano. Ascoltiamo e parliamo insieme, un passo alla volta."

    const val BASE_URL = "https://github.com/Gleaped/ItalianLearning/releases/download/voicepack/"

    /** Holds the default woman and man and the sound-training talkers. */
    const val DEFAULT_PACK = "voicepack.zip"

    val women: List<RecordedVoice> = listOf(
        RecordedVoice(AudioKey.VOICE_MAIN, "Chiara", "Calm, natural standard Italian, like an audiobook narrator. Comes with the sound-training voices.", DEFAULT_PACK),
        RecordedVoice("g", "Velluto", "Low and velvety, slow and soothing, like late-night radio.", "voicepack-g.zip"),
        RecordedVoice("i", "Vivace", "Young, warm and lively, like a radio presenter chatting with a friend.", "voicepack-i.zip"),
    )

    val men: List<RecordedVoice> = listOf(
        RecordedVoice(AudioKey.VOICE_SECOND, "Marco", "Clear, friendly standard Italian at a calm pace. Comes with the sound-training voices.", DEFAULT_PACK),
        RecordedVoice("h", "Velluto", "Deep and rich, calm and unhurried.", "voicepack-h.zip"),
        RecordedVoice("j", "Vivace", "Young, upbeat and expressive, like chatting with a friend.", "voicepack-j.zip"),
    )

    val all: List<RecordedVoice> = women + men

    val DEFAULT = VoiceChoiceCodes(AudioKey.VOICE_MAIN, AudioKey.VOICE_SECOND)

    /**
     * Reads the stored voice style: "main,second" codes, or the names used before the voices
     * could be chosen separately ("" standard, "velluto", "vivace"). Unknown codes fall back to the default.
     */
    fun parse(style: String): VoiceChoiceCodes {
        val legacy = when (style) {
            "velluto" -> VoiceChoiceCodes("g", "h")
            "vivace" -> VoiceChoiceCodes("i", "j")
            else -> null
        }
        if (legacy != null) return legacy
        val parts = style.split(',')
        val main = parts.getOrNull(0)?.takeIf { c -> women.any { it.code == c } } ?: DEFAULT.main
        val second = parts.getOrNull(1)?.takeIf { c -> men.any { it.code == c } } ?: DEFAULT.second
        return VoiceChoiceCodes(main, second)
    }

    /** The stored form of [choice]; the default is stored as "". */
    fun format(choice: VoiceChoiceCodes): String = if (choice == DEFAULT) "" else "${choice.main},${choice.second}"
}
