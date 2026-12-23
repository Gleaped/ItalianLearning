package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.dictionary.FormMatch
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.feedback.ErrorKind
import com.gleaped.italianlearning.domain.grading.AnswerDiff
import com.gleaped.italianlearning.domain.tutor.Correction
import com.gleaped.italianlearning.domain.tutor.MistakeExplainer
import com.gleaped.italianlearning.domain.tutor.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dictionary here is a handful of entries with the tags the real one uses. */
class MistakeExplainerTest {
    private val forms = HashMap<String, MutableList<Pair<FormMatch, LemmaRow>>>()
    private var ids = 0L

    private fun entry(lemma: String, pos: String, gloss: String, vararg words: Pair<String, String>, gender: String? = null) {
        val row = LemmaRow(++ids, lemma, pos, gender, gloss, null, null, null, 100, null, "{}")
        words.forEach { (form, tags) -> forms.getOrPut(form) { ArrayList() } += FormMatch(form, tags, row.id) to row }
    }

    init {
        entry("andare", "verb", "to go", "andato" to "participio passato, m. sing.", "andata" to "participio passato, f. sing.", "vado" to "indicativo presente, io", "andare" to "infinito; lemma", "vai" to "indicativo presente, tu", "andrò" to "indicativo futuro semplice, io")
        entry("essere", "verb", "to be", "è" to "indicativo presente, lui/lei", "sia" to "congiuntivo presente, io/tu/lui/lei", "sono" to "indicativo presente, io; indicativo presente, loro", "sarebbe" to "condizionale presente, lui/lei", "fosse" to "congiuntivo imperfetto, lui/lei")
        entry("avere", "verb", "to have", "ha" to "indicativo presente, lui/lei", "ho" to "indicativo presente, io")
        entry("potere", "verb", "to be able", "potuto" to "participio passato, m. sing.")
        entry("pensare", "verb", "to think", "penso" to "indicativo presente, io")
        entry("parlare", "verb", "to speak", "parla" to "indicativo presente, lui/lei; imperativo, tu", "parlare" to "infinito; lemma")
        entry("alzare", "verb", "to raise", "alzare" to "infinito; lemma", "alzato" to "participio passato, m. sing.")
        entry("comprare", "verb", "to buy", "comprato" to "participio passato, m. sing.", "comprate" to "participio passato, f. pl.")
        entry("pizza", "noun", "pizza", "pizza" to "singolare; lemma", gender = "f")
        entry("studente", "noun", "student", "studente" to "singolare; lemma", gender = "m")
        entry("ragazza", "noun", "girl", "ragazza" to "singolare; lemma", "ragazze" to "plurale", gender = "f")
        entry("scarpa", "noun", "shoe", "scarpe" to "plurale", gender = "f")
        entry("sapere", "verb", "to know", "so" to "indicativo presente, io")
        entry("conoscere", "verb", "to know", "conosco" to "indicativo presente, io")
        entry("telefono", "noun", "telephone", "telefono" to "singolare; lemma", gender = "m")
        entry("mio", "pron", "my", "mio" to "maschile singolare; lemma", "mia" to "femminile singolare")
    }

    private val explainer = MistakeExplainer { word -> Reading.of(word, forms[word].orEmpty()) }

    private fun explain(given: String, expected: String): List<Correction> = explainer.explain(AnswerDiff.of(given, expected))
    private fun one(given: String, expected: String): Correction = explain(given, expected).first()

    @Test fun articleGender() {
        val c = one("Il pizza è buona", "La pizza è buona")
        assertEquals(ErrorKind.ARTICLE, c.kind)
        assertEquals("“pizza” is feminine: “La pizza”.", c.why)
        assertEquals("articoli", c.topicId)
    }

    @Test fun cheForCuiIsOneMistake() {
        val all = explain("La ragazza che parlo", "La ragazza con cui parlo")
        assertEquals(1, all.size)
        assertEquals("pronomi-relativi", all.first().topicId)
        assertTrue(all.first().why.contains("“con cui parlo”"))
    }

    @Test fun anotherVerbIsNotAMissingAuxiliary() {
        val c = one("parla", "ho comprato")
        assertEquals("“parla” is from parlare (to speak). Here you need comprare (to buy): “ho comprato”.", c.why)
        assertEquals(1, explain("parla", "ho comprato").size)
        assertFalse(one("vado", "è andato").why.contains("is from"))
    }

    @Test fun afterPotereTheNextVerbDecides() {
        assertEquals("After potere the next verb decides, and andare takes essere: “sono potuto andare”.", one("Ieri ho potuto andare a casa", "Ieri sono potuto andare a casa").why)
    }

    @Test fun aReflexivePastIsOneRule() {
        assertEquals("Reflexive verbs always take essere, with the pronoun in front: “mi sono alzato”.", one("Ieri ho mi alzato tardi", "Ieri mi sono alzato tardi").why)
    }

