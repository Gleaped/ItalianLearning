package com.gleaped.italianlearning.domain.writing

/**
 * Verb forms a learner builds by the regular pattern where Italian does something else: "andarò",
 * "pagarò", "venirò", "esciamo", "vorrebbi", "mangii". No dictionary has them, but what was meant is
 * clear, so the note can say so. Pure Kotlin.
 */
internal object Misshapen {
    private const val FUTURE = "(ò|ai|à|emo|ete|anno|ei|esti|ebbe|emmo|este|ebbero)"
    private val ARE_FUTURE = Regex("(\\p{L}+)ar$FUTURE")
    private val FULL_FUTURE = Regex("(\\p{L}+)[aei]r$FUTURE")

    /** The short stems of the future and condizionale. */
    private val SHORT = mapOf(
        "and" to "andr", "av" to "avr", "pot" to "potr", "dov" to "dovr", "sap" to "sapr", "ved" to "vedr", "viv" to "vivr", "cad" to "cadr", "ven" to "verr", "vol" to "vorr", "ten" to "terr", "riman" to "rimarr", "god" to "godr", "bev" to "berr",
    )
    private val OTHERS = mapOf(
        "esciamo" to "usciamo", "escite" to "uscite", "vorrebbi" to "vorrei", "vorrebbo" to "vorrei", "avrebbi" to "avrei", "sarebbi" to "sarei", "potrebbi" to "potrei", "andiano" to "andiamo", 
        "facciono" to "fanno", "vengiamo" to "veniamo", "tieniamo" to "teniamo", "possiano" to "possiamo", "beviono" to "bevono", "sapono" to "sanno", 
        "prenduto" to "preso", "aprito" to "aperto", "scrivuto" to "scritto", "leggiuto" to "letto", "vinciuto" to "vinto", "chieduto" to "chiesto", "rispondato" to "risposto", "rompato" to "rotto", "mettuto" to "messo", "chiuduto" to "chiuso", "decidato" to "deciso", "decidito" to "deciso", "dicito" to "detto", "faciuto" to "fatto", "bevato" to "bevuto", "venito" to "venuto", "corruto" to "corso", "offrito" to "offerto", "spenduto" to "speso",
        "citte" to "città", "uovi" to "uova", "uomi" to "uomini", "crise" to "crisi", "amichi" to "amici", "amice" to "amiche", "probleme" to "problemi",
    )

    /** What was meant by [word], when it is one of these; [known] says whether the dictionary has a form. */
    fun explain(word: String, known: (String) -> Boolean): String? {
        OTHERS[word]?.let { return "Italian has an irregular form here: $it." }
        FULL_FUTURE.matchEntire(word)?.let { m ->
            SHORT[m.groupValues[1]]?.let { return "This verb has a short stem in the future and the condizionale: $it${m.groupValues[2]}." }
        }
        ARE_FUTURE.matchEntire(word)?.let { m ->
            val stem = m.groupValues[1]
            for (s in listOf(stem, stem + "h", stem.removeSuffix("i"))) {
                val right = s + "er" + m.groupValues[2]
                if (known(right)) return "Verbs in -are have -er- in the future and the condizionale: $right."
            }
        }
        // "mangii", "studii": the i is written once.
        if (word.endsWith("ii") && known(word.dropLast(1))) return "The i of the verb and the i of the ending are written once: ${word.dropLast(1)}."
        // "finio", "capio", "preferie": the -isc- of this group.
        val isc = when {
            word.endsWith("io") -> word.dropLast(2) + "isco"
            word.endsWith("iono") -> word.dropLast(4) + "iscono"
            word.endsWith("ie") -> word.dropLast(2) + "isce"
            else -> null
        }
        if (isc != null && known(isc)) return "This verb takes -isc-: $isc."
        return null
    }
}
