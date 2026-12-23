package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.writing.NoteKind
import com.gleaped.italianlearning.domain.writing.WritingChecker
import org.junit.Assert.assertTrue
import org.junit.Test

class WritingRulesTest {
    private fun messages(text: String) = WritingChecker.check(text, null, readings = null).notes.map { it.message }

    @Test
    fun catchesCommonEnglishSpeakerErrors() {
        assertTrue(messages("Domani vado in Roma con mia sorella.").any { it.contains("Cities take") })
        assertTrue(messages("Ieri ho andato al mercato.").any { it.contains("essere") })
        assertTrue(messages("Ho incontrato i amici di Marco.").any { it.contains("gli") })
        assertTrue(messages("Mi piace i film italiani.").any { it.contains("piacciono") })
        assertTrue(messages("Ci sono molti libri e il persone.").any { it.contains("plural article") })
    }

    @Test
    fun leavesCorrectSentencesAlone() {
        val ok = messages("Domani vado a Roma. Ieri sono andato al mercato. Ho incontrato gli amici di Marco.")
        assertTrue(ok.none { it.contains("Cities take") || it.contains("essere") || it.contains("“gli”") })
        assertTrue(messages("Sono 5 anni che vivo qui.").none { it.contains("Age") })
    }

    @Test
    fun wordsForFriendsAreNamedInAFormalLetter() {
        val notes = WritingChecker.check("Gentile dottoressa Bassi, Le scrivo perché c'è un casino con la fattura. Cordiali saluti", null, null).notes
        assertTrue(notes.any { it.kind == NoteKind.REGISTER && it.quote == "casino" })
        assertTrue(WritingChecker.check("Ciao Marta, che casino ieri!", null, null).notes.none { it.kind == NoteKind.REGISTER })
    }
}
