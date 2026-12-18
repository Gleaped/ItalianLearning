package com.gleaped.italianlearning.domain.speech

import com.gleaped.italianlearning.domain.profile.LearnerName

/**
 * Lines that address the learner by name ("Ciao {name}!") are recorded once, without the name
 * ("Ciao!"), so the recording plays whatever the learner is called. The app speaks the line with
 * the name filled in; [recordedForms] works back to the recorded text.
 *
 * Only a name used as a greeting or a sign-off can be left out. A line where the name carries the
 * meaning ("Mi chiamo {name}.") has no recording, and the phone's voice reads it.
 *
 * Mirrored in tools/audio/render_pack.py (spoken_without_name): keep the two in step.
 */
object NameInAudio {
    private const val PLACEHOLDER = LearnerName.PLACEHOLDER

    /** "Buongiorno, {name}!" → "Buongiorno!", "Allora, {name}, lei…" → "Allora, lei…". */
    private val AFTER_COMMA = Regex(",[ \\t]*\\{name\\}[ \\t]*(?=[,.!?])")

    /** "Ciao {name}!" → "Ciao!", "grazie mille {name}!" → "grazie mille!". */
    private val AFTER_GREETING =
        Regex("\\b(Ciao|ciao|Buongiorno|buongiorno|Buonasera|buonasera|Grazie|grazie|mille|Scusa|scusa)[ \\t]+\\{name\\}(?=[ \\t]*[,.!?])")

    /** A letter's signature: "Un abbraccio, {name}" → "Un abbraccio". */
    private val SIGN_OFF = Regex("(?:,[ \\t]*|[ \\t]*\\n\\s*)\\{name\\}(?:[ \\t]+Smith)?\\s*$")

    /** The recorded text of a line written with {name}, or null when the name can't be left out. */
    fun spoken(template: String): String? {
        if (PLACEHOLDER !in template) return template
        var text = SIGN_OFF.replace(template, "")
        text = AFTER_COMMA.replace(text, "")
        text = AFTER_GREETING.replace(text, "$1")
        return text.takeUnless { PLACEHOLDER in it }
    }

    /**
     * The texts [text] may be recorded as, when it holds the learner's [name]: each way of putting
     * {name} back where the name stands (the name may also be a character's, "Marco"), then left out.
     */
    fun recordedForms(text: String, name: String): List<String> {
        if (name.isBlank()) return emptyList()
        val spots = Regex(Regex.escape(name)).findAll(text)
            .filter { m ->
                val before = text.getOrNull(m.range.first - 1)
                val after = text.getOrNull(m.range.last + 1)
                (before == null || !before.isLetterOrDigit()) && (after == null || !after.isLetterOrDigit())
            }
            .map { it.range }
            .take(MAX_SPOTS)
            .toList()
        if (spots.isEmpty()) return emptyList()
        val forms = LinkedHashSet<String>()
        // Every non-empty choice of places, all of them first.
        for (mask in (1 until (1 shl spots.size)).sortedByDescending { Integer.bitCount(it) }) {
            val template = StringBuilder(text)
            spots.indices.reversed().filter { mask and (1 shl it) != 0 }.forEach { i ->
                template.replace(spots[i].first, spots[i].last + 1, PLACEHOLDER)
            }
            spoken(template.toString())?.let { forms += it }
        }
        return forms.toList()
    }

    private const val MAX_SPOTS = 4
}
