package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.domain.speech.FiguresHeard
import com.gleaped.italianlearning.domain.speech.ItalianNumbers

/**
 * One guess of what the learner said, with the parts that are denied marked. "Non ho mai lavorato"
 * and "ho lavorato" share a word but mean opposite things, so a partner who only looks for words
 * would praise the wrong answer. Pure Kotlin.
 */
class Heard private constructor(
    val text: String,
    val tokens: List<String>,
    /** For each token, whether a "non", "mai" or "senza" before it in the same clause denies it. */
    private val denied: List<Boolean>,
    /** For each token, the number of the clause it stands in. */
    private val clause: List<Int>,
) {
    val isEmpty: Boolean get() = tokens.isEmpty()

    /** The words said and not denied. */
    val affirmed: List<String> by lazy { tokens.filterIndexed { i, _ -> !denied[i] } }

    /** The words a "non" speaks of, for answers that are themselves a denial; every word when nothing is denied. */
    val deniedWords: List<String> by lazy { tokens.filterIndexed { i, _ -> denied[i] }.ifEmpty { tokens } }

    /** What comes after "meglio", "facciamo" and the like: "domenica" in "Sabato lavoro, meglio domenica". */
    val chosen: List<String> by lazy {
        val from = tokens.indexOfLast { it in CHOOSERS }
        if (from < 0) emptyList() else tokens.indices.drop(from + 1).filter { !denied[it] }.map { tokens[it] }.takeWhile { it != "che" }
    }

    /** Words that carry meaning: not articles, pronouns, "sì" and the like. */
    val contentWords: Int by lazy { tokens.count { it.length >= 3 && it !in FUNCTION_WORDS } }

    /** At least one small Italian word, and not mostly English: enough to tell an answer from noise. */
    val isItalian: Boolean by lazy {
        tokens.any { it in FUNCTION_WORDS } && tokens.count { it in ENGLISH_WORDS } * 3 < tokens.size
    }

    /** Several common English words and hardly any Italian ones. */
    val isEnglish: Boolean by lazy {
        val english = tokens.count { it in ENGLISH_WORDS }
        english >= 2 && english > tokens.count { it in FUNCTION_WORDS }
    }

    /** The learner is unhappy with something, or says no to it. */
    val isNegative: Boolean by lazy { denied.any { it } || affirmed.any { it in BAD_WORDS || it in BAD_NEWS } }

    /** Something sad happened: an illness, a loss, a job gone. */
    val isBadNews: Boolean by lazy {
        val atWork = tokens.any { it in HOSPITAL_WORK || it.startsWith("lavor") }
        affirmed.any { it in BAD_NEWS && !(it == "ospedale" && atWork) }
    }

    /** "No", "no, mai": a plain no, which needs no example. */
    val isRefusal: Boolean by lazy { isNegative || tokens.firstOrNull() == "no" }

    /** Only "sì", "certo" or "no, grazie", with nothing else in it. */
    val isBareYesNo: Boolean by lazy { tokens.any { it in YES_NO } && tokens.all { it in YES_NO || it == "grazie" } }

    /** "Ci sta", "volentieri", "ci penso io": a yes, which has no why. */
    val isAgreement: Boolean by lazy { tokens.size <= 5 && AGREEMENTS.any { tokens.containsAll(it) } && !isNegative }

    /**
     * Turns the question round, as people do and recognisers write without a mark: "e tu cosa ne pensi",
     * "e lei quando parte". "E lei ha detto…" tells a story, so *e lei* needs a question word.
     */
    val asksBack: Boolean by lazy {
        tokens.size <= 8 && (ASKING_BACK.any { tokens.take(it.size) == it } ||
            (ASKING_BACK_POLITELY.any { tokens.take(it.size) == it } && tokens.drop(2).any { it in QUESTION_WORDS || it == "che" }))
    }

    /**
     * "Quando può venire", "quanto costa il tecnico": a question the recogniser wrote without its mark.
     * "Quando vuole" and "dove preferisci" leave the choice to the other, which is an answer.
     */
    val asksUnmarked: Boolean by lazy {
        tokens.size in 2..8 && tokens.first() in UNMARKED_QUESTIONS && tokens.none { it in YOU_CHOOSE }
    }

    /** What was said before a question at the end: "Di Londra" in "Di Londra, e tu?". */
    val beforeQuestion: String? by lazy {
        text.trim().takeIf { it.endsWith('?') }?.let { t -> t.split(Regex("[,.;!]\\s+")).dropLast(1).joinToString(", ").ifBlank { null } }
    }

    val isGreeting: Boolean by lazy { tokens.all { it in GREETINGS || it in FUNCTION_WORDS } }

    private val opensWithQuestion: Boolean by lazy {
        QUESTION_STARTS.any { start -> tokens.take(start.size) == start } ||
            (tokens.firstOrNull() == "che" && tokens.any { it in ASKED_OF_OTHERS })
    }

    val isQuestion: Boolean by lazy {
        '?' in text || asksBack || tokens.take(3).any { it in QUESTION_WORDS } || opensWithQuestion
    }

    /** Opens with a question word or a verb that asks: "Quando mi chiamate?", "Posso…?". */
    val startsAsQuestion: Boolean by lazy {
        tokens.firstOrNull() in QUESTION_WORDS || opensWithQuestion
    }

    /**
     * Whether the part of the sentence that holds [words] is negative: "Venerdì non posso, facciamo
     * sabato" says yes to sabato, whatever stands before the comma.
     */
    fun isNegativeNear(words: Set<String>): Boolean {
        val near = tokens.indices.filter { tokens[it] in words }.mapTo(HashSet()) { clause[it] }
        if (near.isEmpty()) return isNegative
        return tokens.indices.any { clause[it] in near && (denied[it] || tokens[it] in BAD_WORDS || tokens[it] in BAD_NEWS) }
    }

    companion object {
        private val WORD = Regex("[\\p{L}\\p{N}]+(?:['’])?|[,;.!?:—]")
        private val UNMARKED_QUESTIONS = setOf("quanto", "quanta", "quanti", "quante", "quando", "dove", "chi", "quale", "quali")
        private val YOU_CHOOSE = setOf("vuoi", "vuole", "volete", "preferisci", "preferisce", "capita", "serve", "posso", "possibile")
        val DENIERS = setOf("non", "mai", "senza", "neanche", "nemmeno", "neppure", "nessun", "nessuna", "nessuno", "niente")

        /** They turn down what comes after them, like a "non". */
        private val HATERS = setOf("odio", "detesto")

        /** After a "non", these turn down what was named before it: "il cinema non mi piace", "venerdì non posso". */
        private val REFUSING_VERBS = setOf("piace", "piacciono", "va", "vanno", "posso", "possiamo", "voglio", "vogliamo", "interessa", "interessano", "convince", "sopporto")
        private val TOO = setOf("troppo", "troppa")
        private val NEW_SENTENCE = setOf("ho", "sono", "mi", "abito", "vorrei", "voglio", "prendo", "lavoro", "studio")
        private val SUBORDINATE = setOf("che", "se", "quando", "dove", "come", "perche", "di", "chi", "cui", "non", "ci", "ne", "io", "il", "un", "del", "al")
        private val CHOOSERS = setOf("meglio", "facciamo", "preferisco", "preferirei", "piuttosto", "invece", "anzi")
        private val CLAUSE_BREAKS = setOf("ma", "pero", "anzi", "invece", "preferisco", "tuttavia", "perche", "quindi")

        /** A "non" that denies nothing: a suggestion, enthusiasm, "not only", "no problem". */
        private val FRIENDLY = listOf(
            listOf("non", "vedo", "l", "ora"), listOf("non", "solo"), listOf("non", "soltanto"), listOf("non", "male"),
            listOf("non", "ce", "problema"), listOf("non", "c", "e", "problema"), listOf("non", "e", "un", "problema"),
            listOf("non", "c", "e", "di", "che"),
        )

        private val WEEKDAYS = setOf("lunedi", "martedi", "mercoledi", "giovedi", "venerdi", "sabato", "domenica")

        /** "Venerdì lavoro", "venerdì no": the day is taken, without any "non". */
        private val BUSY = setOf("no", "lavoro", "impegno", "impegni", "occupato", "occupata")

        private val JOINING = setOf("e", "ed", "o", "ne")

        /** "Venerdì lavoro, ma dopo le sei va bene": taken for a part of the day only. */
        private val PARTLY = setOf("dopo", "fino", "sera", "libero", "libera", "non")

        private val BAD_WORDS = setOf(
            "male", "brutto", "brutta", "brutti", "brutte", "pessimo", "pessima", "orribile", "terribile", "cattivo", "cattiva",
            "freddo", "fredda", "salato", "salata", "bruciato", "bruciata", "rotto", "rotta", "sbagliato", "sbagliata", "triste",
            "purtroppo", "schifo", "disgustoso", "disgustosa", "peggio", "peggiore",
        )

        private val GREETINGS = setOf("ciao", "buongiorno", "buonasera", "salve", "scusi", "scusa", "senta", "senti", "grazie", "favore", "piacere", "pronto")

        private val BAD_NEWS = setOf(
            "morto", "morta", "morti", "vedovo", "vedova", "disoccupato", "disoccupata", "licenziato", "licenziata", "malato", "malata",
            "ospedale", "incidente", "operato", "operata", "separato", "separata", "divorziato", "divorziata", "funerale",
        )

        /** "Lavoro in un ospedale" is a job, not a misfortune. */
        private val HOSPITAL_WORK = setOf("infermiere", "infermiera", "infermieri", "medico", "dottore", "dottoressa", "chirurgo", "turno", "turni", "ostetrica")

        private val AGREEMENTS = listOf(listOf("va", "bene"), listOf("volentieri"), listOf("ci", "penso", "io"), listOf("d", "accordo"), listOf("figurati"))
        private val ASKING_BACK = listOf(listOf("e", "tu"), listOf("ma", "tu"), listOf("e", "a", "te"), listOf("e", "voi"))
        private val ASKING_BACK_POLITELY = listOf(listOf("e", "lei"), listOf("ma", "lei"), listOf("secondo", "te"), listOf("secondo", "lei"))

        /** Everyday ways to say a plainer thing the scenes listen for. */
        private val EVERYDAY = listOf(
            // First what a recogniser, or a quick thumb, spells another way.
            "daccordo" to "d'accordo",
            "(?:tutt[o']? ?)?apposto" to "tutto a posto",
            "c'è(?= (?:l'h|l'av|n'è|la f(?:accio|ai|acciamo|ate|anno|aremo)(?!\\p{L})))" to "ce",
            "non ce la (?:faccio|fo)" to "non posso",
            "ci (?:sta|sto|stiamo)" to "sì va bene",
            "vabb[eè]'?" to "va bene",
            "(?<!cosa )fai tu|vedi tu|fate voi" to "decidi tu",
            "faccia lei" to "decida lei",
            "(?:sono )?(?:molto |troppo )?incasinat[oa]" to "ho impegni, sono occupato",
            "un casino" to "molti impegni",
            "mi sa" to "penso",
        ).map { (said, plain) -> Regex("(?<!\\p{L})(?:$said)(?!\\p{L})", RegexOption.IGNORE_CASE) to plain }

        /** Recognisers write "alle 7", "10:30" and "2 gusti"; the scenes listen for words. */
        private fun plain(text: String): String {
            val spelled = ItalianNumbers.spellOut(FiguresHeard.everyday(text)).first()
            return EVERYDAY.fold(spelled.replace('’', '\'')) { t, (said, plain) -> said.replace(t, plain) }
        }

        private val YES_NO = setOf("sì", "si", "no", "certo", "forse", "ok", "okay")

        private val FUNCTION_WORDS = setOf(
            "il", "lo", "la", "l", "i", "gli", "le", "un", "uno", "una", "di", "a", "da", "in", "con", "su", "per", "tra", "fra",
            "del", "della", "dei", "delle", "degli", "dello", "al", "alla", "ai", "alle", "agli", "allo", "dal", "dalla", "dai", "nel", "nella",
            "nei", "nelle", "sul", "sulla", "sui", "sulle", "e", "ed", "o", "ma", "pero", "anche", "che", "chi", "cui", "se", "non", "no", "si",
            "io", "tu", "lui", "lei", "noi", "voi", "loro", "mi", "ti", "ci", "vi", "ne", "me", "te", "mio", "mia", "miei", "mie", "tuo", "tua",
            "suo", "sua", "sono", "sei", "siamo", "ho", "hai", "ha", "hanno", "abbiamo", "questo", "questa", "quello", "quella", "come", "dove",
            "quando", "perche", "cosa", "molto", "piu", "meno", "poi", "allora", "ecco", "credo", "penso", "secondo", "vorrei", "c", "d", "dell",
            "avete", "siete", "era", "posso", "puo", "puoi",
        )

        private val ENGLISH_WORDS = setOf(
            "the", "is", "are", "am", "was", "were", "have", "has", "had", "do", "does", "did", "not", "don", "you", "he", "she", "we", "they", "it",
            "my", "your", "and", "but", "or", "of", "to", "at", "on", "for", "with", "this", "that", "what", "how", "why", "when", "where", "who",
            "want", "like", "would", "could", "can", "please", "thanks", "thank", "yes", "know", "think", "because", "need", "much", "say",
        )

        private val QUESTION_WORDS = setOf("quanto", "quanta", "quanti", "quante", "quando", "dove", "come", "qual", "quale", "quali", "chi", "cosa", "dov")
        private val QUESTION_STARTS = listOf(
            listOf("posso"), listOf("possiamo"), listOf("potrei"), listOf("avete"), listOf("ha"), listOf("hai"), listOf("puo"), listOf("puoi"),
            listOf("c", "e"), listOf("ci", "sono"), listOf("si", "puo"), listOf("e", "possibile"), listOf("che", "cosa"), listOf("a", "che", "ora"),
            listOf("non", "c", "e"), listOf("non", "ci", "sono"), listOf("non", "avete"), listOf("accettate"), listOf("con", "chi"),
            listOf("perche", "vuole"), listOf("perche", "vuoi"), listOf("perche", "me", "lo"), listOf("mi", "puo"), listOf("mi", "puoi"),
        )

        /** "Che gusti avete" asks; "che bel bambino" does not. */
        private val ASKED_OF_OTHERS = setOf("avete", "hai", "ha", "costa", "consigli", "consiglia")

        fun of(said: String): Heard {
            val text = plain(said)
            val tokens = ArrayList<String>()
            val breakBefore = HashSet<Int>()
            WORD.findAll(text).forEach { m ->
                if (m.value.length == 1 && !m.value[0].isLetterOrDigit()) {
                    breakBefore += tokens.size
                } else {
                    tokens += IntentMatch.tokens(m.value)
                }
            }
            var clause = 0
            val clauses = tokens.mapIndexed { i, word ->
                if (i in breakBefore || word in CLAUSE_BREAKS || startsClause(tokens, i)) ++clause else clause
            }
            return Heard(text, tokens, markDenied(tokens, clauses), clauses)
        }

        /**
         * The phone's own recogniser writes no commas, so "sabato non posso facciamo domenica" has to
         * be cut where a new sentence plainly starts.
         */
        private fun startsClause(tokens: List<String>, i: Int): Boolean {
            if (i == 0) return false
            val before = tokens[i - 1]
            return when (tokens[i]) {
                in CHOOSERS, "decidi", "decida", "scegli", "scelga" -> before != "non"
                "anche" -> tokens.getOrNull(i + 1) == "se"
                // "Non è che non voglia, è che mi vergogno": the real reason comes after the second "è che".
                "e" -> tokens.getOrNull(i + 1) == "che" && before != "non" && "non" in tokens.subList(0, i)
                "solo" -> tokens.getOrNull(i + 1) == "che"
                // "Venerdì lavoro sabato va bene": the second day opens a thought of its own.
                in WEEKDAYS -> tokens.subList(0, i).let { said -> said.any { it in WEEKDAYS } && (said.indexOfLast { it in WEEKDAYS } + 1..said.lastIndex).any { busyAt(said, it) } }
                in NEW_SENTENCE -> before !in SUBORDINATE && tokens.subList(0, i).lastIndexOf("non").let { it >= 0 && i - it >= 3 }
                else -> false
            }
        }

        /** "Lavoro", "ho un impegno", "ho da fare"; "possiamo fare" is a plan. */
        private fun busyAt(tokens: List<String>, i: Int): Boolean =
            tokens[i] in BUSY || (tokens[i] == "fare" && tokens.getOrNull(i - 1) == "da")

        /** What is said of the weekday at [i]: the words up to the next day, unless the two go together ("venerdì e sabato"). */
        private fun saidOfDay(tokens: List<String>, clauses: List<Int>, i: Int): List<Int> {
            val rest = (i + 1..tokens.lastIndex).takeWhile { clauses[it] == clauses[i] }
            val next = rest.firstOrNull { tokens[it] in WEEKDAYS && tokens[it - 1] !in JOINING }
            return if (next == null) rest else rest.takeWhile { it < next }
        }

        private fun markDenied(tokens: List<String>, clauses: List<Int>): List<Boolean> {
            var denying = false
            // Where a "non mi piace" stands at the end, it speaks of what was named before it in the same clause.
            val turnedDown = HashSet<Int>()
            tokens.forEachIndexed { i, word ->
                val verb = (i + 1..minOf(i + 2, tokens.lastIndex)).firstOrNull { tokens[it] in REFUSING_VERBS && clauses[it] == clauses[i] }
                val closes = verb != null && (verb == tokens.lastIndex || clauses[verb + 1] != clauses[i])
                // "Il cinema è troppo caro" is no vote for the cinema.
                if (word in TOO && tokens.indices.none { tokens[it] == "non" && clauses[it] == clauses[i] }) {
                    turnedDown += tokens.indices.filter { it < i - 1 && clauses[it] == clauses[i] }
                }
                if (word == "non" && closes) turnedDown += tokens.indices.filter { it < i && clauses[it] == clauses[i] }
            }
            tokens.forEachIndexed { i, word ->
                if (word in WEEKDAYS) {
                    val rest = saidOfDay(tokens, clauses, i)
                    if (rest.any { busyAt(tokens, it) } && rest.none { tokens[it] in PARTLY }) turnedDown += i
                }
            }
            return tokens.mapIndexed { i, word ->
                if (i > 0 && clauses[i] != clauses[i - 1]) denying = false
                if (word in DENIERS) {
                    val suggestion = word == "non" && i > 0 && tokens[i - 1] == "perche"
                    val friendly = FRIENDLY.any { it.size <= tokens.size - i && tokens.subList(i, i + it.size) == it }
                    if (!suggestion && !friendly) denying = true
                    false
                } else if (word in HATERS) {
                    denying = true
                    false
                } else {
                    denying || i in turnedDown
                }
            }
        }
    }
}
