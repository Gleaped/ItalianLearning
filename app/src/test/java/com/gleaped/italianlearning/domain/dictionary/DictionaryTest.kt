package com.gleaped.italianlearning.domain.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordNormalizerTest {
    @Test
    fun matchesFormNormSpec() {
        assertEquals("ando", WordNormalizer.normalize("andò"))
        assertEquals("perche", WordNormalizer.normalize("Perché"))
        assertEquals("citta", WordNormalizer.normalize("  CITTÀ "))
        assertEquals("dellacqua", WordNormalizer.normalize("dell'acqua"))
        assertEquals("po", WordNormalizer.normalize("po’"))
        assertEquals("e", WordNormalizer.normalize("È"))
        // Decomposed input (e + combining grave) behaves like the precomposed letter.
        assertEquals("ando", WordNormalizer.normalize("andò"))
        assertEquals("fa male", WordNormalizer.normalize("fa   male"))
        assertEquals("", WordNormalizer.normalize(" ' "))
    }

    @Test
    fun lowerKeepAccents() {
        assertEquals("città", WordNormalizer.lowerKeepAccents("Città "))
    }

    @Test
    fun wordAtOffset() {
        val s = "Ieri andò dell'acqua, po' di più."
        assertEquals("Ieri", WordNormalizer.wordAt(s, 0))
        assertEquals("andò", WordNormalizer.wordAt(s, 7))
        assertEquals("andò", WordNormalizer.wordAt(s, 9)) // just after the word
        assertEquals("dell'", WordNormalizer.wordAt(s, 11))
        assertEquals("acqua", WordNormalizer.wordAt(s, 16))
        assertEquals("po", WordNormalizer.wordAt(s, 22))
        assertEquals("più", WordNormalizer.wordAt(s, 30))
        assertNull(WordNormalizer.wordAt("a  b", 2))
        assertNull(WordNormalizer.wordAt("", 0))
        assertEquals("b", WordNormalizer.wordAt("a b", 99))
    }
}

class DictionaryLookupTest {

    private fun lemma(id: Long, lemma: String, pos: String = "verb", freq: Int? = null, gloss: String = "x", gender: String? = null) =
        LemmaRow(id, lemma, pos, gender, gloss, null, null, null, freq, null, """{"tables":[]}""")

    private val andare = lemma(1, "andare", freq = 50, gloss = "go ; walk")
    private val anda = lemma(2, "anda", pos = "noun", freq = null)
    private val andata = lemma(3, "andata", pos = "noun", freq = 3000, gender = "f")
    private val andante = lemma(4, "andante", pos = "adj", freq = 9000)
    private val citta = lemma(5, "città", pos = "noun", freq = 200, gender = "f")
    private val casa = lemma(6, "casa", pos = "noun", freq = 100, gender = "f")
    private val all = listOf(andare, anda, andata, andante, citta, casa)

    private val forms = listOf(
        FormMatch("andò", "indicativo passato remoto, lui/lei", 1),
        FormMatch("anda", "singolare", 2),
        FormMatch("andare", "infinito", 1),
        FormMatch("città", "singolare", 5),
        FormMatch("città", "plurale", 5),
        FormMatch("casa", "singolare", 6),
        FormMatch("va", "indicativo presente, lui/lei", 1),
        FormMatch("va", "imperativo, tu", 1),
    )

    /** Fake that behaves like the SQL: exact form_norm, then a lemma range scan ordered by freq. */
    private fun meaning(id: Long, lemma: String, gloss: String, rank: Int) = LemmaRow(id, lemma, "noun", null, gloss, null, null, null, rank, null, "")

