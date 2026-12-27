package com.gleaped.italianlearning.domain.grading

import com.gleaped.italianlearning.domain.speech.ItalianNumbers
import com.gleaped.italianlearning.domain.speech.SpokenWords

/** Result of checking one answer. */
enum class Verdict { CORRECT, ALMOST, WRONG }

data class GradeResult(
    val verdict: Verdict,
    /** The accepted answer closest to what the learner wrote (shown as feedback). */
    val expected: String,
    val note: String? = null,
)

/**
 * Pure grading logic for every exercise type. No Android dependencies.
 */
object Grader {

    private val SUBJECT_PRONOUNS = setOf("io", "tu", "lui", "lei", "noi", "voi", "loro", "egli", "ella", "esso", "essa", "essi", "esse")

    const val ACCENT_NOTE = "Almost! Check the accents."
    const val APOSTROPHE_NOTE = "Almost! Check the apostrophe."
    const val FIGURES_NOTE = "Figures are fine here. Try saying the number in Italian, too."

    /** Sentences shorter than this get no spelling tolerance: in a short answer every letter is the point. */
    private const val MIN_WORDS_FOR_SLIP = 3
    private const val MIN_SLIP_WORD_LENGTH = 6
    private const val PROTECTED_ENDING = 3

    fun spellingNote(word: String) = "Almost! Check the spelling of “$word”."

    /**
     * Compares a typed answer with a list of accepted answers.
     *
     * With [allowSlip] (whole-sentence answers), one small typing slip in one longer word is
     * "almost" rather than wrong. A slip never touches the last three letters of the word,
     * because Italian endings carry the grammar being practised (parlano / parlino).
     */
    fun gradeTyped(
        input: String,
        accepted: List<String>,
        allowSlip: Boolean = false,
        /** What else counts as the same answer; see [SameAnswer]. */
        freedom: Freedom = Freedom.NONE,
        /** The sentence the learner was asked to change: handing it back is never "another way to say it". */
        unchanged: String? = null,
    ): GradeResult {
        val answers = accepted.filter { it.isNotBlank() }
        if (answers.isEmpty()) return GradeResult(Verdict.CORRECT, "")
        val user = AnswerNormalizer.normalize(input)
        if (user.isEmpty()) return GradeResult(Verdict.WRONG, answers.first())

        // 1. Exact after normalisation.
        val written = answers.map { AnswerNormalizer.normalize(it) }
        answers.getOrNull(written.indexOf(user))
            ?.let { return GradeResult(Verdict.CORRECT, it) }
        // 2. Punctuation-only differences are fine too.
        val userBare = AnswerNormalizer.withoutPunctuation(input)
        // The sentence handed back as it stood is not a fix, even when only punctuation was wrong ("qual'è").
        if (unchanged != null && AnswerNormalizer.normalize(unchanged) == user) return GradeResult(Verdict.WRONG, closest(input, answers))
        val bares = written.map { AnswerNormalizer.bare(it) }
        val bare = answers.filterIndexed { i, _ -> bares[i] == userBare }
        if (bare.isNotEmpty()) {
            // An apostrophe is spelling, not punctuation: "un amica" is a mistake teachers mark.
            val keys = AnswerDiff.words(input).map { it.key }
            val exact = if (freedom == Freedom.ENGLISH) bare.first() else bare.firstOrNull { a -> AnswerDiff.words(a).map { it.key } == keys }
            return if (exact != null) GradeResult(Verdict.CORRECT, exact) else GradeResult(Verdict.ALMOST, bare.first(), APOSTROPHE_NOTE)
        }
        // 3. Another way to write an accepted answer ("io vado" for "vado").
        // Not when the task is that very difference (the sentence to fix would pass as it stands).
        val strict = freedom == Freedom.NONE || (unchanged != null && answers.any { SameAnswer.match(unchanged, it, freedom) != null })
        val matcher = SameAnswer.matcher(input, freedom)
        val same = if (strict) emptyList() else answers.mapNotNull { a -> matcher(a)?.let { a to it } }
        same.firstOrNull { !it.second.accentsOff }?.let { (a, m) -> return GradeResult(Verdict.CORRECT, a, m.note) }
        // "Alle 7" for "alle sette" in a sentence, or the other way round. A number alone is asked for in words.
        if (freedom != Freedom.ENGLISH) sameInWords(input, answers)?.let { return GradeResult(Verdict.CORRECT, it, FIGURES_NOTE.takeIf { input.any(Char::isDigit) }) }
        // 4. Only accents differ -> almost.
        val userNoAccents = AnswerNormalizer.stripAccents(userBare)
        answers.getOrNull(bares.indexOfFirst { AnswerNormalizer.stripAccents(it) == userNoAccents })
            ?.let { return GradeResult(Verdict.ALMOST, it, ACCENT_NOTE) }
        same.firstOrNull()?.let { (a, _) -> return GradeResult(Verdict.ALMOST, a, ACCENT_NOTE) }
        // 5. One typing slip in a sentence -> almost.
        if (allowSlip) {
            for ((i, answer) in answers.withIndex()) {
                val word = slipWord(userBare, bares[i]) ?: continue
                return GradeResult(Verdict.ALMOST, answer, spellingNote(word))
            }
        }
        return GradeResult(Verdict.WRONG, closest(input, answers))
    }

