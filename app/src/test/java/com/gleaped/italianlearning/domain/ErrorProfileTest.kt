package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.feedback.ErrorClassifier
import com.gleaped.italianlearning.domain.feedback.ErrorEntry
import com.gleaped.italianlearning.domain.feedback.ErrorKind
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorProfileTest {
    private fun kind(given: String, expected: String) = ErrorClassifier.classify(given, expected)

    @Test
    fun articles() {
        assertEquals(ErrorKind.ARTICLE, kind("il studente", "lo studente"))
        assertEquals(ErrorKind.ARTICLE, kind("Ho comprato la libro", "Ho comprato il libro"))
        assertEquals(ErrorKind.ARTICLE, kind("Mi piace musica", "Mi piace la musica"))
    }

    @Test
    fun prepositions() {
        assertEquals(ErrorKind.PREPOSITION, kind("Vado a Italia", "Vado in Italia"))
        assertEquals(ErrorKind.PREPOSITION, kind("il libro di il professore", "il libro del professore"))
        assertEquals(ErrorKind.PREPOSITION, kind("Sono nel Roma", "Sono a Roma"))
    }

    @Test
    fun endings() {
        assertEquals(ErrorKind.ENDING, kind("Noi parliamo", "Noi parlano"))
        assertEquals(ErrorKind.ENDING, kind("le case rosso", "le case rosse"))
        assertEquals(ErrorKind.ENDING, kind("Maria è andato", "Maria è andata"))
    }

    @Test
    fun otherKinds() {
        assertEquals(ErrorKind.WORD_ORDER, kind("Ho sempre lo fatto", "Lo ho sempre fatto"))
        assertEquals(ErrorKind.SPELLING, kind("la machina", "la macchina"))
        assertEquals(ErrorKind.SPELLING, kind("io parto", "io parlo"))
        assertEquals(ErrorKind.MISSING, kind("Domani vado", "Domani non vado"))
        assertEquals(ErrorKind.WORD_CHOICE, kind("cane", "gatto"))
        assertNull(kind("completamente diverso davvero tutto qui", "nulla a che vedere con la risposta giusta"))
        assertNull(kind("ciao", "ciao"))
    }

    @Test
    fun logRoundTripAndProfile() {
        val today = 1000L
        var log = emptyList<ErrorEntry>()
        repeat(4) { log = ErrorLog.append(log, ErrorEntry(ErrorKind.ARTICLE, "a1-l1", it, today)) }
        log = ErrorLog.append(log, ErrorEntry(ErrorKind.ENDING, "a1-l2", 0, today - 1))
        log = ErrorLog.append(log, ErrorEntry(ErrorKind.ENDING, "old", 0, today - 90))
        assertEquals(log, ErrorLog.parse(ErrorLog.serialize(log)))
        val profile = ErrorLog.profile(log, today)
        assertEquals(ErrorKind.ARTICLE, profile.first().kind)
        assertEquals(80, profile.first().percent)
        assertEquals(listOf("a1-l1" to 3, "a1-l1" to 2), ErrorLog.drill(log, ErrorKind.ARTICLE, size = 2))
        assertTrue(ErrorLog.profile(log.take(2), today).isEmpty())
    }

    @Test
    fun logIsCapped() {
        var log = emptyList<ErrorEntry>()
        repeat(ErrorLog.CAP + 20) { log = ErrorLog.append(log, ErrorEntry(ErrorKind.SPELLING, "l", it, 1)) }
        assertEquals(ErrorLog.CAP, log.size)
        assertEquals(ErrorLog.CAP + 19, log.last().exerciseIndex)
    }
}