    @Test fun englishFindsTheItalianWord() {
        val rows = listOf(
            meaning(1, "ditta", "company, firm, house", 1700),
            meaning(2, "casa", "house ; home", 90),
            meaning(3, "casalingo", "house-loving, homely", 4000),
            meaning(4, "alloggiare", "to house, to lodge", 6000),
            meaning(5, "ascia", "household axe", 9000),
        )
        assertEquals("casa", EnglishSearch.rank("house", rows).first().lemma)
        assertTrue(EnglishSearch.rank("house", rows).none { it.lemma == "ascia" })
        // A bare word is a noun first; "to" in front asks for the verb.
        val kinds = listOf(
            LemmaRow(91, "ospitare", "verb", null, "to house", null, null, null, 10, null, "[]"),
            LemmaRow(92, "casa", "noun", "f", "house", null, null, null, 90, null, "[]"),
        )
        assertEquals("casa", EnglishSearch.rank("house", kinds).first().lemma)
        assertEquals("ospitare", EnglishSearch.rank("house", kinds, verb = EnglishSearch.asksForVerb("to house")).first().lemma)
        assertEquals("go", EnglishSearch.term("  To go "))
        assertEquals("tomato", EnglishSearch.term("tomato"))
    }

    private inner class FakeStore : DictionaryStore {
        val calls = mutableListOf<String>()
        override fun formsByNorm(norm: String, limit: Int): List<Pair<FormMatch, LemmaRow>> {
            calls += "forms:$norm"
            return forms.filter { WordNormalizer.normalize(it.form) == norm }
                .map { f -> f to all.first { it.id == f.lemmaId } }
                .sortedBy { it.second.freqRank ?: Int.MAX_VALUE }
                .take(limit)
        }
        override fun lemmasInRange(lower: String, upper: String, limit: Int): List<LemmaRow> {
            calls += "range:$lower"
            return all.filter { it.lemma >= lower && it.lemma < upper }.sortedBy { it.freqRank ?: Int.MAX_VALUE }.take(limit)
        }
        override fun lemma(id: Long) = all.firstOrNull { it.id == id }
        override fun meta() = mapOf("version" to "1")
    }

    @Test
    fun planNormalisesAndKeepsAccentedPrefix() {
        val p = DictionaryLookup.plan(" Città ")
        assertEquals("citta", p.norm)
        assertEquals(listOf("città", "citta"), p.prefixes)
        assertEquals(listOf("and"), DictionaryLookup.plan("AND").prefixes)
        assertTrue(DictionaryLookup.plan("a").prefixes.isEmpty())
        assertTrue(DictionaryLookup.plan("  ").isEmpty)
    }

    @Test
    fun prefixUpperBoundCoversPrefix() {
        val upper = DictionarySql.prefixUpperBound("and")
        assertTrue("andare" < upper && "andzzz" < upper && "and" < upper)
        assertTrue("ane" > upper)
    }

    @Test
    fun exactFormFirstThenPrefixByFrequency() {
        val store = FakeStore()
        val groups = DictionaryLookup(store).search("ando")
        // "andò" matches andare exactly; no lemma starts with "ando".
        assertEquals(listOf("andare"), groups.map { it.lemma.lemma })
        assertEquals("andò → andare · indicativo passato remoto, lui/lei", groups[0].matchLine)
        assertEquals(listOf("forms:ando", "range:ando"), store.calls)
        // Prefix only: by freq_rank, unknown frequency last.
        val prefix = DictionaryLookup(store).search("and")
        assertEquals(listOf("andare", "andata", "andante", "anda"), prefix.map { it.lemma.lemma })
        assertNull(prefix[0].matchLine)
    }

    @Test
    fun lemmaSpelledLikeQueryRanksFirstEvenIfRarer() {
        val groups = DictionaryLookup(FakeStore()).search("anda")
        assertEquals("anda", groups.first().lemma.lemma)
        assertFalse(groups.first().matchedInflection)
        assertEquals(listOf("anda", "andare", "andata", "andante"), groups.map { it.lemma.lemma })
    }

    @Test
    fun sameFormSeveralReadingsMergeIntoOneGroup() {
        val groups = DictionaryLookup(FakeStore()).search("va")
        assertEquals(1, groups.size)
        assertEquals("va → andare · indicativo presente, lui/lei / imperativo, tu", groups.single().matchLine)
    }

    @Test
    fun accentlessQueryFindsAccentedLemmaOnce() {
        val groups = DictionaryLookup(FakeStore()).search("citta")
        assertEquals(listOf("città"), groups.map { it.lemma.lemma })
        assertNull(groups.single().matchLine)
    }

    @Test
    fun emptyQueryRunsNothing() {
        val store = FakeStore()
        assertTrue(DictionaryLookup(store).search(" ").isEmpty())
        assertTrue(store.calls.isEmpty())
    }

