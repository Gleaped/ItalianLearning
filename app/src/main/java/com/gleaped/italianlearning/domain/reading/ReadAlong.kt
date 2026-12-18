package com.gleaped.italianlearning.domain.reading

/**
 * Reading while listening: a passage is heard one sentence at a time while the learner follows
 * the text, which helps word recognition and the link between spelling and sound.
 *
 * Sentences split exactly as the voice pack does (tools/audio/render_pack.py), so each one
 * finds its own recording.
 */
object ReadAlong {
    private val SENTENCE_END = Regex("(?<=[.!?…])\\s+")

    fun sentences(passage: String): List<String> =
        passage.trim().split(SENTENCE_END).map { it.trim() }.filter { it.isNotEmpty() }

    /** Where each of [sentences] sits in [passage], for highlighting the one being heard. */
    fun ranges(passage: String): List<IntRange> {
        var from = 0
        return sentences(passage).map { s ->
            val start = passage.indexOf(s, from).takeIf { it >= 0 } ?: from.coerceAtMost(passage.length)
            val end = (start + s.length).coerceAtMost(passage.length)
            from = end
            start until end
        }
    }
}
