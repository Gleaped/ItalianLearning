package com.gleaped.italianlearning.domain.conversation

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
) {
    val isEmpty: Boolean get() = tokens.isEmpty()

    /** The words said and not denied. */
    val affirmed: List<String> by lazy { tokens.filterIndexed { i, _ -> !denied[i] } }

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
    val isNegative: Boolean by lazy { denied.any { it } || affirmed.any { it in BAD_WORDS } }

    /** "No", "no, mai": a plain no, which needs no example. */
    val isRefusal: Boolean by lazy { isNegative || tokens.firstOrNull() == "no" }

    val isQuestion: Boolean by lazy {
        '?' in text || tokens.take(3).any { it in QUESTION_WORDS } || QUESTION_STARTS.any { start -> tokens.take(start.size) == start }
    }

    companion object {
        private val WORD = Regex("[\\p{L}\\p{N}]+(?:['’])?|[,;.!?:—]")
        private val DENIERS = setOf("non", "mai", "senza", "neanche", "nemmeno", "neppure", "nessun", "nessuna", "nessuno", "niente")
        private val CLAUSE_BREAKS = setOf("ma", "pero", "anzi", "invece", "preferisco", "tuttavia", "perche", "quindi")

        /** A "non" that denies nothing: a suggestion, enthusiasm, "not only", "no problem". */
        private val FRIENDLY = listOf(
            listOf("non", "vedo", "l", "ora"), listOf("non", "solo"), listOf("non", "soltanto"), listOf("non", "male"),
            listOf("non", "ce", "problema"), listOf("non", "c", "e", "problema"), listOf("non", "e", "un", "problema"),
            listOf("non", "c", "e", "di", "che"),
        )

        private val BAD_WORDS = setOf(
            "male", "brutto", "brutta", "brutti", "brutte", "pessimo", "pessima", "orribile", "terribile", "cattivo", "cattiva",
            "freddo", "fredda", "salato", "salata", "bruciato", "bruciata", "rotto", "rotta", "sbagliato", "sbagliata", "triste",
            "purtroppo", "schifo", "disgustoso", "disgustosa", "peggio", "peggiore",
        )

        private val FUNCTION_WORDS = setOf(
            "il", "lo", "la", "l", "i", "gli", "le", "un", "uno", "una", "di", "a", "da", "in", "con", "su", "per", "tra", "fra",
            "del", "della", "dei", "delle", "degli", "dello", "al", "alla", "ai", "alle", "agli", "allo", "dal", "dalla", "dai", "nel", "nella",
            "nei", "nelle", "sul", "sulla", "sui", "sulle", "e", "ed", "o", "ma", "pero", "anche", "che", "chi", "cui", "se", "non", "no", "si",
            "io", "tu", "lui", "lei", "noi", "voi", "loro", "mi", "ti", "ci", "vi", "ne", "me", "te", "mio", "mia", "miei", "mie", "tuo", "tua",
            "suo", "sua", "sono", "sei", "siamo", "ho", "hai", "ha", "hanno", "abbiamo", "questo", "questa", "quello", "quella", "come", "dove",
            "quando", "perche", "cosa", "molto", "piu", "meno", "poi", "allora", "ecco", "credo", "penso", "secondo", "vorrei", "c", "d", "dell",
        )

        private val ENGLISH_WORDS = setOf(
            "the", "is", "are", "am", "was", "were", "have", "has", "had", "do", "does", "did", "not", "don", "you", "he", "she", "we", "they", "it",
            "my", "your", "and", "but", "or", "of", "to", "at", "on", "for", "with", "this", "that", "what", "how", "why", "when", "where", "who",
            "want", "like", "would", "could", "can", "please", "thanks", "thank", "yes", "know", "think", "because", "need", "much", "say",
        )

        private val QUESTION_WORDS = setOf("quanto", "quanta", "quanti", "quante", "quando", "dove", "come", "quale", "quali", "chi", "cosa")
        private val QUESTION_STARTS = listOf(
            listOf("posso"), listOf("possiamo"), listOf("potrei"), listOf("avete"), listOf("ha"), listOf("hai"), listOf("puo"), listOf("puoi"),
            listOf("c", "e"), listOf("ci", "sono"), listOf("si", "puo"), listOf("e", "possibile"), listOf("che", "cosa"), listOf("a", "che", "ora"),
        )

        fun of(text: String): Heard {
            val tokens = ArrayList<String>()
            val breakBefore = HashSet<Int>()
            WORD.findAll(text).forEach { m ->
                if (m.value.length == 1 && !m.value[0].isLetterOrDigit()) {
                    breakBefore += tokens.size
                } else {
                    tokens += IntentMatch.tokens(m.value)
                }
            }
            return Heard(text, tokens, markDenied(tokens, breakBefore))
        }

        private fun markDenied(tokens: List<String>, breakBefore: Set<Int>): List<Boolean> {
            var denying = false
            return tokens.mapIndexed { i, word ->
                if (i in breakBefore || word in CLAUSE_BREAKS) denying = false
                if (word in DENIERS) {
                    val suggestion = word == "non" && i > 0 && tokens[i - 1] == "perche"
                    val friendly = FRIENDLY.any { it.size <= tokens.size - i && tokens.subList(i, i + it.size) == it }
                    if (!suggestion && !friendly) denying = true
                    false
                } else {
                    denying
                }
            }
        }
    }
}
