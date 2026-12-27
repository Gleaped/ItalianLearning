package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.writing.MissingWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingWordsTest {
    private fun row(lemma: String, gloss: String, rank: Int?) = LemmaRow(lemma.hashCode().toLong(), lemma, "noun", null, gloss, null, null, null, rank, null, "")

    private val english = mapOf(
        "screwdriver" to listOf(row("cacciavite", "screwdriver", 9000), row("giravite", "screwdriver", 40000)),
        "to lend" to listOf(row("prestare", "to lend", 2000)),
        "keys" to listOf(row("chiave", "key", 900), row("portachiavi", "key ring", 9000)),
        "tomcat" to listOf(row("gatto", "a male cat, see tomcat flap", 500)),
    )
    private val unknown = setOf("screwdriver", "keys", "tomcat", "bho")

    private fun find(text: String) = MissingWords.find(text, { it in unknown }, { english[it].orEmpty() })

    @Test
    fun anEnglishWordIsAnsweredWithTheItalian() {
        assertEquals(listOf("screwdriver" to listOf("cacciavite")), find("Ho comprato un screwdriver ieri.").map { m -> m.english to m.italian.map { it.lemma } })
        // The singular stands for the plural, and a mention inside a longer meaning is no answer.
        assertEquals(listOf("chiave"), find("Ho perso le keys e un tomcat.").flatMap { it.italian }.map { it.lemma })
    }

    @Test
    fun bracketsAreAlwaysLookedUpAndNamesNever() {
        assertEquals(listOf("lend"), find("Devo [to lend] la macchina.").map { it.english })
        assertTrue(find("Il signor Screwdriver dice bho.").isEmpty())
        assertTrue(find("").isEmpty())
    }
}
