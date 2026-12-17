package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.GrammarNote
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.domain.practice.ListeningStrategy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListeningStrategyTest {
    private val text = "Ciao Marco, sono Anna. Stasera vado al cinema con Giulia. Il film comincia alle nove. " +
        "Il biglietto costa otto euro. Dopo il film mangiamo una pizza."

    private fun q(audio: String = text) = ListenChoose(audioText = audio, question = "?", options = listOf("a", "b"), answer = 0)

    @Test
    fun groupsQuestionsOnOneRecording() {
        val list = listOf(GrammarNote(title = "t", body = "b"), q(), q(), q(), q("Altro testo."))
        assertEquals(1..3, ListeningStrategy.group(list, 2))
        assertEquals(1..3, ListeningStrategy.group(list, 1))
        assertNull(ListeningStrategy.group(list, 4))
        assertNull(ListeningStrategy.group(list, 0))
    }

    @Test
    fun findsWhereTheAnswerWas() {
        assertEquals(5, ListeningStrategy.sentences(text).size)
        assertEquals(2, ListeningStrategy.answerSentence(text, "Alle nove"))
        assertEquals(3, ListeningStrategy.answerSentence(text, "Otto euro"))
        assertEquals(4, ListeningStrategy.answerSentence(text, "Mangiano una pizza"))
        assertNull(ListeningStrategy.answerSentence(text, "Vanno a Parigi"))
    }
}
