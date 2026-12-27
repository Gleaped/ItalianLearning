package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.coverage.KnownWords
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.reading.OutsideText
import com.gleaped.italianlearning.domain.reading.OutsideTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutsideTextTest {
    @Test
    fun subtitlesBecomeDialogue() {
        val srt = "\uFEFF1\r\n00:00:01,000 --> 00:00:03,200\r\n<i>Ma dove vai</i>\r\na quest'ora?\r\n\r\n2\r\n00:00:03,500 --> 00:00:05,000\r\n- A casa.\r\n- 7\r\n\r\n3\r\n00:00:06,000 --> 00:00:07,000\r\n{\\an8}Da solo?\r\n"
        assertEquals("Ma dove vai a quest'ora?\n- A casa.\n- 7\nDa solo?", OutsideTexts.clean(srt))
        assertEquals("Ciao a tutti.", OutsideTexts.clean("WEBVTT\n\n00:01.000 --> 00:02.000\nCiao\n\n00:02.000 --> 00:03.000\na tutti."))
    }

    @Test
    fun brokenLinesAreJoinedAndVersesAreNot() {
        assertEquals(
            "Il treno per Bologna è in ritardo di venti minuti per un guasto.\n\nCi scusiamo.",
            OutsideTexts.clean("Il treno per Bologna è in ritardo di venti minuti\nper un guasto.\n\n\n\nCi scusiamo.\n"),
        )
        assertEquals("Volare, oh oh\ncantare", OutsideTexts.clean("Volare, oh oh\ncantare"))
    }

    @Test
    fun aBrowserSharesAnAddress() {
        val page = OutsideTexts.shared("Sciopero dei treni https://www.example.it/a/1.", null)
        assertEquals("https://www.example.it/a/1", page.address)
        assertEquals("Sciopero dei treni", page.title)
        assertEquals("", page.text)
        assertEquals("", OutsideTexts.shared("https://www.example.it/", null).title)
        val quoted = OutsideTexts.shared("«Domani si fermano i treni in tutta Italia, dalle nove di sera fino a mezzanotte e oltre.» https://www.example.it/a", "Sciopero")
        assertTrue(quoted.text.startsWith("«Domani"))
        assertEquals("Sciopero", quoted.title)
        assertNull(OutsideTexts.shared("Ci vediamo domani?", null).address)
    }

    @Test
    fun aPageIsReadWithoutItsMenus() {
        val p = "Il Comune ha deciso di chiudere la strada per tre giorni, perch&eacute; l&#39;asfalto &egrave; da rifare."
        val html = "<html><head><title>Sito</title><script>var p='<p>uno due tre quattro cinque sei sette</p>'</script></head><body><nav><p>Home, sport, cultura, meteo, contatti, abbonati, accedi</p></nav>" +
            "<article><h1>Strada <b>chiusa</b></h1><p>$p</p><p>Foto</p><h2>Le reazioni</h2><p>$p Molti abitanti non sono contenti.</p><p>$p E qualcuno protesta davanti al municipio, da ieri mattina.</p><h3>Leggi anche</h3></article><p>Tutti i diritti riservati a chi scrive questo giornale.</p></body></html>"
        val read = OutsideTexts.fromPage(html)!!
        assertEquals("Strada chiusa", read.title)
        assertTrue(read.text.startsWith("Il Comune ha deciso di chiudere la strada per tre giorni, perché l'asfalto è da rifare."))
        assertTrue("Le reazioni" in read.text && "Leggi anche" !in read.text && "Foto" !in read.text && "Home" !in read.text && "diritti" !in read.text)
        assertNull(OutsideTexts.fromPage("<html><body><p>Accetta i cookie</p></body></html>"))
    }

    @Test
    fun pagesKeepEveryWordAndAreShort() {
        val paragraph = "Questa è una frase di prova con dieci parole in tutto. ".repeat(4).trim()
        for (text in listOf(List(30) { paragraph }.joinToString("\n\n"), "Una frase breve. ".repeat(400).trim(), "Ciao.")) {
            val pages = OutsideTexts.pages(text)
            assertEquals(TextCoverage.tokens(text), pages.flatMap(TextCoverage::tokens))
            assertTrue(pages.all { TextCoverage.tokens(it).size <= OutsideTexts.PAGE_WORDS * 3 / 2 })
            assertTrue(pages.dropLast(1).all { TextCoverage.tokens(it).size >= OutsideTexts.PAGE_WORDS / 2 })
        }
        assertEquals(emptyList<String>(), OutsideTexts.pages("  \n "))
    }

    @Test
    fun namesAreNotNewWords() {
        val text = "Ieri Marco è andato a Perugia. Il sindaco di Perugia ha parlato con Marco. Sindaco e assessore ridevano."
        assertEquals(setOf("marco", "perugia"), OutsideTexts.names(text))
    }

    @Test
    fun wordsWorthKnowingComeByUse() {
        val ranks = mapOf("sciopero" to 4000, "treno" to 500, "disagio" to 5000, "corsa" to 1200, "capolinea" to 9000)
        val known = KnownWords(setOf("lo", "dei", "treni", "il", "un", "e", "crea", "al", "la", "fino"), ranks, 1000)
        val text = "Lo sciopero dei treni crea un disagio. Il treno e la corsa fino al capolinea. Lo sciopero crea xyzzy."
        assertEquals(listOf("sciopero", "corsa", "disagio", "capolinea"), OutsideTexts.worthKnowing(text, known))
        assertEquals("Il treno e la corsa fino al capolinea.", OutsideTexts.sentenceWith("corsa", text))
    }

    @Test
    fun textsAreStored() {
        val t = OutsideText("1", "Titolo", "Testo «con» \"tutto\"\n\ndentro", "https://a.it", 5, 2)
        assertEquals(listOf(t), OutsideTexts.parse(OutsideTexts.serialize(listOf(t))))
        assertEquals(emptyList<OutsideText>(), OutsideTexts.parse("{broken"))
        assertEquals("Il treno per Bologna è in ritardo di venti minuti per un…", OutsideTexts.titleOf("Il treno per Bologna è in ritardo di venti minuti per un guasto sulla linea"))
    }
}
