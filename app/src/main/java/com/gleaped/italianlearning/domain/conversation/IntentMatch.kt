package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer

/**
 * Decides whether what the learner said carries an intent. Speech recognisers slip and
 * learners inflect, so words match when they are equal, one letter apart, or share a long
 * stem ("prenotato" and "prenotazione"). Pure Kotlin.
 */
object IntentMatch {

    fun tokens(text: String): List<String> = AnswerNormalizer.tokens(text)

    fun wordMatches(heard: String, wanted: String): Boolean {
        if (heard == wanted || (heard == "ok" && wanted == "okay")) return true
        // Nearly the same letters, and two different things.
        if (setOf(heard, wanted) in LOOKALIKES) return false
        if (heard.length < 5 || wanted.length < 5) return false
        if (distanceAtMostOne(heard, wanted)) return heard !in EVERYDAY || sameButTheEnding(heard, wanted)
        val shorter = minOf(heard.length, wanted.length)
        val prefix = commonPrefix(heard, wanted)
        return prefix >= 5 && prefix * 10 >= shorter * 6
    }

    /** The number of words in [pattern] when every one of them was heard, otherwise 0. */
    fun score(heard: List<String>, pattern: String): Int {
        val words = tokens(pattern)
        if (words.isEmpty()) return 0
        return if (words.all { w -> heard.any { wordMatches(it, w) } }) words.size else 0
    }

    /** The best [score] of any of [patterns]. */
    fun best(heard: List<String>, patterns: List<String>): Int = patterns.maxOfOrNull { score(heard, it) } ?: 0

    private val LOOKALIKES = setOf(
        setOf("quando", "quanto"), setOf("sconto", "scontrino"), setOf("sconti", "scontrino"),
        setOf("pasti", "pastiglia"), setOf("pasti", "pastiglie"), setOf("pasto", "pastiglia"),
    )

    /**
     * Words that turn up in any answer. Heard clearly, they are themselves and not a slip for a word
     * one letter away: "certo" does not ask for hair cut "corto". Other endings still match.
     */
    private val EVERYDAY = tokens(
        "certo certa anche ancora avanti bella bello belli belle buono buona basta bravo brava capisco cento conto corso costa " +
        "costo cosa dalla dallo dalle della dello delle dentro detto dieci dopo entro fatto fatta festa figlia figlio forse forte " +
        "gente gusto giusto hanno lento letto libero libro lontano madre padre male mangio mangiare meglio mente metto mezzo mille " +
        "moglie molta molte molti molto mondo nella nello nelle nonno nonna notte notti nulla nuovo parlo parte passo pensa penso " +
        "perché perso piace piano piena pieno porta porto posso posto prego prendo prima primo prova provo quale quali quando quanto " +
        "quasi quello quella questo questa resto sabato sarei farei darei sarebbe farebbe scusa scusi sento senza sette siamo sicuro " +
        "solito sonno sono sotto spero spesa spesso stato stata stesso storia strada subito tanta tante tanti tanto tempo tengo testa " +
        "treno trovo tutta tutte tutti tutto vedere vendere vendo vengo venti vento verde viene vista visto voglio volta volte vorrei"
    ).toSet()

    private fun sameButTheEnding(a: String, b: String): Boolean = commonPrefix(a, b) >= maxOf(a.length, b.length) - 1

    private fun commonPrefix(a: String, b: String): Int {
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        return i
    }

    private fun distanceAtMostOne(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        if (i == a.length && i == b.length) return true
        return when {
            a.length == b.length -> a.substring(i + 1) == b.substring(i + 1)
            a.length > b.length -> a.substring(i + 1) == b.substring(i)
            else -> a.substring(i) == b.substring(i + 1)
        }
    }
}