    @Test
    fun glossesAndLabels() {
        assertEquals(listOf("go", "walk"), andare.glosses)
        assertEquals("go", andare.firstGloss)
        assertEquals("nome f.", citta.posLabel)
        assertEquals("verbo", andare.posLabel)
    }

    @Test
    fun recentLookups() {
        var r = emptyList<String>()
        r = RecentLookups.add(r, "andare")
        r = RecentLookups.add(r, "casa")
        r = RecentLookups.add(r, "Andare")
        assertEquals(listOf("Andare", "casa"), r)
        assertEquals(r, RecentLookups.decode(RecentLookups.encode(r)))
        assertEquals(3, (1..10).fold(emptyList<String>()) { acc, i -> RecentLookups.add(acc, "w$i", max = 3) }.size)
        assertTrue(RecentLookups.decode(null).isEmpty())
    }

    @Test
    fun installPlan() {
        assertEquals(InstallAction.COPY, DictionaryInstallPlan.decide(null, null, "s1"))
        assertEquals(InstallAction.COPY, DictionaryInstallPlan.decide(null, "s1", "s1"))
        assertEquals(InstallAction.USE_INSTALLED, DictionaryInstallPlan.decide("3", "s1", "s1"))
        assertEquals(InstallAction.COPY_AND_COMPARE, DictionaryInstallPlan.decide("3", "s1", "s2"))
        assertTrue(DictionaryInstallPlan.shouldReplace("3", "4"))
        assertFalse(DictionaryInstallPlan.shouldReplace("3", "3"))
        assertFalse(DictionaryInstallPlan.shouldReplace("3", null))
    }
}

class FormsParserTest {
    private val verbJson = """
        { "tables": [
          { "title": "Indicativo presente", "columns": ["", ""], "rows": [["io", "vado"], ["tu", "vai"]] },
          { "title": "Infinito", "columns": [""], "rows": [["andare"]] },
          { "title": "Congiuntivo presente", "columns": ["", ""], "rows": [["che io", "vada"]] },
          { "title": "Passato prossimo", "columns": ["", ""], "rows": [["io", "sono andato/a"]] },
          { "title": "Condizionale passato", "columns": ["", ""], "rows": [["io", "sarei andato/a"]] },
          { "title": "Imperativo", "columns": ["", ""], "rows": [["tu", "va'/vai"]] },
          { "title": "Empty", "columns": ["", ""], "rows": [] },
          { "title": "Weird", "extra": 1, "rows": [["x"]] }
        ] }
    """.trimIndent()

    @Test
    fun parsesTablesAndDropsEmptyOnes() {
        val tables = FormsParser.parse(verbJson)
        assertEquals(7, tables.size)
        assertEquals("vado", tables[0].rows[0][1])
        assertTrue(FormsParser.parse("not json").isEmpty())
        assertTrue(FormsParser.parse(null).isEmpty())
        assertTrue(FormsParser.parse("{}").isEmpty())
    }

    @Test
    fun adjectiveRowsPad() {
        val t = FormsParser.parse(
            """{"tables":[{"title":"Forme","columns":["","singolare","plurale"],"rows":[["maschile","bello"],["femminile","bella","belle"]]}]}""",
        ).single()
        assertEquals(listOf("maschile", "bello", ""), t.cells(0))
        assertEquals(1, FormsParser.group("adj", listOf(t)).size)
        assertNull(FormsParser.group("adj", listOf(t)).single().title)
    }

    @Test
    fun verbsGroupByMoodInOrder() {
        val groups = FormsParser.group("verb", FormsParser.parse(verbJson))
        assertEquals(
            listOf("Indicativo", "Congiuntivo", "Condizionale", "Imperativo", "Forme indefinite", "Altre forme"),
            groups.map { it.title },
        )
        assertEquals(listOf("Indicativo presente", "Passato prossimo"), groups[0].tables.map { it.title })
        assertEquals("Indicativo", FormsParser.moodOf("Trapassato prossimo"))
        assertEquals("Forme indefinite", FormsParser.moodOf("Participio passato"))
        assertEquals("Congiuntivo", FormsParser.moodOf("congiuntivo trapassato"))
    }
}

