package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.feedback.ErrorKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class StepKind { REVIEW, LESSON, TEXT, WEAK, DRILL, MIX, EXAM, SPEAK, TALK, LISTEN }

/**
 * One step of the guided session. Review opens the deck, a drill or a conversation opens its own
 * screen at [route], and every other step runs in the lesson player as [unitId]/[lessonId].
 */
@Serializable
data class SessionStep(
    val kind: StepKind,
    val label: String,
    val minutes: Int,
    val unitId: String = "",
    val lessonId: String = "",
    val route: String = "",
    /** The conversation scene, for [StepKind.TALK]. */
    val scene: String = "",
    /** The most cards this [StepKind.REVIEW] shows; 0 for the day's usual number. */
    val cards: Int = 0,
) {
    /** The name without what [about] says already: "Al bar", not "Conversazione: Al bar". */
    val title: String get() = PREFIXES.firstOrNull { label.startsWith(it) }?.let { label.removePrefix(it) } ?: label

    /** What the step is, in two or three English words: "Trappole" alone tells a learner nothing. */
    val about: String get() = when (kind) {
        StepKind.REVIEW -> "Word cards"
        StepKind.LESSON -> if (unitId.startsWith("celi-")) "Exam practice" else "Lesson"
        StepKind.TEXT -> when {
            label.startsWith(LISTEN_PREFIX) -> "Listening"
            label.startsWith(READ_PREFIX) -> "Reading"
            else -> "The story goes on"
        }
        StepKind.WEAK -> "Questions you missed"
        StepKind.MIX -> "Questions from older lessons"
        StepKind.EXAM -> "Exam practice"
        StepKind.SPEAK -> if (route == DayPlan.VOICE_ROUTE) "Record yourself again and compare" else "Say it aloud"
        StepKind.TALK -> "Conversation"
        StepKind.LISTEN -> "Hands-free"
        StepKind.DRILL -> DailyDrill.entries.firstOrNull { it.route == route }?.english ?: OWN_WORDS[route] ?: "A quick drill"
    }

    companion object {
        const val READ_PREFIX = "Leggi: "
        const val LISTEN_PREFIX = "Ascolta: "
        const val TALK_PREFIX = "Conversazione: "
        private val PREFIXES = listOf(READ_PREFIX, LISTEN_PREFIX, TALK_PREFIX)
        private val OWN_WORDS = mapOf(
            "fluency" to "One story, told three times",
            "diary" to "A few lines about your day",
            "asking" to "You ask, they answer",
            "describe" to "Describe a word you don't have",
            "interpret" to "Speak for a friend who has no Italian",
            "company" to "Two Italians talk, and you among them",
            "retell" to "Hear a message and pass it on",
            "call" to "The phone rings: only a voice",
            "argue" to "Hold the other opinion: a reason, an example, sì però",
            "moves" to "Steer the talk: agree, break in, take your leave",
            "rapid" to "Change sentences at speed",
            "own-sentence" to "Words you know, in your own sentences",
            "bivio" to "A story in which you decide what happens",
            "pensieri" to "Think in Italian about what is around you",
            "fornelli" to "Cook an Italian dish from spoken steps",
            "letter" to "Somebody is waiting for your answer",
            "own-story" to "Tell your own story again",
            "reactions" to "React to what people tell you",
            DayPlan.REAL_ROUTE to "A podcast, the radio or a series",
            DayPlan.NEWS_ROUTE to "Today's news in plain Italian",
            DayPlan.VOICE_NOTES_ROUTE to "A voice message, and what it wants from you",
            DayPlan.EAR_TEST_ROUTE to "How much of real speech you catch",
            DayPlan.TABLE_ROUTE to "The family at Sunday lunch",
            DayPlan.DRAMA_ROUTE to "The next episode, only for the ear",
            "dictogloss" to "Hear a text, write it back",
        )
    }
}

