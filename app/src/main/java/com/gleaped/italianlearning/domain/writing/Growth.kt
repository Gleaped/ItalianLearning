package com.gleaped.italianlearning.domain.writing

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** A structure that shows range in written Italian, found by its forms. */
enum class Structure(val label: String, val example: String) {
    PASSATO_PROSSIMO("Passato prossimo", "ho mangiato, sono andata"),
    IMPERFETTO("Imperfetto", "andavo, era, facevamo"),
    FUTURO("Futuro", "andrò, sarà, faremo"),
    CONDIZIONALE("Condizionale", "vorrei, potrebbe, andremmo"),
    CONGIUNTIVO("Congiuntivo", "che sia, che abbia, se fosse"),
    IPOTETICO("Periodo ipotetico", "se avessi tempo, andrei"),
    RELATIVO("Relativi con cui, il quale", "la città in cui vivo"),
    PRONOMI_COMBINATI("Pronomi combinati", "glielo, me lo, ce ne"),
    GERUNDIO("Gerundio", "parlando, facendo"),
}

/** What one text shows: its size, its sentences, the connectors and the structures in it. */
data class TextProfile(
    val words: Int,
    val sentences: Int,
    val connectors: Set<String>,
    val structures: Set<Structure>,
    /** Distinct words in a sliding 50-word window, averaged: variety that doesn't fall as texts get longer. */
    val variety: Double,
    /** Frequent slips and register mix-ups the offline checker flags (spelling not counted). */
    val slips: Int = 0,
) {
    val wordsPerSentence: Double get() = if (sentences == 0) 0.0 else words.toDouble() / sentences
}

/** One month of writing. */
data class MonthGrowth(
    val month: YearMonth,
    val texts: Int,
    val words: Int,
    val wordsPerSentence: Double,
    val variety: Double,
    val connectors: Int,
    val structures: Int,
)

/** The first time something appeared in the learner's writing. */
data class First(val what: String, val atMillis: Long, val prompt: String)

/** Early texts against recent ones. */
data class Comparison(val early: Snapshot, val recent: Snapshot)

data class Snapshot(
    val texts: Int,
    val wordsPerSentence: Double,
    val variety: Double,
    val connectorsPer100: Double,
    val structures: Int,
    /** Slips the checker flags per 100 words: the accuracy side, where lower is better. */
    val slipsPer100: Double = 0.0,
)

data class GrowthReport(
    val totalTexts: Int,
    val totalWords: Int,
    val months: List<MonthGrowth>,
    val connectorsUsed: Set<String>,
    val structuresUsed: Set<Structure>,
    /** Newest first. */
    val firsts: List<First>,
    /** Null until there are enough texts to compare. */
    val comparison: Comparison?,
)

/**
 * "Il tuo italiano cresce": what the learner's own texts show about their Italian over time.
 * Complexity, accuracy and fluency are how research describes growth in a second language;
 * here the complexity side is measured from the texts themselves: sentence length, word variety,
 * connectors and the structures used. The structures are found by their forms, so the counts are
 * close, not exact. Pure Kotlin.
 */
object Growth {
    /** Texts at each end for the early/recent comparison. */
    const val COMPARE = 3
    private const val WINDOW = 50

    /**
     * A word boundary that knows accented letters. Plain \b doesn't on Android without the Unicode
     * flag, and Android rejects that flag (see AudioKeyTest), so boundaries are spelled out.
     */
    private const val B = "(?:(?<!\\p{L})(?=\\p{L})|(?<=\\p{L})(?!\\p{L}))"

