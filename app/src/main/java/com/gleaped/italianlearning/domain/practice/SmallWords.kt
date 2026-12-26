package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.srs.CoreWord
import java.text.Normalizer
import kotlin.random.Random

/**
 * A sentence with a stretch of small words to fill in by ear: [gap] is their place in [text]. [clip] is the
 * recording of a real person saying it, in assets/voices/real; without it one of the app's voices speaks.
 */
data class SmallGap(val id: String, val level: String, val text: String, val gap: IntRange, val clip: String? = null) {
    val answer: String get() = text.substring(gap)
    val before: String get() = text.substring(0, gap.first)
    val after: String get() = text.substring(gap.last + 1)
    val words: Int get() = SmallWords.words(answer).size
}

enum class SmallVerdict {
    RIGHT,
    /** Written another way that sounds the same (lo for l'ho): the ear did its work, the spelling is shown. */
    SAME_SOUND,
    WRONG,
}

/**
 * "Parole piccole": articles, prepositions, pronouns and short forms of essere and avere carry the grammar of a
 * sentence and are the first thing to vanish when Italians speak fast. The sentence is heard quicker and quicker, and
 * the learner writes only them. The sentences are its own, those of the core words, and from B1 on some
 * that real people recorded. Pure Kotlin.
 */
object SmallWords {
    const val ROUND = 10

    /** How many of a round are said by real people, where there are any for the level. */
    const val REAL = 3
    val SPEEDS = listOf(0.95f, 1.05f, 1.15f, 1.25f, 1.35f)

    /** Sentences caught at the first hearing before it gets quicker. */
    const val STEP_UP = 5

    /** Up to which place in the list of core words, and how many words long, a sentence suits each level. */
    private val REACH = listOf(Triple("A1", 600, 7), Triple("A2", 1500, 9), Triple("B1", 3000, 12), Triple("B2", 4500, 15), Triple("C1", Int.MAX_VALUE, 20))

    private val ARTICLES = "il lo la i gli le un uno una un' l' gl'"
    private val PREPOSITIONS = "di a da in con su per tra fra del dello della dei degli delle dell' al allo alla ai agli alle all' " +
        "dal dallo dalla dai dagli dalle dall' nel nello nella nei negli nelle nell' sul sullo sulla sui sugli sulle sull' col d'"
    private val PRONOUNS = "mi ti si ci vi ne me te ce ve se glielo gliela glieli gliele gliene gliel' m' t' s' c' v' n' che chi"
    private val VERBS = "è ho ha hai era sono hanno c'è"
    private val OTHERS = "e ed ma o non se come più anche"
    private val SMALL = listOf(ARTICLES, PREPOSITIONS, PRONOUNS, VERBS, OTHERS).flatMap { it.split(' ') }.toSet()

    /** Those worth hearing for themselves; a stretch needs one of them that is not only a linking word. */
    private val TELLING = listOf(ARTICLES, PREPOSITIONS, PRONOUNS, VERBS).flatMap { it.split(' ') }.toSet()

    /** The pronouns that lean on the verb: the hardest to hear and the most useful to catch. */
    private val LEANING = (PRONOUNS.split(' ') - setOf("che", "chi")).toSet()

    private val WORD = Regex("""\p{L}+['’]?""")

    fun words(text: String): List<String> = WORD.findAll(text).map { it.value }.toList()

    /** Whether [word], as written in a text, is one of them: "dell'acqua" is not. */
    fun isSmall(word: String): Boolean = words(word).let { it.isNotEmpty() && it.all { w -> plain(w) in SMALL } }

    private fun plain(word: String) = word.lowercase().replace('’', '\'')

    /** The sentences that have a stretch worth asking for, each at the lowest level it suits. */
    fun gaps(core: List<CoreWord>): List<SmallGap> = core.mapIndexedNotNull { rank, w ->
        val text = w.example
        // A question and its answer are said by two people, with a pause where the ear can rest.
        if (SpeakableText.quickTurns(text).size > 1) return@mapIndexedNotNull null
        val length = words(text).size
        val level = REACH.firstOrNull { rank < it.second && length <= it.third }?.first ?: return@mapIndexedNotNull null
        val gap = stretch(text, longest = if (level == "A1") 1 else if (level == "A2") 2 else 4) ?: return@mapIndexedNotNull null
        SmallGap("${w.lemma}/${w.pos}", level, text, gap)
    }.distinctBy { it.text }

