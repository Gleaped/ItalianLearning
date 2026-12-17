package com.gleaped.italianlearning.domain.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SentenceAtTest {
    private val text = "Ieri sono andato al mare. Faceva caldo! Poi, verso sera, siamo tornati a casa?"

    @Test
    fun findsTheSentenceAroundTheWord() {
        assertEquals("Ieri sono andato al mare.", WordNormalizer.sentenceAt(text, text.indexOf("andato")))
        assertEquals("Poi, verso sera, siamo tornati a casa?", WordNormalizer.sentenceAt(text, text.indexOf("tornati")))
    }

    @Test
    fun linesAreSentencesAndDialogueDashesGo() {
        val dialogue = "— Dove vai stasera?\n— Vado da Marco con gli amici"
        assertEquals("Vado da Marco con gli amici", WordNormalizer.sentenceAt(dialogue, dialogue.indexOf("Marco")))
        assertEquals("Dove vai stasera?", WordNormalizer.sentenceAt(dialogue, dialogue.indexOf("vai")))
    }

    @Test
    fun skipsSingleWordsAndOverlongSentences() {
        assertNull(WordNormalizer.sentenceAt("Faceva caldo!", 2))
        assertNull(WordNormalizer.sentenceAt("cane", 1))
        val long = (1..60).joinToString(" ") { "parola" } + "."
        assertNull(WordNormalizer.sentenceAt(long, 5))
    }
}