    /** Connectors, longest first so "a meno che" is found before "che" would be. */
    val CONNECTORS: List<String> = listOf(
        "a meno che", "a patto che", "nonostante che", "dal momento che", "visto che", "dato che", "prima che",
        "in modo che", "per quanto", "ciononostante", "d'altra parte", "da un lato", "dall'altro", "in conclusione",
        "innanzitutto", "per esempio", "ad esempio", "in realtà", "invece di", "oltre a", "tant'è che",
        "sebbene", "benché", "nonostante", "purché", "affinché", "tuttavia", "eppure", "anzi", "dunque",
        "perciò", "quindi", "pertanto", "inoltre", "insomma", "cioè", "ovvero", "infatti", "invece", "comunque",
        "siccome", "poiché", "mentre", "quando", "perché", "però", "allora", "poi", "anche se", "finché", "appena",
        "ma", "in primo luogo", "infine", "prima di tutto", "per questo", "di conseguenza", "così", "intanto", "oppure",
        "purtroppo", "fortunatamente", "d'altronde", "qualora", "del resto", "laddove", "malgrado", "pur di", "nondimeno",
        "oltretutto", "ossia", "in altre parole", "in secondo luogo", "a condizione che", "non a caso", "di fatto", "in ogni caso", "altrimenti",
    ).sortedByDescending { it.length }

    private val WORD = Regex("[\\p{L}]+(?:'[\\p{L}]+)?|[\\p{L}]+'")
    private val SENTENCE_END = Regex("[.!?…]+")

    private val AUX = "(?:ho|hai|ha|abbiamo|avete|hanno|sono|sei|è|siamo|siete|mi sono|ti sei|si è|ci siamo|vi siete|si sono)"
    private val PARTICIPLE = "\\p{L}+(?:ato|ata|ati|ate|uto|uta|uti|ute|ito|ita|iti|ite)|fatto|fatta|fatti|fatte|detto|detta|scritto|scritta|letto|letta|visto|vista|preso|presa|messo|messa|stato|stata|stati|state|venuto|venuta|nato|nata|morto|vissuto|rimasto|rimasta|aperto|chiuso|deciso|scelto|speso|perso|corso|risposto|chiesto|bevuto|vinto|offerto|successo"
    private val PATTERNS: Map<Structure, Regex> = mapOf(
        Structure.PASSATO_PROSSIMO to Regex("${B}$AUX (?:già |appena |mai |sempre |anche |non )?(?:$PARTICIPLE)${B}"),
        Structure.IMPERFETTO to Regex("${B}(?:ero|eri|era|eravamo|eravate|erano|\\p{L}{2,}(?:avo|avi|ava|avamo|avate|avano|evo|evi|eva|evamo|evate|evano|ivo|ivi|iva|ivamo|ivate|ivano))${B}"),
        Structure.FUTURO to Regex("${B}\\p{L}{2,}(?:erò|erai|erà|eremo|erete|eranno|irò|irai|irà|iremo|irete|iranno|arò|arai|arà|aremo|arete|aranno|rò|rà|ranno)${B}"),
        Structure.CONDIZIONALE to Regex("${B}\\p{L}{2,}(?:rei|resti|rebbe|remmo|reste|rebbero)${B}"),
        Structure.CONGIUNTIVO to Regex(
            "${B}(?:che|se|sebbene|benché|purché|affinché|prima che|a meno che|nonostante|qualunque|chiunque)${B}(?: \\p{L}+){0,3} " +
                "(?:sia|siano|sia stato|abbia|abbiano|faccia|facciano|vada|vadano|possa|possano|debba|venga|vengano|stia|dia|sappia|voglia|vogliano|piaccia|" +
                "fossi|fosse|fossimo|foste|fossero|avessi|avesse|avessimo|aveste|avessero|\\p{L}{2,}(?:assi|asse|assimo|assero|essi|esse|essimo|essero|issi|isse|issimo|issero))${B}",
        ),
        Structure.IPOTETICO to Regex("${B}se (?:\\p{L}+ ){0,3}(?:fossi|fosse|fossimo|fossero|avessi|avesse|avessimo|avessero|\\p{L}{2,}(?:assi|asse|essi|esse|issi|isse|assimo|essimo|issimo|assero|essero|issero))${B}.*${B}\\p{L}{2,}(?:rei|resti|rebbe|remmo|reste|rebbero)${B}"),
        Structure.RELATIVO to Regex("${B}(?:in cui|a cui|di cui|con cui|per cui|da cui|su cui|il quale|la quale|i quali|le quali|del quale|della quale|nel quale|nella quale)${B}"),
        Structure.PRONOMI_COMBINATI to Regex("${B}(?:glielo|gliela|glieli|gliele|gliene|me lo|me la|me li|me le|me ne|te lo|te la|te li|te le|te ne|ce lo|ce la|ce li|ce le|ce ne|ve lo|ve la|ve ne|se lo|se la|se ne)${B}|\\p{L}{2,}(?:melo|mela|meli|mele|telo|tela|glielo|gliela|cene|mene)${B}"),
        Structure.GERUNDIO to Regex("${B}\\p{L}{3,}(?:ando|endo)(?:lo|la|li|le|ne|si|mi|ti|ci|vi)?${B}"),
    )
    /** Words that end like a gerundio but aren't. */
    private val NOT_GERUNDIO = setOf("quando", "mando", "comando", "secondo", "mondo", "tondo", "fondo", "profondo", "stupendo", "tremendo", "orrendo", "dividendo", "locando")
    private val NOT_FUTURE = setOf("però")
    /** Adjectives in -ativo and -itivo (positivo, creativo): no imperfect ends that way. */
    private val ADJECTIVE_IVO = Regex("(?:at|it)iv[oaie]$")
    /** Nouns and adjectives that end like an imperfect subjunctive. */
    private val NOT_CONGIUNTIVO = setOf(
        "interesse", "interessi", "promesse", "scommesse", "stesse", "stessi", "processi", "successi", "successe",
        "classe", "classi", "tasse", "masse", "basse", "bassi", "grasse", "grassi", "passi", "sassi", "messe", "adesso",
    )
    /** Connectors met from the first lessons; their first use isn't news. */
    val BASIC = setOf("perché", "quando", "poi", "allora", "quindi", "però", "mentre", "invece", "anche se", "appena")
    private val NOT_IMPERFETTO = setOf("bravo", "brava", "bravi", "cava", "nuovo", "nuova", "nuovi", "pieno", "lavo", "schiavo", "uva", "riva", "diva", "saliva", "tavola", "cattivo", "cattiva", "cattivi", "attivo", "attiva", "attivi", "motivo", "motivi", "arrivo", "arrivi", "archivio", "estivo", "estiva", "positivo", "positiva", "negativo", "negativa", "obiettivo", "obiettivi", "invece", "deve", "devo", "devi", "beve", "bevo", "neve", "breve", "lieve", "greve", "prova", "trova", "trovo", "trovi", "nuovamente", "ottava", "ottavo", "chiave", "nave", "grave", "soave", "ave", "piove", "dove", "ove", "nove", "prove", "scrivo", "scrivi", "vivo", "vivi", "vive", "privo", "olivo", "oliva", "sportivo", "sportiva", "festivo", "aggettivo", "verbo", "derivo", "derivi", "sciavo", "rivo", "salvo", "salva", "giovane", "evo", "medioevo", "allievo", "allieva", "rilievo", "sollievo", "ricevo", "ricevi", "riceve", "percepivo", "relativo", "relativa", "definitivo", "definitiva", "lavoro")