    /**
     * The sentences written for this drill (assets/practice/piccole.txt), where several small words come together,
     * or those real people say (voci.txt), which name their clip between level and sentence.
     */
    fun parse(text: String): List<SmallGap> = text.lineSequence().mapNotNull { raw ->
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#")) return@mapNotNull null
        val marked = line.substringAfterLast('|').trim()
        val clip = line.split('|').takeIf { it.size > 2 }?.get(1)?.trim()
        val from = marked.indexOf('[')
        val to = marked.indexOf(']')
        if (from < 0 || to < from) return@mapNotNull null
        val said = marked.replace("[", "").replace("]", "")
        SmallGap(said, line.substringBefore('|').trim(), said, from until to - 1, clip)
    }.toList()

    /** The place in [text] of the run of small words that is hardest to hear, at most [longest] words long. */
    fun stretch(text: String, longest: Int): IntRange? {
        val all = WORD.findAll(text).toList()
        if (all.size < 4) return null
        val runs = ArrayList<List<MatchResult>>()
        var run = ArrayList<MatchResult>()
        all.forEachIndexed { i, m ->
            val joined = run.isEmpty() || text.substring(run.last().range.last + 1, m.range.first).all { it == ' ' }
            if (!joined) {
                runs += run
                run = ArrayList()
            }
            if (plain(m.value) in SMALL) {
                run.add(m)
            } else {
                runs += run
                run = ArrayList()
            }
            if (i == all.lastIndex) runs += run
        }
        return runs.flatMap { r ->
            r.indices.flatMap { from -> (from until minOf(r.size, from + longest)).map { to -> r.subList(from, to + 1) } }
        }.filter { part ->
            val said = part.map { plain(it.value) }
            said.any { it in TELLING } &&
                // An elided word is one sound with the next: a gap may not end between them.
                (!said.last().endsWith("'") || said.size == 1 && longest == 1) &&
                (part.first().range.first == 0 || text[part.first().range.first - 1] !in "'’") &&
                // The first word is said with force; a gap there is no training.
                part.first() !== all.first() &&
                weight(said) >= if (longest > 2) HARD else 0
        }.maxByOrNull { part -> weight(part.map { plain(it.value) }) }?.let { it.first().range.first..it.last().range.last }
    }

    /** From B1 on a gap is more than one article that grammar alone would fill in. */
    private const val HARD = 5

    private fun weight(said: List<String>): Int = said.sumOf { w ->
        when {
            w in LEANING -> 4
            w.endsWith("'") -> 3
            w in TELLING -> 2
            else -> 1
        } + (if (said.size > 1) 1 else 0)
    }

    fun judge(typed: String, gap: SmallGap): SmallVerdict {
        val said = letters(typed)
        val right = letters(gap.answer)
        return when {
            said == right -> SmallVerdict.RIGHT
            said.isNotEmpty() && sound(typed) == sound(gap.answer) -> SmallVerdict.SAME_SOUND
            else -> SmallVerdict.WRONG
        }
    }

    /** The words as written, whatever the capitals, the spaces around an apostrophe and its shape. */
    private fun letters(text: String) =
        text.trim().lowercase().replace('’', '\'').replace(Regex("""\s*'\s*"""), "'").replace(Regex("[^\\p{L}' ]"), "").replace(Regex("\\s+"), " ").trim()