class LemmaDetailTest {
    @Test
    fun parsesEveryColumn() {
        val d = DetailParser.parse(
            ipa = "/ˈka.za/",
            labels = "literary, regional",
            sensesJson = """[{"p":"noun","g":"house","l":["countable"],"ex":[["casa mia","my house"]]},""" +
                """{"p":"intj","g":"home!"},{"g":""}]""",
            synonyms = "abitazione|dimora||abitazione",
            antonyms = null,
            etymology = " From Latin casa. ",
            examplesJson = """[["Sono a casa.","I'm at home."],["Vado a casa"]]""",
        )
        assertEquals("/ˈka.za/", d.ipa)
        assertEquals(listOf("literary", "regional"), d.labels)
        assertEquals(2, d.senses.size)
        assertEquals(Example("casa mia", "my house"), d.senses[0].examples.single())
        assertEquals("intj", d.senses[1].pos)
        assertEquals(listOf("abitazione", "dimora"), d.synonyms)
        assertTrue(d.antonyms.isEmpty())
        assertEquals("From Latin casa.", d.etymology)
        assertEquals(listOf(Example("Sono a casa.", "I'm at home."), Example("Vado a casa", null)), d.examples)
        assertFalse(d.isEmpty)
    }

    @Test
    fun brokenJsonGivesEmptyParts() {
        val d = DetailParser.parse(null, null, "{not json", null, null, "", "[[")
        assertTrue(d.senses.isEmpty())
        assertTrue(d.examples.isEmpty())
        assertTrue(d.isEmpty)
    }

    @Test
    fun posTagOnlyWhenItDiffers() {
        assertNull(DetailParser.posTag("noun", "noun"))
        assertNull(DetailParser.posTag(null, "noun"))
        assertEquals("aggettivo", DetailParser.posTag("adj", "noun"))
        assertEquals("locuzione", DetailParser.posTag("phrase", "noun"))
    }

    @Test
    fun italianDefinitionStandsInForMissingEnglish() {
        val row = LemmaRow(9, "diegetico", "adj", null, "", "che è insito nell'ambito narrativo", null, null, null, null, "{}")
        assertEquals(listOf("che è insito nell'ambito narrativo"), row.glosses)
        assertTrue(row.glossesAreItalian)
        assertTrue(row.isRare)
        val both = row.copy(glossEn = "diegetic", freqRank = 40000)
        assertEquals(listOf("diegetic"), both.glosses)
        assertFalse(both.glossesAreItalian)
        assertFalse(both.isRare)
        assertEquals("nome proprio f.", row.copy(pos = "name", gender = "f").posLabel)
        assertNull(row.baseVerb)
        assertEquals("abbagliare", row.copy(notes = "aux: essere; pronominal form of abbagliare").baseVerb)
    }

    @Test
    fun entryForPrefersTheLemmaSpelledLikeTheWord() {
        val parlare = LemmaRow(1, "parlare", "verb", null, "speak", null, null, null, 100, null, "{}")
        val parlato = LemmaRow(2, "parlato", "noun", "m", "speech", null, null, null, 9000, null, "{}")
        val store = object : DictionaryStore {
            override fun formsByNorm(norm: String, limit: Int) = when (norm) {
                "parlato" -> listOf(FormMatch("parlato", "participio passato", 1) to parlare, FormMatch("parlato", "singolare", 2) to parlato)
                "parlo" -> listOf(FormMatch("parlo", "indicativo presente, io", 1) to parlare)
                else -> emptyList()
            }
            override fun lemmasInRange(lower: String, upper: String, limit: Int) = emptyList<LemmaRow>()
            override fun lemma(id: Long) = null
            override fun meta() = emptyMap<String, String>()
        }
        val lookup = DictionaryLookup(store)
        assertEquals("parlato", lookup.entryFor("parlato")?.lemma)
        assertEquals("parlare", lookup.entryFor("parlo")?.lemma)
        assertNull(lookup.entryFor("xyz"))
        assertNull(lookup.entryFor(" "))
        assertNull(lookup.detail(1))
        assertTrue(lookup.phrasesWith(1).isEmpty())
    }
}