    fun words(text: String): List<String> = WORD.findAll(text.lowercase()).map { it.value }.toList()

    fun sentences(text: String): Int = text.split(SENTENCE_END).count { s -> WORD.containsMatchIn(s) }

    /** Distinct words per 50-word window, averaged over every window (MATTR); short texts use their length. */
    fun variety(words: List<String>): Double {
        if (words.isEmpty()) return 0.0
        if (words.size <= WINDOW) return words.toSet().size.toDouble() / words.size
        val counts = HashMap<String, Int>()
        words.take(WINDOW).forEach { counts.merge(it, 1, Int::plus) }
        var sum = counts.size.toDouble()
        for (i in WINDOW until words.size) {
            val out = words[i - WINDOW]
            counts[out] = counts.getValue(out) - 1
            if (counts.getValue(out) == 0) counts.remove(out)
            counts.merge(words[i], 1, Int::plus)
            sum += counts.size
        }
        return sum / (words.size - WINDOW + 1) / WINDOW
    }

    fun connectors(text: String): Set<String> {
        var rest = " " + words(text).joinToString(" ") + " "
        val found = mutableSetOf<String>()
        for (c in CONNECTORS) {
            val needle = " $c "
            if (rest.contains(needle)) {
                found += c
                rest = rest.replace(needle, " | ")
            }
        }
        return found
    }

