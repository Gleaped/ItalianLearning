package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.progress.CanDo
import org.junit.Assert.assertEquals
import org.junit.Test

class CanDoTest {
    @Test
    fun objectivesBecomeStatements() {
        assertEquals(
            "You can greet people, say and spell your name, and say where you are from.",
            CanDo.statement("By the end you can greet people, say and spell your name, and say where you are from."),
        )
        assertEquals(
            "You can tell the same event three ways.",
            CanDo.statement("By the end of this review you can tell the same event three ways. More text here."),
        )
        assertEquals("Sai argomentare a lungo.", CanDo.statement("Alla fine del percorso sai argomentare a lungo."))
        assertEquals("Usi formule pronte", CanDo.statement("Alla fine dell'unità usi formule pronte").orEmpty().dropLast(1))
        assertEquals(null, CanDo.statement("  "))
    }
}