    @Test fun articleSound() {
        assertTrue(one("il studente", "lo studente").why.startsWith("Before s + consonant"))
    }

    @Test fun preposition() {
        assertEquals("a + le join into one word: “alle cinque”.", one("Finisco a le cinque", "Finisco alle cinque").why)
        assertEquals(ErrorKind.PREPOSITION, one("Studio in Roma", "Studio a Roma").kind)
    }

    @Test fun moodAfterPensoChe() {
        val c = one("Penso che Luca è a casa", "Penso che Luca sia a casa")
        assertEquals("After “Penso che” the verb goes in the congiuntivo: “sia”, not “è”.", c.why)
        assertEquals("congiuntivo-uso", c.topicId)
    }

    @Test fun conditionalAfterSe() {
        assertEquals("periodo-ipotetico", one("Se il corso sarebbe online, sarebbe meglio", "Se il corso fosse online, sarebbe meglio").topicId)
    }

    @Test fun wrongPerson() {
        assertEquals("“vai” is for tu. With io it is “vado”.", one("vai", "vado").why)
    }

    @Test fun wrongTense() {
        assertTrue(one("Domani vado a Roma", "Domani andrò a Roma").why.contains("futuro semplice"))
    }

    @Test fun inventedForm() {
        assertEquals("“andarò” is not a form of andare. The futuro semplice for io is “andrò”.", one("Domani andarò a Roma", "Domani andrò a Roma").why)
    }

    @Test fun auxiliaryAndAgreementAreTwoMistakes() {
        val all = explain("Ieri Anna ha andato al mercato", "Ieri Anna è andata al mercato")
        assertEquals(2, all.size)
        assertEquals("Andare takes essere here: “è andata”.", all[0].why)
        assertTrue(all[1].why.contains("feminine singular"))
    }

    @Test fun participleAgreesWithTheObjectPronoun() {
        assertTrue(one("Le scarpe? Le ho comprato ieri", "Le scarpe? Le ho comprate ieri").why.startsWith("With lo, la, li, le or ne"))
    }

    @Test fun negativeCommand() {
        assertEquals("“Don't” to a friend (tu) is non + infinitive: “Non parlare”.", one("Non parla così forte!", "Non parlare così forte!").why)
    }

    @Test fun reflexivePronounOnTheEnd() {
        assertEquals("posizione-pronomi", one("Domani devo alzarsi presto", "Domani devo alzarmi presto").topicId)
    }

    @Test fun possessive() {
        assertTrue(one("Il mia telefono", "Il mio telefono").why.contains("to go with “telefono”"))
    }

    @Test fun nounNumberSaysNothingAboutItsNeighbours() {
        assertEquals("“ragazza” is singular. Here it is plural: “ragazze”.", one("Le ragazza escono", "Le ragazze escono").why)
    }

    @Test fun confusablePair() {
        assertTrue(one("Non so Marco", "Non conosco Marco").why.startsWith("Sapere is to know a fact"))
    }

    @Test fun wordOrder() {
        assertEquals("“Non” goes before the verb: “Non parlo”.", one("Parlo non italiano", "Non parlo italiano").why)
    }

    @Test fun subjectPronounIsNoMistake() {
        assertTrue(explain("io vado", "vado").isEmpty())
    }

    /** A nudge is shown before the answer, so it must not contain it. */
    @Test fun nudgesKeepTheAnswerBack() {
        listOf(
            "Il pizza è buona" to "La pizza è buona", "Studio in Roma" to "Studio a Roma", "vai" to "vado",
            "Penso che Luca è a casa" to "Penso che Luca sia a casa", "Domani andarò a Roma" to "Domani andrò a Roma",
            "Il mia telefono" to "Il mio telefono", "Non so Marco" to "Non conosco Marco",
        ).forEach { (given, expected) ->
            explain(given, expected).forEach { c ->
                val said = Regex("“([^”]+)”").findAll(c.nudge).map { it.groupValues[1].lowercase() }.toList()
                assertFalse("$given: ${c.nudge}", c.expected.lowercase() in said)
            }
        }
    }

    @Test fun farApartIsNotCompared() {
        assertTrue(explain("Il cane dorme sempre molto", "Domani andrò a Roma con Anna").isEmpty())
    }

    @Test fun worksWithoutADictionary() {
        val bare = MistakeExplainer()
        assertEquals(ErrorKind.PREPOSITION, bare.explain(AnswerDiff.of("Vado a il mare", "Vado al mare")).first().kind)
        assertEquals("Double t: “gatto”. You can hear it held a little longer.", bare.explain(AnswerDiff.of("Il gato dorme", "Il gatto dorme")).first().why)
    }
}