    /** The answer that is the same sentence as [input] once the figures of both are read out; null when neither has any. */
    private fun sameInWords(input: String, answers: List<String>): String? {
        fun figures(text: String) = text.any { it in '0'..'9' }
        val typed = figures(input)
        val said by lazy { ItalianNumbers.spellOut(input).map { AnswerNormalizer.withoutPunctuation(it) } }
        return answers.firstOrNull { a ->
            (typed || figures(a)) && AnswerNormalizer.tokens(a).size >= MIN_WORDS_FOR_SLIP &&
                ItalianNumbers.spellOut(a).any { AnswerNormalizer.withoutPunctuation(it) in said }
        }
    }

    /**
     * A whole-sentence translation: [answers] are the course's own wordings, [also] other right ones.
     * A sentence that is only in [also] is right, and the course's wording comes back beside it. A wrong
     * one is put right with the course's wording, unless what the learner meant is much nearer to one in [also].
     */
    fun gradeTranslation(input: String, answers: List<String>, also: List<String>, freedom: Freedom): GradeResult {
        val own = gradeTyped(input, answers, allowSlip = true, freedom = freedom)
        if (also.isEmpty() || own.verdict == Verdict.CORRECT) return own
        val other = gradeTyped(input, also, allowSlip = true, freedom = freedom)
        return when {
            other.verdict == Verdict.CORRECT -> GradeResult(Verdict.CORRECT, closest(input, answers), other.note)
            own.verdict == Verdict.ALMOST -> own
            other.verdict == Verdict.ALMOST -> other
            AnswerDiff.of(input, other.expected).distance + 1 < AnswerDiff.of(input, own.expected).distance -> other
            else -> own
        }
    }

    /**
     * The accepted answer nearest to what the learner wrote, so the correction shows their own
     * sentence put right rather than a different one. The first (the usual wording) when none is near.
     */
    fun closest(input: String, answers: List<String>): String {
        if (answers.size < 2) return answers.firstOrNull().orEmpty()
        val diffs = answers.map { it to AnswerDiff.of(input, it) }
        val best = diffs.minByOrNull { it.second.distance } ?: return answers.first()
        if (best.second.changedShare > NEAR_SHARE) return answers.first()
        // "ti" is no nearer to "vi" than to "le": between little words the course's own order decides.
        val little = best.second.changes.all { c -> (c.given + c.expected).all { it.key.length <= LITTLE_WORD } }
        if (little) diffs.firstOrNull { it.second.sameShape(best.second) }?.let { return it.first }
        return best.first
    }

    /** Answers with more than this share of their words changed are not versions of the same sentence. */
    private const val NEAR_SHARE = 0.6
    private const val LITTLE_WORD = 3

    /**
     * The word of [expected] that [user] misspells, when the two sentences (already normalised,
     * words separated by single spaces) differ by exactly one slip in one word; otherwise null.
     */
    fun slipWord(user: String, expected: String): String? {
        val u = user.split(' ')
        val e = expected.split(' ')
        if (u.size != e.size || e.size < MIN_WORDS_FOR_SLIP) return null
        var slip: String? = null
        for (i in e.indices) {
            if (u[i] == e[i]) continue
            if (slip != null || !isSlip(u[i], e[i])) return null
            slip = e[i]
        }
        return slip
    }

    /** One letter wrong, missing, extra, or two neighbours swapped, away from the word's ending. */
    private fun isSlip(typed: String, word: String): Boolean {
        if (word.length < MIN_SLIP_WORD_LENGTH || typed.length < PROTECTED_ENDING) return false
        if (typed.takeLast(PROTECTED_ENDING) != word.takeLast(PROTECTED_ENDING)) return false
        return when (typed.length - word.length) {
            0 -> {
                val diffs = typed.indices.filter { typed[it] != word[it] }
                diffs.size == 1 ||
                    (diffs.size == 2 && diffs[1] == diffs[0] + 1 &&
                        typed[diffs[0]] == word[diffs[1]] && typed[diffs[1]] == word[diffs[0]])
            }
            1 -> oneInsertion(shorter = word, longer = typed)
            -1 -> oneInsertion(shorter = typed, longer = word)
            else -> false
        }
    }