/** The Palestra drills that take turns as the session's short drill, one a day. Routes match the app's navigation. */
enum class DailyDrill(val label: String, val route: String, val english: String) {
    TRAPS("Trappole", "traps", "False friends"),
    PRONOUNS("Pronomi", "pronouns", "Pronouns"),
    NUMBERS("Numeri al volo", "numbers", "Numbers by ear"),
    PREPOSITIONS("Preposizioni", "prepositions", "Prepositions"),
    VERBS("Coniuga", "verbs", "Verb forms"),
    FORMAL("Dare del Lei", "formal", "Polite forms"),
    CONNECTORS("Connettivi", "connectors", "Linking words"),
    COLLOCATIONS("Collocazioni", "collocations", "Words that go together"),
    FAMILIES("Famiglie di parole", "families", "Word families"),
    EARS("Orecchio", "ears", "Telling sounds apart"),
    LIVE("Dal vivo", "live", "Real talk, with real noise"),
    SMALL("Parole piccole", "small", "The little words that vanish"),
    SPOKEN("Come dicono davvero", "spoken", "What people really say"),
    SIGNS("Cartelli e bollette", "signs", "Signs, tickets and bills"),
    ;

    companion object {
        /** Today's drill: they rotate, so over a week every one comes round (interleaved practice). */
        fun forDay(epochDay: Long): DailyDrill = entries[Math.floorMod(epochDay, entries.size.toLong()).toInt()]

        /** The drill that trains the skill behind a kind of mistake, where there is one. */
        fun forError(kind: ErrorKind?): DailyDrill? = when (kind) {
            ErrorKind.PREPOSITION, ErrorKind.ARTICLE -> PREPOSITIONS
            ErrorKind.ENDING -> VERBS
            ErrorKind.WORD_ORDER -> PRONOUNS
            ErrorKind.WORD_CHOICE -> TRAPS
            else -> null
        }

        /** The A1 units that teach the present of regular verbs, and the first prepositions. */
        private const val A1_VERBS = "a1-04"
        private const val A1_PREPOSITIONS = "a1-06"

        /** The drills a learner at [level] can already do; at A1 two more open with their unit ([unitDone]); pronouns, connectors and the formal Lei need B1 grammar. */
        fun suited(level: String, unitDone: (String) -> Boolean = { false }): Set<DailyDrill> = when (level) {
            "A1" -> setOfNotNull(NUMBERS, EARS, LIVE, SMALL, SIGNS, VERBS.takeIf { unitDone(A1_VERBS) }, PREPOSITIONS.takeIf { unitDone(A1_PREPOSITIONS) })
            "A2" -> setOf(TRAPS, NUMBERS, VERBS, PREPOSITIONS, COLLOCATIONS, FAMILIES, EARS, LIVE, SMALL, SIGNS)
            else -> entries.toSet()
        }

        /** Items due again before a drill's memory outranks the rotation. */
        const val REVISIT_MIN = 3

        /**
         * Today's drill, adapted: on even [round]s the one that targets the learner's commonest recent mistake
         * (if a drill trains it), or else the one with the most items due again ([revisit], at least
         * [REVISIT_MIN]); on odd ones the next of the others, so every drill comes up and none twice running.
         * [round] is the number of sessions done.
         */
        fun choose(round: Long, topError: ErrorKind?, revisit: Map<DailyDrill, Int> = emptyMap(), allowed: Set<DailyDrill> = entries.toSet()): DailyDrill {
            val wanted = forError(topError)?.takeIf { it in allowed }
                ?: revisit.filter { it.value >= REVISIT_MIN && it.key in allowed }.maxWithOrNull(compareBy<Map.Entry<DailyDrill, Int>> { it.value }.thenBy { -it.key.ordinal })?.key
            if (wanted != null && round % 2 == 0L) return wanted
            val others = (allowed - setOfNotNull(wanted)).ifEmpty { allowed }.sorted()
            // The same turns of the plan never have a drill, so each time through starts some places further on:
            // a number of them that shares no divisor with the number of drills, or some would never come up.
            val step = (5L..11L).first { s -> (2..s).none { s % it == 0L && others.size % it == 0L } }
            val turn = Math.floorMod(round, DayPlan.TURNS.toLong())
            val at = (if (wanted == null) turn else turn / 2) + Math.floorDiv(round, DayPlan.TURNS.toLong()) * step
            return others[Math.floorMod(at, others.size.toLong()).toInt()]
        }
    }
}

