package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.writing.NoteKind
import com.gleaped.italianlearning.domain.writing.WritingFocus
import com.gleaped.italianlearning.domain.writing.WritingNote
import org.junit.Assert.assertEquals
import org.junit.Test

class WritingFocusTest {
    @Test
    fun usageComesFirstAndOnlyThreeAreShown() {
        val notes = listOf(
            WritingNote(NoteKind.STYLE, "Few linking words."),
            WritingNote(NoteKind.SPELLING, "Not in the dictionary.", "cassa"),
            WritingNote(NoteKind.REGISTER, "Mixed tu and Lei."),
            WritingNote(NoteKind.PATTERN, "Cities take a.", "vivo in Roma"),
            WritingNote(NoteKind.PATTERN, "Plural article.", "il ragazzi"),
        )
        val f = WritingFocus.focus(notes)
        assertEquals(listOf(NoteKind.PATTERN, NoteKind.PATTERN, NoteKind.SPELLING), f.first.map { it.kind })
        assertEquals(listOf(NoteKind.REGISTER, NoteKind.STYLE), f.rest.map { it.kind })
    }

    @Test
    fun sameMessageForSeveralWordsBecomesOneNote() {
        val notes = listOf(
            WritingNote(NoteKind.SPELLING, "Not in the dictionary.", "cassa"),
            WritingNote(NoteKind.SPELLING, "Not in the dictionary.", "libbro"),
            WritingNote(NoteKind.SPELLING, "Check the accent: “più”?", "piu"),
        )
        val f = WritingFocus.focus(notes)
        assertEquals(2, f.first.size)
        assertEquals("cassa”, “libbro", f.first[0].quote)
        assertEquals(0, f.rest.size)
    }
}
