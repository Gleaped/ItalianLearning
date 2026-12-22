package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.layout.ColumnWidths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColumnWidthsTest {
    @Test fun noColumnIsNarrowerThanItsLongestWord() {
        val words = listOf(40f, 90f, 60f)
        val widths = ColumnWidths.of(words, listOf(40f, 200f, 60f), 300f)
        widths.zip(words).forEach { (w, min) -> assertTrue(w >= min) }
        assertEquals(300f, widths.sum(), 0.01f)
        // The one with text that would wrap gets the room.
        assertEquals(200f, widths[1], 0.01f)
    }

    @Test fun tooManyLongWordsScroll() {
        assertEquals(listOf(200f, 200f), ColumnWidths.of(listOf(200f, 200f), listOf(200f, 200f), 300f))
    }
}
