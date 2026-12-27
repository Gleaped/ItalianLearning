package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.reading.Bulletin
import com.gleaped.italianlearning.domain.reading.News
import com.gleaped.italianlearning.domain.reading.NewsStory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NewsTest {
    /** Built like a page of the programme, with words of our own. */
    private val page = """
        <html><head><meta property="article:published_time" content="2026-12-18T12:00:00.000Z"><title>Notizie in lingua facile</title>
        <script>var a = {"url":"https:\/\/audio.example.net\/ww\/42.mp3?ts=1&fname=x.mp3"}</script></head><body>
        <nav><h3>Menu di tutto il sito</h3><p>Una lunga riga che nessuno vuole leggere qui dentro mai, davvero mai e poi mai, perché è solo il menu del sito.</p></nav>
        <h1>Notizie in lingua facile</h1><p>18 dicembre 2026, una puntata di circa due minuti</p><button>Ascolta</button>
        <h2>Ticino</h2><h3><a href="#">Riapre il ponte sul fiume</a></h3>
        <p>Il ponte di Valdoro era chiuso da <b>tre</b> mesi.</p><div>Da oggi le auto possono passare di nuovo.<br>Prima bisognava fare un giro molto lungo.</div>
        <ul><li>I lavori sono costati due milioni.</li></ul>
        <h2>Estero</h2><h3>Una multa per un&#39;azienda</h3>
        <p>Un&rsquo;azienda straniera deve pagare una multa.</p><p>Non ha detto ai clienti la verità sui prezzi dei suoi prodotti.</p><p>L&#8217;azienda non è d&#39;accordo e farà ricorso.</p>
        <h2>Correlati</h2><h3>Un'altra puntata</h3><p>Queste parole non appartengono al notiziario di oggi e quindi non devono comparire da nessuna parte, neppure in fondo.</p>
        </body></html>
    """

    @Test
    fun readsTheBulletinAndNothingElse() {
        val b = News.bulletin("42", page)!!
        assertEquals("2026-12-18", b.day)
        assertEquals(listOf("Riapre il ponte sul fiume", "Una multa per un'azienda"), b.stories.map { it.title })
        assertEquals(
            "Il ponte di Valdoro era chiuso da tre mesi.\nDa oggi le auto possono passare di nuovo.\nPrima bisognava fare un giro molto lungo.\nI lavori sono costati due milioni.",
            b.stories[0].text,
        )
        assertTrue(b.stories[1].text.startsWith("Un’azienda straniera"))
        assertEquals("https://audio.example.net/ww/42.mp3?ts=1&fname=x.mp3", b.audio[0])
        assertEquals("https://audio.example.net/ww/42.mp3", b.audio[1])
        assertTrue(b.audio.last().endsWith("/42.mp3"))
        assertNull(News.bulletin("1", "<html><body><h1>Notizie in lingua facile</h1><p>Pagina non trovata, ci dispiace molto.</p></body></html>"))
        assertEquals(listOf(b), News.parse(News.serialize(listOf(b))))
    }

    @Test
    fun findsTheLatestBulletins() {
        val html = """<a href="/x/Notizie-in-lingua-facile--9.html">a</a> "https:\/\/www.rsi.ch\/x\/Notizie-in-lingua-facile--8.html" <a href="/x/Notizie-in-lingua-facile--9.html">"""
        assertEquals(listOf("9", "8"), News.bulletins(html))
    }

    @Test
    fun findsTheHourlyNews() {
        val list = """<a href="/n/notiziario/Notiziario--77.html">23:00</a><a href="/n/Notizie-in-lingua-facile--5.html">x</a><a href="/n/notiziario/Notiziario--76.html">22:00</a>"""
        assertEquals(listOf("77", "76"), News.newscasts(list))
        val cast = News.newscast("77", """<meta property="article:published_time" content="2026-12-22T21:00:00.000Z"> https://a.example/ww/76.mp3 https://a.example/ww/77.mp3?x=1""")
        assertEquals("https://a.example/ww/77.mp3?x=1", cast.audio.first())
        assertEquals(java.time.Instant.parse("2026-12-22T21:00:00Z").toEpochMilli(), cast.millis)
        // Without its page the recording may still be where the others are.
        assertTrue(News.newscast("77", "").let { it.millis == null && it.audio.single().endsWith("77.mp3") })
    }

    @Test
    fun readsHeadlines() {
        val xml = """<?xml version="1.0"?><rss version="2.0"><channel><title>Giornale</title>
            <item><title><![CDATA[Il museo & la città: "si può"]]></title><link>https://example.it/a?x=1&amp;y=2</link>
            <description><![CDATA[<img src="a.jpg"/> Apre domani.]]></description><pubDate>Sat, 26 Dec 2026 03:51:38 +0100</pubDate></item>
            <item><title>L&#8217;altra</title><link>https://example.it/b</link><description>&lt;p&gt;Una riga&lt;/p&gt;</description></item>
            <item><title>Senza strada</title></item></channel></rss>"""
        val h = News.headlines("Giornale", xml)
        assertEquals(listOf("Il museo & la città: \"si può\"", "L’altra"), h.map { it.title })
        assertEquals("https://example.it/a?x=1&y=2", h[0].link)
        assertEquals(listOf("Apre domani.", "Una riga"), h.map { it.about })
        assertEquals(20813L, h[0].day)
        assertNull(h[1].day)
    }

    @Test
    fun trapsAreAboutSomethingElse() {
        fun of(id: String, vararg titles: String) = Bulletin(id, "2026-12-1$id", emptyList(), titles.map { NewsStory(it, "$it, dicono i giornali.") })
        val today = of("3", "Sciopero dei treni domani", "Neve sulle montagne")
        val others = listOf(of("1", "Scioperi anche in Francia", "Un gatto salvato dai pompieri"), of("2", "Vince la squadra di Lugano"), today)
        val choices = News.choices(today, others, Random(1))
        assertEquals(2, choices.count { it.said })
        // The other strike could be meant by what was heard.
        assertEquals(setOf("Un gatto salvato dai pompieri", "Vince la squadra di Lugano"), choices.filter { !it.said }.map { it.title }.toSet())
        assertEquals(emptyList<Any>(), News.choices(today, listOf(today)))
        assertEquals(listOf("3", "2", "1"), News.merged(listOf(today), others).map { it.id })
    }
}