/** What a list of steps has in common, whoever put it together ([DayPlan] or a revisit chain). */
object GuidedSession {
    fun minutes(steps: List<SessionStep>): Int = steps.sumOf { it.minutes }

    /** Drills in a revisit chain, at most. */
    const val REVISIT_DRILLS = 4

    /**
     * "Ripassa tutto": one drill after another, every Palestra drill with items due again, most due
     * first, so spaced practice is one tap instead of a tour of the Palestra. Each round takes its
     * due items first. About a minute for every three items, at least two and at most five a drill.
     */
    fun revisit(due: Map<DailyDrill, Int>): List<SessionStep> =
        due.filterValues { it > 0 }.entries
            .sortedWith(compareByDescending<Map.Entry<DailyDrill, Int>> { it.value }.thenBy { it.key.ordinal })
            .take(REVISIT_DRILLS)
            .map { (drill, n) -> SessionStep(StepKind.DRILL, drill.label, ((n + 2) / 3).coerceIn(2, 5), route = drill.route) }
}

/** A guided session under way: its steps and the one being done now. */
@Serializable
data class ActiveSession(
    val steps: List<SessionStep>,
    val index: Int = 0,
    /** True for the day's session, which marks the day done; false for a Palestra revisit chain. */
    val daily: Boolean = true,
    /** The steps that were done rather than skipped. */
    val completed: Set<Int> = emptySet(),
    val log: SessionLog = SessionLog(),
    /** Something was answered, said or rated, even if no step was finished: the day counts. */
    val touched: Boolean = false,
) {
    val current: SessionStep? get() = steps.getOrNull(index)
    val finished: Boolean get() = index >= steps.size

    /** Every step was done. */
    val whole: Boolean get() = completed.size == steps.size

    fun advance(skipped: Boolean = false): ActiveSession =
        if (finished) this else copy(index = index + 1, completed = if (skipped) completed else completed + index)

    /** True when the lesson player is showing the current step. */
    fun isCurrentLesson(unitId: String, lessonId: String): Boolean =
        current?.let { it.unitId.isNotEmpty() && it.unitId == unitId && it.lessonId == lessonId } == true

    /** True when the drill or conversation screen at [route] is the current step. */
    fun isCurrentDrill(route: String?): Boolean = current?.let { it.route.isNotEmpty() && it.route == route } == true

    /** Radio and In cammino in place of the plan: the day counts, and the plan waits where it was. */
    val outAndAbout: Boolean get() = steps.isNotEmpty() && steps.all { it.kind == StepKind.LISTEN }

    val onReview: Boolean get() = current?.kind == StepKind.REVIEW
}

/** The day's session as text, so a phone call or a closed app does not lose the place in it. */
object SessionSave {
    @Serializable
    private data class Saved(val epochDay: Long, val session: ActiveSession)

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(session: ActiveSession, epochDay: Long): String = json.encodeToString(Saved.serializer(), Saved(epochDay, session))

    /** The saved session when it is from [today] and not over; null for an older, finished or damaged one. */
    fun decode(raw: String?, today: Long): ActiveSession? {
        if (raw.isNullOrBlank()) return null
        val saved = runCatching { json.decodeFromString(Saved.serializer(), raw) }.getOrNull() ?: return null
        return saved.session.takeIf { saved.epochDay == today && it.steps.isNotEmpty() && !it.finished }
    }
}