    private fun oneInsertion(shorter: String, longer: String): Boolean {
        var i = 0
        while (i < shorter.length && shorter[i] == longer[i]) i++
        return shorter.substring(i) == longer.substring(i + 1)
    }

    /** Conjugation items: the learner may type the subject pronoun ("io ero"); it is stripped. */
    fun gradeConjugation(input: String, answer: String): GradeResult {
        val raw = gradeTyped(input, listOf(answer))
        if (raw.verdict == Verdict.CORRECT) return raw
        val stripped = gradeTyped(stripLeadingPronoun(input), listOf(answer))
        return if (stripped.verdict.ordinal < raw.verdict.ordinal) stripped else raw
    }

    fun stripLeadingPronoun(input: String): String {
        val trimmed = input.trim()
        val firstSpace = trimmed.indexOf(' ')
        if (firstSpace <= 0) return trimmed
        val first = trimmed.substring(0, firstSpace).trimEnd(',').lowercase()
        return if (first in SUBJECT_PRONOUNS) trimmed.substring(firstSpace + 1).trim() else trimmed
    }

    /** Sentence build: tiles are joined with spaces and compared ignoring punctuation. */
    fun gradeSentenceBuild(selectedTiles: List<String>, correctTiles: List<String>, accepted: List<String> = emptyList()): GradeResult {
        val expected = correctTiles.joinToString(" ")
        val user = selectedTiles.joinToString(" ")
        val order = AnswerNormalizer.withoutPunctuation(user)
        val match = (listOf(expected) + accepted).firstOrNull { AnswerNormalizer.withoutPunctuation(it).equals(order, ignoreCase = true) }
        return GradeResult(if (match != null) Verdict.CORRECT else Verdict.WRONG, match ?: expected)
    }

    fun gradeChoice(selected: Int, answer: Int, options: List<String>): GradeResult =
        GradeResult(
            if (selected == answer) Verdict.CORRECT else Verdict.WRONG,
            options.getOrElse(answer) { "" },
        )

    /** Combines several sub-results (conjugation rows, reading questions, roleplay turns). */
    fun combine(verdicts: List<Verdict>): Verdict = when {
        verdicts.isEmpty() -> Verdict.CORRECT
        verdicts.all { it == Verdict.CORRECT } -> Verdict.CORRECT
        verdicts.none { it == Verdict.WRONG } -> Verdict.ALMOST
        verdicts.count { it != Verdict.WRONG } * 2 >= verdicts.size -> Verdict.ALMOST
        else -> Verdict.WRONG
    }

    /** Match pairs: judged by the number of wrong attempts made before all pairs matched. */
    fun gradeMatchPairs(mistakes: Int): Verdict = when {
        mistakes <= 0 -> Verdict.CORRECT
        mistakes <= 2 -> Verdict.ALMOST
        else -> Verdict.WRONG
    }

    // ---- Speech ----

    /**
     * How much of the target sentence the recogniser heard, word by word: the same reckoning as
     * the underlined words, so the two always agree.
     */
    fun wordOverlap(heard: String, target: String): Double = SpokenWords.share(heard, target)

    fun overlapVerdict(score: Double): Verdict = when {
        score >= 0.8 -> Verdict.CORRECT
        score >= 0.5 -> Verdict.ALMOST
        else -> Verdict.WRONG
    }

    /** Best score across the recogniser's alternatives. */
    fun gradeSpeakRepeat(alternatives: List<String>, target: String): Pair<Verdict, Double> {
        val best = alternatives.maxOfOrNull { wordOverlap(it, target) } ?: 0.0
        return overlapVerdict(best) to best
    }

    /**
     * Whether a keyword (possibly several words, possibly with apostrophes like "c'era")
     * occurs in the response. Accent-insensitive. A single long word also matches by
     * stem, so "prenotare" accepts "prenotato". Where several words do the same job they are
     * written together, "penso che|secondo me", and one of them is enough.
     */
    fun containsKeyword(response: String, keyword: String): Boolean =
        keyword.split('|').any { containsPhrase(response, it) }

    private fun containsPhrase(response: String, keyword: String): Boolean {
        val words = AnswerNormalizer.tokens(response)
        val kw = AnswerNormalizer.tokens(keyword)
        if (kw.isEmpty()) return true
        if (words.size < kw.size) return false
        for (start in 0..(words.size - kw.size)) {
            var ok = true
            for (i in kw.indices) {
                val w = words[start + i]
                val k = kw[i]
                val isLast = i == kw.lastIndex
                val match = w == k || (isLast && k.length >= 6 && w.startsWith(k.dropLast(2)))
                if (!match) {
                    ok = false
                    break
                }
            }
            if (ok) return true
        }
        return false
    }

