package com.gleaped.italianlearning.domain.conversation

import kotlin.random.Random

/**
 * Runs one [Scenario]: says the partner's lines, works out which answer the learner gave,
 * remembers slots, repairs like a real person and moves on when the learner is stuck.
 * No Android and no network, so every rule here is unit-tested. One instance is one scene.
 */
class ConversationEngine(
    val scenario: Scenario,
    private val random: Random = Random.Default,
    private val lines: PartnerLines = PartnerLines(),
    /** Whether an optional line can be spoken in the partner's own voice; lines that cannot are left out. */
    private val canSay: (String) -> Boolean = { true },
    /** The learner has finished this scene before, so the partner greets someone they know. */
    private val metBefore: Boolean = false,
) {
    private val states = scenario.states.associateBy { it.id }

    var current: ConvState = states.getValue(scenario.start)
        private set

    /** What the learner has said that a slot remembers, e.g. dish to "il tiramisù". */
    val slots: MutableMap<String, String> = linkedMapOf()

    private var firstTry = 0

    /** Turns that answered what was asked, on whatever try, and turns the scene could only take as they came. */
    private var placed = 0
    private var unplaced = 0
    private val saidBefore = HashSet<List<String>>()
    private var neededHelp = 0
    private var passedOver = 0
    private var triesHere = 0
    /** Model answers of the questions that needed help, each with the question. */
    private val stuckAt = LinkedHashMap<String, String>()
    private val slips = ArrayList<SecondGo>()
    private var wellSaid: String? = null
    private val manVoice = scenario.partnerVoice != "woman"
    private var asidesHere = 0
    private var followedUpHere = false
    private var followUps = 0
    private var goalSeen = current.goal
    private var lastSaid = ""

    /** What the partner said on coming to this point, not the "Scusa, non ho capito" after it. */
    private var question = ""
    private val lastChoice = HashMap<String, Int>()
    private val found = LinkedHashMap<String, Correction>()

    val ended: Boolean get() = current.end

    /** The partner's opening line. */
    fun open(): Response {
        val greeting = if (metBefore) optional(scenario.again, "again") else null
        val line = greeting?.also {
            lastSaid = it
            question = it
        } ?: say(current)
        return Response(listOf(line), Response.Kind.MATCHED, ended = current.end)
    }

    /**
     * The learner answered with [alternatives], the recogniser's guesses (best first) or the typed text.
     * [skipped] means the learner gave up on this turn, which counts as stuck at once.
     */
    fun respond(alternatives: List<String>, skipped: Boolean = false): Response {
        val guesses = alternatives.map { Heard.of(it) }.filterNot { it.isEmpty }.take(MAX_GUESSES)
        val corrections = alternatives.firstOrNull()?.let { LearnerErrors.find(it) }.orEmpty()
            .also { list ->
                val new = list.filter { found.putIfAbsent(it.id, it) == null }
                if (new.isNotEmpty()) {
                    slips += SecondGo(question, new.joinToString(", ") { it.said }, SayAgain.repaired(alternatives.first(), new), new.first().better, manVoice)
                }
            }
        if (skipped || guesses.isEmpty()) return notUnderstood(guesses, skipped, corrections)

        // Asking about the language itself comes before anything the words could match.
        askedAbout(alternatives.first())?.let { (kind, word) ->
            return Response(listOfNotNull(optional(lines.howToSay, "how")), kind, corrections, asked = word)
        }
        // A polite request to say it again beats any answer that merely contains "per favore".
        if (asksToRepeat(guesses)) return Response(listOf(lastSaid), Response.Kind.REPEAT, corrections, slow = true)

        // "In che senso?": the same question again in other words.
        if (says(guesses.first(), CLARIFY_REQUESTS)) {
            pick(current.reprompt, "p:${current.id}")?.let { line ->
                lastSaid = fill(line)
                return Response(listOf(lastSaid), Response.Kind.REPEAT, corrections, hint = current.hint, slow = true)
            }
        }

        val hit = bestBranch(guesses)
        // "Ciao, come stai?" is a question anyone can answer.
        if (HOW_ARE_YOU.containsMatchIn(guesses.first().text)) {
            optional(lines.wellThanks, "well")?.let { answer ->
                if (hit != null && !hit.denied) return goOn(hit, corrections, first = answer)
                if (asidesHere++ < MAX_ASIDES) return Response(listOf(answer) + shortQuestion(), Response.Kind.ANSWERED, corrections)
            }
        }
        // A question of the learner's own, unless it is just what this moment is waiting for.
        answerTo(guesses, hit)?.let { answer ->
            // "Di Londra, e tu?": the answer counts, and so does the question.
            answeredBeforeAsking(guesses.first())?.let { (next, understood) -> return enter(next, listOf(answer), corrections, guesses.first(), understood) }
            val next = current.otherwise?.takeIf { current.invitesQuestions }?.let { states[it] }
            if (next != null) return enter(next, listOf(answer), corrections, guesses.first(), understood = false)
            if (asidesHere++ < MAX_ASIDES) return Response(listOf(answer) + shortQuestion(), Response.Kind.ANSWERED, corrections)
        }
        if (hit == null || hit.denied || onlyStalls(hit)) aside(guesses, corrections)?.let { return it }
        if (hit != null) {
            // Nor is anyone who says goodbye asked for more.
            val leaving = states.getValue(hit.branch.next).end
            if (current.open && tooShort(hit.heard) && !leaving && !hit.heard.isRefusal && !hit.heard.isAgreement) followUp(corrections)?.let { return it }
            return goOn(hit, corrections)
        }
        // "Come si chiama?" "Sì.": not an answer, so the question is asked again.
        if (current.anything && '?' !in guesses.first().text && !guesses.first().isEnglish && !guesses.first().isBareYesNo) {
            current.otherwise?.let { states[it] }?.let { return enter(it, emptyList(), corrections, guesses.first(), understood = false) }
        }
        if (current.open) {
            val answer = guesses.firstOrNull { it.isItalian && (!tooShort(it) || (followedUpHere && it.contentWords > 0)) }
            val next = current.otherwise?.let { states[it] }
            if (answer != null && next != null) return accept(answer, next, corrections)
            if (guesses.any { it.isItalian && it.contentWords > 0 }) followUp(corrections)?.let { return it }
        }
        return notUnderstood(guesses, skipped, corrections)
    }

    /** The help for the current moment, for a learner who asks for it. */
    fun help(): Pair<String?, String?> = current.hint to current.model?.let { fill(it) }

    fun debrief(): Debrief = Debrief(
        goalReached = goalSeen && placed >= MIN_PLACED && placed * 2 >= placed + unplaced + passedOver,
        understood = firstTry,
        uncounted = unplaced,
        missed = neededHelp + passedOver,
        corrections = found.values.toList(),
        practise = stuckAt.keys.toList(),
        secondGoes = (slips + stuckAt.map { (model, question) -> SecondGo(question, null, model, null, manVoice) }).filter { it.question.isNotBlank() }.take(MAX_SECOND_GOES),
        wellSaid = wellSaid,
        phrases = scenario.phrases,
    )

    // ------------------------------------------------------------------ turns

    /** The answer was understood through [hit]: react to it, after [first], and go to the next moment. */
    private fun goOn(hit: Hit, corrections: List<Correction>, first: String? = null): Response {
        val branch = hit.branch
        branch.capture?.let { name -> capture(name, hit.heard)?.let { slots[name] = it } }
        val reply = pick(branch.reply, "r:${current.id}:${branch.next}")?.let { fill(it) }
        val reaction = when {
            reply == null -> null
            // The branch listens for exactly this no ("non ho programmi"), so its reply was written for it.
            !hit.denied && expectsThisNo(hit) -> reply
            hit.heard.isBadNews && PRAISE.containsMatchIn(reply) -> optional(lines.sorry, "sorry") ?: optional(lines.neutral, "neutral")
            // Never "Mi fa piacere!" to someone who did not like it.
            hit.denied -> optional(lines.neutral, "neutral")
            hit.heard.isNegativeNear(hit.words) && PRAISE.containsMatchIn(reply) -> optional(lines.neutral, "neutral")
            else -> reply
        }
        return enter(states.getValue(branch.next), listOfNotNull(first, reaction), corrections, hit.heard, understood = true)
    }

    private fun expectsThisNo(hit: Hit): Boolean = hit.branch.match.any { pattern ->
        IntentMatch.tokens(pattern).any { it in Heard.DENIERS } && IntentMatch.score(hit.heard.tokens, pattern) > 0
    }

    /** A real answer to an open question that no branch lists. */
    private fun accept(answer: Heard, next: ConvState, corrections: List<Correction>): Response {
        val options = when {
            answer.isBadNews -> lines.sorry
            // Not "Interessante": the partner cannot know whether it is.
            else -> lines.neutral
        }
        return enter(next, listOfNotNull(optional(options, "interest")), corrections, answer, understood = false, dropDoubleReaction = true)
    }

    /**
     * On to [next]. [understood] says whether [answer] was what this moment listens for. Anything else is let through
     * all the same, since it may be a fine answer nobody thought of, but it earns nothing; nor does the same sentence twice.
     */
    private fun enter(
        next: ConvState,
        reaction: List<String>,
        corrections: List<Correction>,
        answer: Heard,
        understood: Boolean,
        dropDoubleReaction: Boolean = false,
    ): Response {
        val repeated = !saidBefore.add(answer.tokens) && answer.tokens.size >= REPEAT_WORDS
        if (understood && !repeated) {
            placed++
            if (triesHere == 0) firstTry++ else neededHelp++
            if (triesHere == 0 && corrections.isEmpty() && answer.tokens.size in maxOf(WELL_SAID_WORDS, wellSaid?.split(' ')?.size?.plus(1) ?: 0)..WELL_SAID_MAX) {
                wellSaid = answer.text.trim()
            }
        } else {
            unplaced++
        }
        moveTo(next)
        val line = say(next)
        // "Capisco. Capisco. Su quali basi…" sounds like a machine: a next line that reacts by itself is enough.
        val kept = if (dropDoubleReaction && REACTS.containsMatchIn(line)) emptyList() else reaction
        return Response(kept + line, Response.Kind.MATCHED, corrections, ended = next.end)
    }

    private fun moveTo(next: ConvState) {
        current = next
        triesHere = 0
        asidesHere = 0
        followedUpHere = false
        if (next.goal) goalSeen = true
    }

    /** "Non lo so" is not a "no", even where the scene listens for "non", unless the scene lists it as an answer. */
    private fun onlyStalls(hit: Hit): Boolean {
        val stalls = DONT_KNOW + WAIT_REQUESTS
        return hit.heard.tokens.size <= SHORT_STALL && says(hit.heard, stalls) && hit.branch.match.none { it in stalls }
    }

    private fun tooShort(heard: Heard): Boolean = heard.contentWords < current.minContent && (heard.contentWords < 2 || heard.tokens.size < current.minContent + 2)

    /** Asks for a little more, once per moment and at most [MAX_FOLLOW_UPS] times per scene. */
    private fun followUp(corrections: List<Correction>): Response? {
        if (followedUpHere || followUps >= MAX_FOLLOW_UPS) return null
        val line = optional(current.followUp.ifEmpty { lines.followUp }, "f:${current.id}") ?: return null
        followedUpHere = true
        followUps++
        return Response(listOf(line), Response.Kind.FOLLOW_UP, corrections)
    }

    /** Where the scene goes when the learner answered and then asked something in the same breath; null when they only asked. */
    private fun answeredBeforeAsking(heard: Heard): Pair<ConvState, Boolean>? {
        val said = heard.beforeQuestion?.let { Heard.of(it) } ?: return null
        if (said.isQuestion || said.isGreeting) return null
        bestBranch(listOf(said))?.takeIf { !it.denied }?.let { return states.getValue(it.branch.next) to true }
        return current.otherwise.takeIf { (current.open || current.anything) && said.contentWords > 0 }?.let { states[it] }?.let { it to false }
    }

    /** The partner's answer when the learner asked something the scene knows about. */
    private fun answerTo(guesses: List<Heard>, hit: Hit?): String? {
        val faq = scenario.faq.firstOrNull { f -> guesses.any { g -> (g.isQuestion || hit == null) && IntentMatch.best(g.tokens, f.match) > 0 } }
        // "Quanto costa?" when the bill is on the table is an answer the scene expects, not an aside.
        if (faq != null && !current.invitesQuestions && hit != null && !hit.denied) {
            val asked = faq.match.flatMap(IntentMatch::tokens).filterTo(HashSet()) { it.length > 2 }
            // "Quanto costa un panino?" is still a question, though the scene listens for "panino".
            val score = guesses.maxOf { IntentMatch.best(it.tokens, faq.match) }
            if (hit.words.size >= score && hit.branch.match.flatMap(IntentMatch::tokens).any { it in asked }) return null
        }
        return faq?.let { pick(it.say, "q:${it.match.first()}") }
    }

    /** "Non saprei, forse girerei il mondo" is an answer to an open question, whatever it starts with. */
    private fun triesAnyway(heard: Heard): Boolean {
        val stall = DONT_KNOW.flatMap(IntentMatch::tokens).toSet()
        return current.open && heard.tokens.count { it.length >= 4 && it !in stall } >= 2
    }

    /** Turns that are not an answer: a question, "un momento", "non lo so". Null when it is none of these. */
    private fun aside(guesses: List<Heard>, corrections: List<Correction>): Response? {
        if (asidesHere >= MAX_ASIDES) return null
        val heard = guesses.first()
        val response = when {
            heard.tokens.size <= SHORT_ASIDE && says(heard, WAIT_REQUESTS) ->
                Response(listOfNotNull(optional(lines.wait, "wait")), Response.Kind.WAIT, corrections)
            heard.tokens.size <= SHORT_ASIDE && says(heard, DONT_KNOW) && !triesAnyway(heard) -> Response(
                listOfNotNull(optional(lines.noProblem, "noProblem")) + shortQuestion(), Response.Kind.WAIT, corrections,
                hint = current.hint, model = current.model?.let { fill(it) }, slow = true,
            )
            // An open question may be answered with "Forse il mare?", but not with "Quando mi chiamate?".
            heard.asksBack || (heard.asksUnmarked && !current.open) || ('?' in heard.text && heard.isItalian && (!current.open || heard.startsAsQuestion)) -> Response(
                listOfNotNull(optional(lines.dontKnow, "dontKnow")) + shortQuestion(), Response.Kind.ANSWERED, corrections,
            )
            else -> null
        }
        if (response != null) asidesHere++
        return response
    }

    private fun lastQuestion(): List<String> = listOf(lastSaid).filter { it.isNotBlank() }

    /** After a question answered, back to the partner's own: in few words where the scene has them, not the whole speech again. */
    private fun shortQuestion(): List<String> {
        if (lastSaid.count { it in ".?!" } < 2) return lastQuestion()
        val short = current.reprompt.filter { '?' in it && !APOLOGY.containsMatchIn(it) }
        return pick(short, "p:${current.id}")?.let { listOf(fill(it)) } ?: lastQuestion()
    }

    private fun notUnderstood(guesses: List<Heard>, skipped: Boolean, corrections: List<Correction>): Response {
        triesHere = if (skipped) MAX_TRIES else triesHere + 1
        if (triesHere >= HELP_FROM) current.model?.let { stuckAt.putIfAbsent(fill(it), question) }
        val otherwise = current.otherwise?.let { states[it] }
        if (triesHere >= MAX_TRIES && otherwise != null) {
            passedOver++
            moveTo(otherwise)
            val bridge = if (skipped) null else optional(lines.moveOn, "moveOn")
            return Response(listOfNotNull(bridge) + say(otherwise), Response.Kind.MOVED_ON, corrections, ended = otherwise.end)
        }
        val english = guesses.firstOrNull()?.isEnglish == true
        val repair = (if (english) optional(lines.inItalian, "english") else null)
            ?: pick(current.reprompt, "p:${current.id}")?.let { fill(it) }
            ?: DEFAULT_REPROMPT
        if (!english) lastSaid = repair
        // From the second miss on, or at once after an answer in English, the help is on the screen.
        val stuck = english || triesHere >= HELP_FROM
        return Response(
            listOf(repair), Response.Kind.REPAIR, corrections,
            hint = if (stuck) current.hint else null,
            model = if (stuck) current.model?.let { fill(it) } else null,
            slow = true,
        )
    }

    // ------------------------------------------------------------------ understanding

    /** [denied]: the learner said the opposite of what the branch looks for. */
    private class Hit(val branch: Branch, val heard: Heard, val words: Set<String>, val named: Boolean, val denied: Boolean) {
        val score: Double get() = words.sumOf { if (it in POLITE) 0.1 else 1.0 }
    }

    /**
     * The branch most of whose words were said; the author's order breaks ties. A branch matched only
     * by denied words ("non sono puntuale") is used when nothing else fits, and never fills a slot.
     */
    private fun bestBranch(guesses: List<Heard>): Hit? {
        for (heard in guesses) {
            val hits = current.expect.mapNotNull { b ->
                val words = wordsFor(heard, b.match)
                if (words.isEmpty()) return@mapNotNull null
                // Naming the thing itself ("un cappuccino") says more than any number of polite words.
                val names = b.capture?.let { capture(it, heard) } != null
                Hit(b, heard, words, names, denied = false)
            }
            // "Sono figlio unico" names a figlio, but the branch that accounts for "unico" too understood more.
            hits.maxByOrNull { h ->
                val outdone = hits.any { it !== h && it.words.size > h.words.size && it.words.containsAll(h.words) }
                h.score + (if (h.named && !outdone) NAMED else 0.0) + (if (h.words.any { it in h.heard.chosen }) CHOSEN else 0.0) +
                    if (saidYesTo(h)) YES_TO else 0.0
            }?.let { return it }
        }
        for (heard in guesses) {
            current.expect.firstOrNull { it.capture == null && IntentMatch.best(heard.tokens, it.match) > 0 }
                ?.let { return Hit(it, heard, emptySet(), named = false, denied = true) }
        }
        return null
    }

    /** "Domani non posso, sabato sì": Saturday is the answer. */
    private fun saidYesTo(hit: Hit): Boolean {
        val said = hit.heard.tokens
        return said.size > 2 && said.last() == "si" && said[said.size - 2] in hit.words
    }

    /** The different words of the answer the [patterns] account for, denied words left out. */
    private fun wordsFor(heard: Heard, patterns: List<String>): Set<String> {
        val used = HashSet<String>()
        for (pattern in patterns) {
            val words = IntentMatch.tokens(pattern)
            // In a pattern that is itself a denial ("non posso"), what follows the "non" must be what was denied:
            // "due giorni li posso fare, ma non di più" is no "non posso".
            val no = words.indexOfFirst { it in Heard.DENIERS }
            val matched = words.mapIndexed { i, w ->
                val pool = if (no < 0) heard.affirmed else if (i > no) heard.deniedWords else heard.tokens
                pool.firstOrNull { IntentMatch.wordMatches(it, w) }
            }
            if (matched.isNotEmpty() && matched.none { it == null }) matched.forEach { used += it!! }
        }
        return used
    }

    private fun capture(name: String, heard: Heard): String? {
        val options = scenario.slots[name].orEmpty()
        return captureFrom(options, heard.chosen) ?: captureFrom(options, heard.affirmed)
    }

    private fun captureFrom(options: List<String>, heard: List<String>): String? =
        options.map { it to IntentMatch.score(heard, it) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
            // "un tè" is remembered from "vorrei del tè" too: the noun is what counts.
            ?: options.firstOrNull { o -> IntentMatch.tokens(o).lastOrNull()?.let { noun -> heard.any { IntentMatch.wordMatches(it, noun) } } == true }

    private fun matchesAny(heard: Heard, patterns: List<String>): Boolean = IntentMatch.best(heard.tokens, patterns) > 0

    /** Word for word, unlike [matchesAny]: "aspetto" is not "aspetta", and says something else. */
    private fun says(heard: Heard, phrases: List<String>): Boolean = phrases.any { heard.tokens.containsAll(IntentMatch.tokens(it)) }

    /**
     * Word for word too: "la connessione è molto lenta" does not ask the partner to slow down, and
     * "non ho capito il finale" is an opinion, so the vaguer requests count only when little else is said.
     * "Un'altra volta" turns down a coffee where the scene listens for it, and "al primo piano" is a floor.
     */
    private fun asksToRepeat(guesses: List<Heard>): Boolean = guesses.any { heard ->
        says(heard, REPEAT_REQUESTS) || (heard.tokens.size <= SHORT_ASIDE && !isAnswerHere(heard) &&
            (says(heard, SHORT_REPEAT_REQUESTS) || ("piano" in heard.tokens && heard.tokens.all { it in SLOWLY_PLEASE })))
    }

    /** Whether this moment lists one of the vaguer repeat requests among its own answers, and it was said. */
    private fun isAnswerHere(heard: Heard): Boolean = current.expect.any { b ->
        b.match.any { it in SHORT_REPEAT_REQUESTS && says(heard, listOf(it)) }
    }

    /** "Come si dice receipt?" and "che cosa significa scontrino?": what is asked, and the word. */
    private fun askedAbout(text: String): Pair<Response.Kind, String>? {
        HOW_TO_SAY.find(text)?.let { return Response.Kind.HOW_TO_SAY to it.groupValues[1].trim() }
        MEANING.find(text)?.takeIf { it.groupValues[1].isNotEmpty() || text.trimEnd().endsWith('?') }?.let { return Response.Kind.MEANING to it.groupValues[2].trim() }
        return null
    }

    // ------------------------------------------------------------------ lines

    /** One of the general [options] that can be spoken in the partner's voice, or null when none can. */
    private fun optional(options: List<String>, key: String): String? = pick(options.filter(canSay), "o:$key")

    /** A line of the partner for [state], with slots filled; remembered for a request to repeat. */
    private fun say(state: ConvState): String {
        val line = fill(pick(state.say, "s:${state.id}").orEmpty())
        lastSaid = line
        question = line
        return line
    }

    /** A variant that is not the one used last time for [key], when there is a choice. */
    private fun pick(options: List<String>, key: String): String? {
        if (options.isEmpty()) return null
        if (options.size == 1) return options[0]
        val last = lastChoice[key]
        val candidates = options.indices.filter { it != last }
        val index = candidates[random.nextInt(candidates.size)]
        lastChoice[key] = index
        return options[index]
    }

    /** Fills `{slot}` and `{slot|default}` from what the learner has said so far. */
    fun fill(text: String): String = SLOT.replace(text) { m ->
        slots[m.groupValues[1]] ?: m.groupValues[2]
    }.replace(Regex("\\s+"), " ").replace(Regex("\\s+([,.;:!?])"), "$1").trim()
        .replaceFirstChar { it.uppercase() }

    companion object {
        /** Misses after which the partner moves on. */
        const val MAX_TRIES = 3

        /** The miss from which the help is shown. */
        private const val HELP_FROM = 2
        private const val MAX_GUESSES = 3
        private const val MAX_SECOND_GOES = 4

        /** An answer worth quoting at the end has at least so many words, and few enough to read at a glance. */
        private const val WELL_SAID_WORDS = 5
        private const val WELL_SAID_MAX = 18
        private const val MAX_FOLLOW_UPS = 2

        /** Answers that fit, at least, for a scene's goal to count as reached. */
        private const val MIN_PLACED = 2

        /** "Sì, grazie" may come twice; a whole sentence said twice answers only once. */
        private const val REPEAT_WORDS = 3
        private const val MAX_ASIDES = 3
        private const val SHORT_ASIDE = 6
        private const val SHORT_STALL = 4
        private const val NAMED = 5.0
        private const val CHOSEN = 0.5
        private const val YES_TO = 2.0
        private val POLITE = setOf("vorrei", "prendo", "per", "favore", "grazie", "si", "bene", "va", "ma", "io")
        const val DEFAULT_REPROMPT = "Come, scusi?"
        private val SLOT = Regex("\\{(\\w+)(?:\\|([^}]*))?\\}")
        private val PRAISE = Regex("piacere|ottim|perfett|benissimo|molto bene|meno male|interessante|hai fatto bene|che fortuna|un sogno|invidia|bello|bella|grande|brav", RegexOption.IGNORE_CASE)
        private val APOLOGY = Regex("scus|capito|^come|sentito", RegexOption.IGNORE_CASE)
        private val REACTS = Regex("^(?:interessante|capisco|bene|benissimo|va bene|molto bene|piacere|grazie|perfetto|certo|sì|ah|però|ottimo)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val HOW_TO_SAY = Regex("come\\s+si\\s+dice\\s+[\"“«]?(.+?)[\"”»]?(?:\\s+in\\s+italiano)?\\s*[?.!]*$", RegexOption.IGNORE_CASE)
        private val MEANING = Regex("((?:che\\s+)?cosa\\s+|che\\s+)?(?:significa|vuol\\s+dire|vuole\\s+dire)\\s+[\"“«]?(.+?)[\"”»]?\\s*[?.!]*$", RegexOption.IGNORE_CASE)
        private val HOW_ARE_YOU = Regex("(?<!\\p{L})come (?:stai|sta|va)(?:\\s+(?:tu|lei|oggi|signora|signore))?\\s*(?:[,?.!]|$)", RegexOption.IGNORE_CASE)
        private val REPEAT_REQUESTS = listOf(
            "può ripetere", "puoi ripetere", "ripeti", "ripeta", "ripetere", "ripetermi", "ripeterlo", "ripeterla", "più piano", "più lentamente",
        )
        private val SHORT_REPEAT_REQUESTS = listOf("non ho capito", "lentamente", "un'altra volta", "ancora una volta", "come scusi", "come scusa")
        private val SLOWLY_PLEASE = IntentMatch.tokens(
            "piano più un po' per favore grazie scusi scusa può puoi potrebbe parlare parli parla piacere"
        ).toSet()
        private val WAIT_REQUESTS = listOf(
            "un momento", "un attimo", "aspetti", "aspetta", "mi faccia pensare", "fammi pensare", "ci devo pensare", "ci penso un attimo",
        )
        private val CLARIFY_REQUESTS = listOf("in che senso", "cosa vuole sapere", "cosa vuoi sapere", "cosa intende", "cosa intendi", "cosa vuole dire", "cosa vuoi dire")
        private val DONT_KNOW = listOf("non lo so", "non so", "non saprei", "boh", "non so cosa dire", "non so come dire", "non ne ho idea", "non mi ricordo", "non ricordo")
    }
}
