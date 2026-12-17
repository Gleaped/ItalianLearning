package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.coverage.KnownWords
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import org.junit.Assert.assertEquals
import org.junit.Test

class UnknownWordsTest {
    private val known = KnownWords(setOf("il", "gatto", "dorme", "sul"), ranks = mapOf("divano" to 900, "sornione" to 9000), rankLimit = 1500)

    @Test
    fun rangesCoverOnlyUnmetWords() {
        val text = "Il gatto sornione dorme sul divano."
        val ranges = TextCoverage.unknownRanges(text, known)
        assertEquals(listOf("sornione"), ranges.map { text.substring(it) })
    }

    @Test
    fun accentsAndCaseAreIgnoredAndWordsListedOnce() {
        val text = "Perché? Perche il gatto... PERCHÉ!"
        assertEquals(listOf("perche"), TextCoverage.unknownWords(text, known))
        assertEquals(3, TextCoverage.unknownRanges(text, known).size)
    }
}