    fun structures(text: String): Set<Structure> {
        val sentences = text.lowercase().split(SENTENCE_END)
        val found = mutableSetOf<Structure>()
        for (s in sentences) {
            val clean = words(s).joinToString(" ")
            if (clean.isBlank()) continue
            for ((structure, regex) in PATTERNS) {
                if (structure in found) continue
                val hit = regex.findAll(clean).any { m ->
                    val w = m.value.substringAfterLast(' ')
                    when (structure) {
                        Structure.GERUNDIO -> w !in NOT_GERUNDIO
                        Structure.FUTURO -> w !in NOT_FUTURE && !w.endsWith("ità")
                        Structure.IMPERFETTO -> w !in NOT_IMPERFETTO && !ADJECTIVE_IVO.containsMatchIn(w)
                        Structure.CONGIUNTIVO -> w !in NOT_CONGIUNTIVO
                        else -> true
                    }
                }
                if (hit) found += structure
            }
        }
        return found
    }

    fun profile(text: String): TextProfile {
        val w = words(text)
        val slips = WritingChecker.check(text, spelling = null, readings = null).notes.count { it.kind == NoteKind.PATTERN || it.kind == NoteKind.REGISTER }
        return TextProfile(w.size, sentences(text).coerceAtLeast(if (w.isEmpty()) 0 else 1), connectors(text), structures(text), variety(w), slips)
    }

    private fun month(millis: Long, zone: ZoneId) = YearMonth.from(Instant.ofEpochMilli(millis).atZone(zone))

    private fun snapshot(profiles: List<TextProfile>): Snapshot {
        val words = profiles.sumOf { it.words }
        val sentences = profiles.sumOf { it.sentences }
        return Snapshot(
            texts = profiles.size,
            wordsPerSentence = if (sentences == 0) 0.0 else words.toDouble() / sentences,
            variety = profiles.map { it.variety }.average().takeIf { !it.isNaN() } ?: 0.0,
            connectorsPer100 = if (words == 0) 0.0 else profiles.sumOf { it.connectors.size } * 100.0 / words,
            structures = profiles.flatMap { it.structures }.toSet().size,
            slipsPer100 = if (words == 0) 0.0 else profiles.sumOf { it.slips } * 100.0 / words,
        )
    }

    /** The report for [texts] (any order); the latest draft of each text is the one measured. */
    fun report(texts: List<SavedWriting>, zone: ZoneId = ZoneId.systemDefault()): GrowthReport {
        val ordered = texts.filter { it.latest.isNotBlank() }.sortedBy { it.savedAtMillis }
        val profiles = ordered.map { profile(it.latest) }
        val months = ordered.indices.groupBy { month(ordered[it].savedAtMillis, zone) }.map { (m, idx) ->
            val ps = idx.map { profiles[it] }
            val snap = snapshot(ps)
            MonthGrowth(m, ps.size, ps.sumOf { it.words }, snap.wordsPerSentence, snap.variety, ps.flatMap { it.connectors }.toSet().size, snap.structures)
        }.sortedBy { it.month }
        val firsts = mutableListOf<First>()
        val seenS = mutableSetOf<Structure>()
        val seenC = mutableSetOf<String>()
        ordered.forEachIndexed { i, t ->
            profiles[i].structures.forEach { if (seenS.add(it)) firsts += First(it.label, t.savedAtMillis, t.prompt) }
            profiles[i].connectors.forEach { if (seenC.add(it) && it !in BASIC) firsts += First("“$it”", t.savedAtMillis, t.prompt) }
        }
        val comparison = if (profiles.size >= COMPARE * 2) {
            Comparison(snapshot(profiles.take(COMPARE)), snapshot(profiles.takeLast(COMPARE)))
        } else null
        return GrowthReport(
            totalTexts = ordered.size,
            totalWords = profiles.sumOf { it.words },
            months = months,
            connectorsUsed = seenC,
            structuresUsed = seenS,
            firsts = firsts.asReversed().toList(),
            comparison = comparison,
        )
    }
}