    /** How it sounds: no spaces, no accents, and h only where it changes the sound (che, ghi). */
    private fun sound(text: String) =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).filter { it in 'a'..'z' }.replace(Regex("(?<![cg])h"), "")

    /** Up after [STEP_UP] caught at the first hearing, down after a miss; one that took more hearings changes nothing. */
    fun next(ladder: LiveLadder, right: Boolean, hearings: Int): LiveLadder = when {
        !right -> LiveLadder((ladder.stage - 1).coerceAtLeast(1))
        hearings > 1 -> ladder
        ladder.streak + 1 < STEP_UP -> ladder.copy(streak = ladder.streak + 1)
        else -> LiveLadder((ladder.stage + 1).coerceAtMost(SPEEDS.size))
    }

    /**
     * Sentences due again first, then new ones at the learner's [level] and the one below: [REAL] said by real people, a
     * woman and a man in turn, then half and half from those [written] for the drill, while there are any the learner
     * has not heard, and from the core words.
     */
    fun round(
        written: List<SmallGap>,
        core: List<SmallGap>,
        level: String,
        states: Map<String, ItemMemory>,
        today: Long,
        random: Random = Random.Default,
        real: List<SmallGap> = emptyList(),
    ): List<SmallGap> {
        val levels = REACH.map { it.first }
        val own = levels.indexOf(level).coerceAtLeast(0)
        val near = levels.subList((own - 1).coerceAtLeast(0), own + 1)
        val crowded = written.filter { it.level in near && it.id !in states }.shuffled(random)
        val easy = core.filter { it.level in near }.shuffled(random)
        val mixed = ArrayList<SmallGap>()
        val people = real.filter { it.level in near && it.id !in states }.shuffled(random).groupBy { it.clip?.first() }.values.shuffled(random)
        for (i in 0 until REAL) people.getOrNull(i % people.size.coerceAtLeast(1))?.getOrNull(i / people.size)?.let { mixed += it }
        for (i in 0 until maxOf(crowded.size, easy.size)) {
            crowded.getOrNull(i)?.let { mixed += it }
            easy.getOrNull(i)?.let { mixed += it }
        }
        // What was missed once comes back even after the learner has moved on.
        val met = (written + core + real).filter { it.id in states }
        return DrillMemory.pick((mixed + met).distinctBy { it.id }, { it.id }, states, today, ROUND, random)
    }

    /** What the small words are made of or stand for, for the ones that hide something. */
    fun note(gap: SmallGap): String? {
        val said = words(gap.answer).map(::plain)
        NOTES.firstOrNull { (keys, _) -> said.any { it in keys } }?.let { return it.second }
        return when {
            said.zipWithNext().any { (a, b) -> a == "se" && b in AFTER_SE } -> "Before la, lo, ne, the little si becomes se: se la prende, se ne va. It is not the se that means if."
            said.any { it in LEANING } && said.size > 1 -> "The little pronouns have no stress of their own. They lean on the next word, and vowels that meet melt together."
            else -> null
        }
    }

    private val AFTER_SE = setOf("la", "lo", "le", "li", "ne", "l'", "n'")

    private val NOTES: List<Pair<Set<String>, String>> = listOf(
        setOf("gliel'") to "«Gliel'» is gli or le (to him, to her) with lo or la, cut before a vowel. Said as one word with the verb.",
        setOf("glielo", "gliela", "glieli", "gliele", "gliene") to "«Glielo», «gliela», «gliene»: to him or to her, and the thing, in one word.",
        setOf("me", "te", "ce", "ve") to "Before lo, la, li, le and ne, the pronouns mi, ti, ci, vi become me, te, ce, ve.",
        setOf("ne") to "«Ne» is light but it counts: of it, of them, about it.",
        setOf("c'") to "«C'è» and «c'era» are ci with essere: there is, there was. It sounds like one word, cè.",
        setOf("l'") to "«L'» leans on the next word, so you hear one word: l'ho sounds exactly like lo, l'amica like lamica.",
        setOf("dell'", "all'", "dall'", "nell'", "sull'") to "Before a vowel the preposition and the article run into the next word: listen for the long l.",
        setOf("nel", "nello", "nella", "nei", "negli", "nelle") to "«Nel», «nella», «nei» are in with the article.",
        setOf("del", "dello", "della", "dei", "degli", "delle") to "«Del», «della», «dei» are di with the article: of the, or simply some.",
        setOf("sul", "sullo", "sulla", "sui", "sugli", "sulle") to "«Sul», «sulla», «sui» are su with the article: on the, about the.",
        setOf("dal", "dallo", "dalla", "dai", "dagli", "dalle") to "«Dal», «dalla», «dai» are da with the article: from the, at somebody's.",
        setOf("al", "allo", "alla", "ai", "agli", "alle") to "«Al», «alla», «ai» are a with the article. The double l is long: alla is not a la.",
    )
}
