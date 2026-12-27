package com.gleaped.italianlearning.domain.srs

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.ErrorCorrection
import com.gleaped.italianlearning.content.Flashcard
import com.gleaped.italianlearning.content.GapFill
import com.gleaped.italianlearning.content.GrammarNote
import com.gleaped.italianlearning.content.ListenTranscribe
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.content.Shadow
import com.gleaped.italianlearning.content.SpeakRepeat
import com.gleaped.italianlearning.content.Transform
import com.gleaped.italianlearning.content.Translate
import com.gleaped.italianlearning.domain.reading.ReadAlong
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.tutor.Reading as WordReading

/** A sentence from a lesson the learner has done; [man] is the voice it is recorded in, null when its words choose. */
data class MetSentence(val text: String, val unitId: String, val from: String, val man: Boolean?)

/** The sentence a card shows this time. [from] names the lesson or text it was met in; null for the card's own. */
data class CardSentence(val text: String, val from: String? = null, val man: Boolean? = null)

/**
 * Sentences the learner has already read, heard or said, to meet a word in again. Seeing a word in one sentence only
 * ties it to that sentence; a second and a third one set it free. All of them are recorded. Pure Kotlin.
 */
class MetSentences(private val all: List<MetSentence>) {
    private val byStart: Map<String, List<MetSentence>> = HashMap<String, MutableList<MetSentence>>().also { map ->
        for (s in all) {
            WORD.findAll(s.text).map { start(it.value) }.toSet().forEach { map.getOrPut(it) { ArrayList() } += s }
        }
    }

    val size: Int get() = all.size

    /**
     * Up to [limit] sentences that hold the word of [front] and no doubt about it, those of [unitId] first; never [own],
     * the one already on the card.
     */
    fun of(front: String, unitId: String, own: String?, limit: Int = PER_WORD, readings: (String) -> List<WordReading>): List<MetSentence> {
        // Of an expression, the longest word finds the sentences.
        val key = WordInSentence.headword(front)
            ?: WORD.findAll(Cards.acceptedRecall(front).firstOrNull().orEmpty().substringBefore('/')).map { it.value }.maxByOrNull { it.length }
            ?: return emptyList()
        val same = byStart[start(key)].orEmpty()
        val known = HashMap<String, List<WordReading>>()
        fun read(word: String) = known.getOrPut(word.lowercase()) { readings(word) }
        return same.asSequence()
            .filter { it.text != own }
            .sortedBy { it.unitId != unitId }
            .filter { WordInSentence.gap(it.text, front, sure = true, readings = ::read) != null }
            // One from each lesson: three lines of the same drill are one meeting.
            .distinctBy { it.from }
            .take(limit)
            .toList()
    }

    companion object {
        /** Sentences kept for one word: the card's own and these take turns. */
        const val PER_WORD = 3
        private const val MIN_WORDS = 4
        private const val MAX_WORDS = 16
        /** Dashes, slashes, half quotations, names to fill in and who says a line in a forum. */
        private const val NOT_PLAIN = "\n—–/«»“”{}[]()→_"
        private val SPEAKER = Regex("^\\S{1,20}:")
        private val WORD = Regex("\\p{L}+")

        private fun start(word: String) = word.lowercase().take(2)

        /** The sentences of the finished lessons in [completed]. */
        fun collect(units: Collection<CourseUnit>, completed: Set<String>): MetSentences {
            val out = LinkedHashMap<String, MetSentence>()
            for (unit in units) {
                val done = unit.lessons.filter { it.id in completed }
                for (lesson in done) {
                    for (e in lesson.exercises) {
                        for ((text, title, man) in lines(e, lesson.title)) {
                            if (fits(text)) out.putIfAbsent(text, MetSentence(text, unit.id, title, man))
                        }
                    }
                }
            }
            return MetSentences(out.values.toList())
        }

        private fun lines(e: Exercise, lesson: String): List<Triple<String, String, Boolean?>> = when (e) {
            is Reading -> if (!ReadAlong.canBeRead(e.passage)) emptyList() else {
                val man = AudioKey.autoVoice(e.passage) == AudioKey.VOICE_SECOND
                ReadAlong.sentences(e.passage).map { Triple(it, e.title.ifBlank { lesson }, man) }
            }
            is ListenTranscribe -> listOf(Triple(e.audioText, lesson, null))
            is SpeakRepeat -> listOf(Triple(e.text, lesson, e.manVoice))
            is Shadow -> listOf(Triple(e.text, lesson, e.manVoice))
            is Flashcard -> listOfNotNull(e.example?.let { Triple(it, lesson, null) })
            is GrammarNote -> e.examples.mapNotNull { SpeakableText.example(it.it) }.map { Triple(it, lesson, null) }
            // What "Listen and say it" reads after a right answer.
            is GapFill -> said(e.answers.firstOrNull()?.let { SpeakableText.gapPart(e.sentence, e.sentence.replace("___", it)) }, lesson)
            is Translate -> if (e.fromItalian) emptyList() else said(e.answers.firstOrNull(), lesson)
            is Transform -> said(e.answers.firstOrNull(), lesson)
            is ErrorCorrection -> said(e.answers.firstOrNull(), lesson)
            else -> emptyList()
        }

        private fun said(text: String?, lesson: String) = listOfNotNull(text?.let { Triple(SpeakableText.forCard(it), lesson, null) })

        /** One whole sentence of a handy length: no heading, no half of a dialogue. */
        private fun fits(text: String): Boolean {
            val words = text.trim().split(' ').size
            return words in MIN_WORDS..MAX_WORDS && text.none { it in NOT_PLAIN } && !SPEAKER.containsMatchIn(text) &&
                text.first().isUpperCase() && text.last() in ".!?"
        }

        /** Which sentence a card shows after [repetitions] right answers: its own first, then those met, by turns. */
        fun turn(own: String?, met: List<MetSentence>, repetitions: Int): CardSentence? {
            val all = listOfNotNull(own?.takeIf { it.isNotBlank() }?.let { CardSentence(it) }) + met.map { CardSentence(it.text, it.from, it.man) }
            return if (all.isEmpty()) null else all[repetitions.coerceAtLeast(0) % all.size]
        }
    }
}
