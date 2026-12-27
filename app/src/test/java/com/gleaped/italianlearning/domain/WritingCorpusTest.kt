package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.DictionaryLookup
import com.gleaped.italianlearning.domain.dictionary.DictionaryStore
import com.gleaped.italianlearning.domain.dictionary.FormMatch
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.dictionary.Spelling
import com.gleaped.italianlearning.domain.dictionary.SpellingResult
import com.gleaped.italianlearning.domain.writing.NoteKind
import com.gleaped.italianlearning.domain.writing.SpokenGrammar
import com.gleaped.italianlearning.domain.writing.WritingChecker
import com.gleaped.italianlearning.domain.writing.WritingNote
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * The writing check against real Italian: nothing it says about grammar may touch a text the course
 * holds up as right, and it must see the slips in slips.txt. The dictionary rows come from the real
 * one (tools/dictionary/test_fixture.py).
 */
class WritingCorpusTest {
    private object Store : DictionaryStore {
        private val rows: Map<String, List<Pair<FormMatch, LemmaRow>>> =
            GZIPInputStream(WritingCorpusTest::class.java.getResourceAsStream("/writing/forms.tsv.gz")!!).bufferedReader().readLines().filter { it.isNotEmpty() }.map { line ->
                val c = line.split('\t')
                val row = LemmaRow(c[3].toLong(), c[4], c[5], c[6].ifEmpty { null }, "", null, null, null, c[7].toIntOrNull(), c[8].ifEmpty { null }, "")
                c[0] to (FormMatch(c[1], c[2], row.id) to row)
            }.groupBy({ it.first }, { it.second })

        override fun formsByNorm(norm: String, limit: Int) = rows[norm].orEmpty().take(limit)
        override fun lemmasInRange(lower: String, upper: String, limit: Int) = emptyList<LemmaRow>()
        override fun lemma(id: Long): LemmaRow? = null
        override fun meta() = emptyMap<String, String>()
    }

    private val lookup = DictionaryLookup(Store)

    private fun notes(text: String, kind: NoteKind = NoteKind.PATTERN) =
        WritingChecker.check(text, lookup::spelling, lookup::readings).notes.filter { it.kind == kind }

    private fun texts(node: JsonElement, key: String = "", inLife: Boolean = false): List<String> = when (node) {
        is JsonObject -> node.flatMap { (k, v) -> texts(v, k, inLife) }
        is JsonArray -> node.flatMap { texts(it, key, inLife) }
        is JsonPrimitive -> if ((key in KEYS || (inLife && key == "text")) && node.isString) listOf(node.content) else emptyList()
    }

    @Test
    fun correctItalianIsLeftAlone() {
        val course = File("src/main/assets").walk().filter { it.extension == "json" }.flatMap { texts(Json.parseToJsonElement(it.readText()), inLife = it.parentFile.name == "life") }.distinct().toList()
        assertTrue(course.size > 2_000)
        // "il/la coinquilino/a" is a headword, not a sentence.
        val sentences = course.filterNot { Regex("\\p{L}/(\\p{L})").containsMatchIn(it) }
        assertEquals(emptyList<String>(), sentences.flatMap { text -> notes(text.replace("**", "")).map { "${it.quote}: ${it.message} (${text.take(60)})" } })
    }