    /** An answer of this many words says something, whichever words it uses. */
    private const val OWN_WORDS = 5

    /** The suggested words as a learner reads them: "penso che / secondo me". */
    fun keywordLabel(keyword: String): String = keyword.split('|').take(LABEL_CHOICES).joinToString(" / ")
    private const val LABEL_CHOICES = 3

    /** Returns the keywords used and the verdict. */
    fun gradeKeywords(alternatives: List<String>, keywords: List<String>): Pair<Verdict, List<String>> {
        val responses = alternatives.filter { it.isNotBlank() }
        if (responses.isEmpty()) return Verdict.WRONG to emptyList()
        if (keywords.isEmpty()) return Verdict.CORRECT to emptyList()
        // Recognisers write "2 cornetti" for "due cornetti", so an answer is read with its numbers spelled out as well.
        val best = responses.flatMap { listOf(it) + ItalianNumbers.spellOut(it) }.distinct()
            .map { r -> keywords.filter { containsKeyword(r, it) } }
            .maxByOrNull { it.size }
            .orEmpty()
        val ratio = best.size.toDouble() / keywords.size
        val verdict = when {
            ratio >= 0.66 -> Verdict.CORRECT
            best.isNotEmpty() -> Verdict.ALMOST
            // A whole sentence of the learner's own is an answer, even without any of the suggested words.
            responses.any { AnswerNormalizer.tokens(it).size >= OWN_WORDS } -> Verdict.ALMOST
            else -> Verdict.WRONG
        }
        return verdict to best
    }

    /** Free writing is self-assessed against the checklist. */
    fun gradeFreeWrite(wordCount: Int, minWords: Int, checked: Int, checklistSize: Int): Verdict {
        if (wordCount < minWords) return Verdict.ALMOST
        if (checklistSize == 0) return Verdict.CORRECT
        return when {
            checked >= checklistSize -> Verdict.CORRECT
            checked * 2 >= checklistSize -> Verdict.ALMOST
            else -> Verdict.WRONG
        }
    }

    // ---- Congiuntivo-track types ----

    /**
     * choose_mood: the mood pick decides first; a wrong mood is wrong whatever the form.
     * With [forms] given, the typed form is graded like a conjugation answer.
     */
    fun gradeChooseMood(pickedMood: Int, answerMood: Int, typedForm: String?, forms: List<String>): GradeResult {
        if (pickedMood != answerMood) return GradeResult(Verdict.WRONG, forms.firstOrNull().orEmpty())
        if (forms.isEmpty() || typedForm == null) return GradeResult(Verdict.CORRECT, "")
        val results = forms.map { gradeConjugation(typedForm, it) }
        return results.minByOrNull { it.verdict.ordinal } ?: GradeResult(Verdict.WRONG, forms.first())
    }

    /** Splits a sentence into tappable tokens (whitespace-separated, punctuation kept). */
    fun triggerTokens(sentence: String): List<String> = sentence.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    private fun cleanToken(token: String): String =
        token.trim { !it.isLetterOrDigit() && it != '\'' && it != '’' }.lowercase()

    /** Token indexes that make up [trigger] in [sentence] (first whole-word match), or empty. */
    fun triggerSpan(sentence: String, trigger: String): IntRange? {
        val tokens = triggerTokens(sentence).map(::cleanToken)
        val want = triggerTokens(trigger).map(::cleanToken).filter { it.isNotEmpty() }
        if (want.isEmpty() || want.size > tokens.size) return null
        for (i in 0..tokens.size - want.size) {
            if (tokens.subList(i, i + want.size) == want) return i until i + want.size
        }
        return null
    }

    /** find_trigger: tapping any token of the trigger counts. */
    fun gradeFindTrigger(tappedIndex: Int, sentence: String, trigger: String): GradeResult {
        val span = triggerSpan(sentence, trigger)
        val ok = span != null && tappedIndex in span
        return GradeResult(if (ok) Verdict.CORRECT else Verdict.WRONG, trigger)
    }

    /** sort_buckets: per-item verdicts combined; [picks] holds a bucket index (or -1) per item. */
    fun gradeSortBuckets(picks: List<Int>, answers: List<Int>): Pair<Verdict, List<Boolean>> {
        val correct = answers.mapIndexed { i, a -> picks.getOrNull(i) == a }
        val verdict = when (correct.count { !it }) {
            0 -> Verdict.CORRECT
            1 -> if (answers.size >= 4) Verdict.ALMOST else Verdict.WRONG
            else -> Verdict.WRONG
        }
        return verdict to correct
    }
}