    /** The talks of Parlare are kept as plain lines, Italian and English side by side. */
    @Test
    fun theTalksAreRightToo() {
        val lines = listOf("calls", "company", "messages", "interpreter", "opinions", "moves", "rapid", "reactions").flatMap { name ->
            File("src/main/assets/practice/$name.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("=") }
                .flatMap { row -> row.split('|', '>', '<').map { it.trim().removePrefix("W: ").removePrefix("M: ").removePrefix("!") } }
        }.filter { it.isNotEmpty() && it.last() in ".!?»" && ' ' in it && !com.gleaped.italianlearning.domain.conversation.Heard.of(it).isEnglish }.distinct()
        assertTrue("${lines.size}", lines.size > 1_000)
        assertEquals(emptyList<String>(), lines.flatMap { text -> notes(text).map { "${it.quote}: ${it.message} (${text.take(60)})" } })
    }

    @Test
    fun everySlipIsFound() {
        val slips = WritingCorpusTest::class.java.getResourceAsStream("/writing/slips.txt")!!.bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertTrue(slips.size > 90)
        assertEquals(emptyList<String>(), slips.filter { notes(it).isEmpty() })
    }

    /** "perche" are fish and "cosi" are thingies, so the dictionary alone would let them pass. */
    @Test
    fun aLostAccentIsSeen() {
        val lost = mapOf("Non vengo perche sono stanco." to "perché", "Sono gia arrivato." to "già", "Mi piace, pero costa troppo." to "però", "Domani andro al mare." to "andrò", "Vivo in una citta grande." to "città", "Cosi va bene." to "così")
        lost.forEach { (text, right) -> assertTrue(text, notes(text, NoteKind.SPELLING).any { right in it.message }) }
        listOf("Sara arriva domani.", "Il faro si vede da lontano.", "Su un pero cresce una pera.").forEach { assertEquals(it, emptyList<WritingNote>(), notes(it, NoteKind.SPELLING)) }
    }

    /** Good Italian that sits right beside a rule. */
    @Test
    fun nearlySlipsAreLeftAlone() {
        val right = listOf(
            "Se dovesse piovere, resteremo a casa.", "Mi sono incontrato con Anna al bar.", "Ho provato di nuovo a chiamarti.", "Alcune volte vado in palestra.",
            "Non c'è molto da fare.", "Mi manca molto la mia famiglia.", "Mio fratello e mia sorella lavorano insieme.", "Nessuno è venuto.",
        ) + WritingCorpusTest::class.java.getResourceAsStream("/writing/right.txt")!!.bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(emptyList<String>(), right.filter { notes(it).isNotEmpty() })
    }

    /** What a recogniser hands over: small letters and no punctuation. Clauses run together, so a rare miss is allowed. */
    @Test
    fun spokenItalianIsLeftAloneToo() {
        val said = File("src/main/assets").walk().filter { it.extension == "json" }.flatMap { texts(Json.parseToJsonElement(it.readText())) }
            .map { it.lowercase().replace('’', '\'').replace(Regex("[^\\p{L}\\d' ]+"), " ").replace(Regex(" +"), " ").trim() }.distinct().toList()
        val touched = said.filter { SpokenGrammar.notes(listOf(it), emptyList(), lookup::readings).isNotEmpty() }
        assertTrue("${touched.size} of ${said.size}: ${touched.take(5)}", touched.size * 200 < said.size)
    }

    @Test
    fun spokenSlipsAreNamedOnce() {
        val answers = listOf("ieri ho andato al mare", "poi ho andato a casa", "la mia amica è molto simpatico")
        assertEquals(2, SpokenGrammar.notes(answers, emptyList(), lookup::readings).size)
        assertEquals(1, SpokenGrammar.notes(answers, listOf("ho andato"), lookup::readings).size)
        assertTrue(SpokenGrammar.notes(listOf("ho fame", "un caffè per favore"), emptyList(), lookup::readings).isEmpty())
    }

    @Test
    fun aSpokenSlipCountsOnlyWhenItIsSureAndTaught() {
        val taught = setOf("congiuntivo-uso", "passato-prossimo")
        fun counts(vararg guesses: String, topics: Set<String> = taught) = SpokenGrammar.slip(guesses.toList(), topics, lookup::readings)?.counts
        assertEquals(true, counts("penso che è una buona idea"))
        assertEquals(true, counts("ieri ho andato al mare", "ho andato al mare"))
        assertEquals(false, counts("penso che è una buona idea", topics = emptySet()))
        assertEquals(null, counts("penso che è una buona idea", "penso che sia una buona idea"))
        assertEquals(null, counts("penso che è bello anzi penso che sia bello"))
        assertEquals(null, counts("penso che se è bello andiamo al mare"))
        assertEquals(null, counts("penso che sia una buona idea"))
        assertEquals(false, counts("la mia amica è molto simpatico"))
    }

    @Test
    fun rulesPointToPagesThatExist() {
        val pages = Regex("\"id\": *\"([^\"]+)\"").findAll(File("src/main/assets/grammar").walk().filter { it.extension == "json" }.joinToString { it.readText() }).map { it.groupValues[1] }.toSet()
        val slips = WritingCorpusTest::class.java.getResourceAsStream("/writing/slips.txt")!!.bufferedReader().readLines().drop(1)
        val topics = slips.flatMap { notes(it) }.mapNotNull { it.topicId }.toSet()
        assertTrue(topics.size > 12)
        assertEquals(emptySet<String>(), topics - pages)
    }

    private fun message(text: String) = notes(text).joinToString(" / ") { it.message }

    @Test
    fun saysWhatBelongsThere() {
        assertEquals("“casa” is feminine: la casa.", message("Ho comprato il casa nuova."))
        assertEquals("“a” and the article become one word: alla.", message("Vado a la stazione."))
        assertEquals("“arrivare” takes “essere” in compound tenses: siamo arrivati.", message("Abbiamo arrivato tardi."))
        assertTrue(message("Vorrei un caffè e una cornetto.").endsWith("un cornetto."))
    }

    @Test
    fun formsBuiltByTheWrongPatternSayWhatWasMeant() {
        val known = setOf("mangerò", "pagherò", "comincerò", "mangi", "finisco", "capiscono")
        val spelling = { word: String -> SpellingResult(if (word in known) Spelling.KNOWN else Spelling.UNKNOWN) }
        val meant = mapOf(
            "Domani andarò via." to "andrò", "Venirò da te." to "verrò", "Lui poterebbe venire." to "potrebbe", "Pagarò io." to "pagherò", "Cominciarò lunedì." to "comincerò",
            "Tu mangii troppo." to "mangi", "Io finio adesso." to "finisco", "Loro capiono tutto." to "capiscono", "Noi esciamo." to "usciamo", "Ho aprito la porta." to "aperto", "Vorrebbi un tè." to "vorrei",
            "Ha trentaotto anni." to "trentotto",
        )
        for ((text, right) in meant) {
            val messages = WritingChecker.check(text, spelling, readings = null).notes.map { it.message }
            assertTrue("$text $messages", messages.any { right in it })
        }
    }

    @Test
    fun wordsWithPronounsAndReflexivesAreKnown() {
        for (word in listOf("trasferirmi", "accorgerci", "salutarti", "accorga", "ricevette", "popolari", "milleduecento")) {
            assertEquals(word, emptyList<String>(), notes("Dice $word oggi.", NoteKind.SPELLING).mapNotNull { it.quote })
        }
        assertEquals(Spelling.KNOWN, lookup.spelling("pentì").kind)
        assertEquals(Spelling.KNOWN, lookup.spelling("inginocchiò").kind)
        assertEquals(Spelling.KNOWN, lookup.spelling("sbattè").kind)
        assertEquals(Spelling.ACCENT, lookup.spelling("casà").kind)
        assertEquals(Spelling.UNKNOWN, lookup.spelling("mercatto").kind)
        assertEquals("trasferire", lookup.entryFor("trasferirmi")?.lemma)
        assertEquals("infinito + mi", lookup.search("trasferirmi").first().matches.first().tags)
        assertEquals("trasferirmi", lookup.search("trasferirmi").first().matches.first().form)
    }

    private companion object {
        /** The same as in tools/dictionary/test_fixture.py; in life/ also "text", which in the course may be half a sentence. */
        val KEYS = setOf("modelAnswer", "passage", "audioText", "material", "example", "imageText", "say", "again", "it", "story", "model", "after")
    }
}
