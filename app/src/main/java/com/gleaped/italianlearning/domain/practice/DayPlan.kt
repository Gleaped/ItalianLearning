package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.conversation.Scenario
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.srs.ReviewLoad
import kotlinx.serialization.Serializable

/** How much time the learner has today. */
enum class SessionLength(val label: String, val minutes: Int) {
    SHORT("Breve", 8),
    NORMAL("Normale", 15),
    FULL("Completa", 25),
    ;

    companion object {
        /** After this many days away, the short session is offered first. */
        const val LONG_GAP_DAYS = 7

        fun of(id: String?): SessionLength = entries.firstOrNull { it.name == id } ?: NORMAL

        /** After this many days away, the first session starts with somebody to talk to and few cards. */
        const val BREAK_DAYS = 4

        /** The length selected when Today opens: the last choice, or the short one after a long time away. */
        fun suggested(last: SessionLength, daysAway: Int): SessionLength = if (daysAway >= LONG_GAP_DAYS) SHORT else last
    }
}

/** A lesson, text or scene the plan can offer. */
data class PlanItem(val id: String, val title: String, val minutes: Int, val unitId: String = "", val series: String = "")

/** What there is to do today. */
data class DayInput(
    /** Sessions finished so far: what alternates goes by this, so nobody who skips days gets the same thing every time. */
    val round: Int,
    /** The level being studied, e.g. "A2". */
    val level: String,
    val reviewReady: Int = 0,
    val lesson: PlanItem? = null,
    /** A lesson added to a unit finished long ago. */
    val addedLesson: PlanItem? = null,
    /** The next episode of a serial story. */
    val story: PlanItem? = null,
    val reading: PlanItem? = null,
    val listening: PlanItem? = null,
    val weakDue: Int = 0,
    val drill: DailyDrill? = null,
    /** Enough finished lessons for a round of older questions with the rules shuffled ([DailyMix]). */
    val mixAvailable: Boolean = false,
    val speakAvailable: Boolean = false,
    /** Enough questions from weeks ago for a Ripasso a distanza. */
    val probeAvailable: Boolean = false,
    /** Enough words known for a while and never used, for a round of "Una frase tua". */
    val wordsToUse: Boolean = false,
    val speakDoneToday: Boolean = false,
    /** A conversation; null while someone starting from zero has no lessons behind them. */
    val scene: PlanItem? = null,
    /** A conversation played before, for whoever comes back after a break. */
    val knownScene: PlanItem? = null,
    val examWork: PlanItem? = null,
    /** Exam work small enough for the short session. */
    val shortExamWork: PlanItem? = null,
    /** A writing task like those of the exam. */
    val writing: PlanItem? = null,
    /** The exam is a few weeks off and there has been no full rehearsal of the oral lately. */
    val oralRehearsalDue: Boolean = false,
    /** A month since the last recording of "La tua voce nel tempo", and the microphone may be used. */
    val voiceDue: Boolean = false,
    /** Somebody of La posta is waiting for an answer. */
    val letterWaiting: Boolean = false,
    /** One of the learner's own stories is due to be told again. */
    val ownStoryDue: Boolean = false,
    /** The microphone may be used. Without it, what only works aloud stays out of the plan; the rest is typed. */
    val canSpeak: Boolean = true,
    /** Days until the exam; null when no date is set. */
    val examDaysLeft: Int? = null,
    /** Days since the last practice; 0 when practised today or never. */
    val daysAway: Int = 0,
    /** Days between the two sessions before this one: whoever comes every Saturday is not back from a break each time. */
    val usualGap: Int = 1,
    /** The weekend's listening: a meal of "A tavola" on Sundays, on Saturdays from B1 an episode of the "Radiodramma". */
    val sundayTable: PlanItem? = null,
    /** A month since the last Prova d'orecchio, or none yet. */
    val earTestDue: Boolean = false,
)

/**
 * The day's one plan, at most four steps, by turns of eight sessions: a lesson, the next episode of the story,
 * a recording or a round of repair, with old cards and something to say aloud around it. Every other session opens
 * with the talking and leaves the cards for last, so whoever stops early has not always missed the same half.
 * Every step has its own turn, so nothing waits for room that a busy day never has.
 * Pure Kotlin.
 */
object DayPlan {
    const val MAX_STEPS = 4

    /** Sessions before the turns begin again. */
    const val TURNS = 8

    /** Exam work comes one session in three, and every other one from ten weeks before the exam. */
    const val EXAM_SEASON_DAYS = 70

    /** A learner still at B1 starts on the exam's papers this long before it; they are written for B2. */
    const val EARLY_EXAM_DAYS = 180

    /** Exam turns go a lesson, a part of the oral, a lesson, a writing task. */
    private const val EXAM_TURNS = 4

    /** Whole rehearsals of the oral belong to the last weeks, this many days apart. */
    private const val REHEARSAL_SEASON_DAYS = 45
    private const val REHEARSAL_EVERY_DAYS = 14

    /** So long away is a break for anybody. */
    private const val LONG_BREAK_DAYS = 14

    /** The last days before the exam hold nothing new. */
    private const val LAST_DAYS = 3

    const val ORAL_EXAM_ROUTE = "oral-exam"
    const val ORAL_PART_ROUTE = "oral-part"
    const val ORAL_ROUND_ROUTE = "oral"
    const val VOICE_ROUTE = "voice"

    /** Whether a full rehearsal of the oral is due, [examDaysLeft] days before the exam and [daysSince] days after the last one. */
    fun rehearsalDue(examDaysLeft: Int?, daysSince: Int?): Boolean =
        examDaysLeft in (LAST_DAYS + 1)..REHEARSAL_SEASON_DAYS && (daysSince == null || daysSince >= REHEARSAL_EVERY_DAYS)

    /** Missed items waiting before they are worth a step. */
    private const val WEAK_MIN = 3

    /** Minutes a plan may run over its length for the sake of one more step. */
    private const val SLACK = 4

    /** Minutes from which a task is the day's main thing. */
    private const val LONG_TASK = 12

    /** Cards of the normal session, new ones included: about five minutes. The rest are there in Ripasso. */
    private const val NORMAL_CARDS = 25

    /** Cards beside something else in the short session, and after a break. */
    private const val SHORT_CARDS = 20
    private const val SHORT_CARDS_MAIN = 30
    private const val SHORT_CARDS_TEXT = 15
    private const val RETURN_CARDS = 10

    /** The longest exam lesson the short session takes. */
    const val SHORT_EXAM_MINUTES = 10

    fun plan(length: SessionLength, input: DayInput): List<SessionStep> {
        val steps = when {
            examEvery(input) > 0 && input.examDaysLeft in 0..LAST_DAYS -> beforeTheExam(input)
            isBack(input) -> comeback(length, input)
            length == SessionLength.SHORT -> short(input)
            else -> fit(full(length, input), length.minutes + SLACK)
        }
        // Whatever there is, when the turn has nothing to offer.
        return steps.ifEmpty { listOfNotNull(input.lesson?.let(::lessonStep) ?: text(input, listenFirst = false) ?: review(input)) }
    }

    /**
     * A long task gives a longer day a smaller frame, not a longer day: first fewer cards, then no round of speaking,
     * and beside a task that fills the time by itself, nothing.
     */
    private fun fit(steps: List<SessionStep>, room: Int): List<SessionStep> {
        fun over(s: List<SessionStep>) = GuidedSession.minutes(s) > room
        if (!over(steps)) return steps
        val fewer = steps.map { if (it.kind == StepKind.REVIEW) it.withCards(RETURN_CARDS) else it }
        if (!over(fewer)) return fewer
        val quieter = fewer.filter { it.kind != StepKind.SPEAK || it.route.isNotEmpty() }
        if (GuidedSession.minutes(quieter) <= room + 1) return quieter
        // A conversation comes every other day; a paper of the exam is the bigger thing on its own.
        if (steps.any { it.minutes >= LONG_TASK && it.kind != StepKind.TALK }) {
            val alone = fewer.filter { it.kind != StepKind.TALK && it.kind != StepKind.SPEAK }
            if (alone.isNotEmpty() && !over(alone)) return alone
        }
        return quieter.filter { it.kind != StepKind.REVIEW }.ifEmpty { quieter }
    }

    /** The same step with at most [limit] cards; one that is smaller already stays as it is. */
    private fun SessionStep.withCards(limit: Int): SessionStep {
        val short = cardMinutes(limit)
        return if (minutes <= short) this else copy(minutes = short, cards = limit)
    }

    /** Back from a break: away for some days, and clearly longer than usual. */
    private fun isBack(d: DayInput): Boolean = d.daysAway >= SessionLength.BREAK_DAYS && longerThanUsual(d.daysAway, d.usualGap)

    fun longerThanUsual(daysAway: Int, usualGap: Int): Boolean = daysAway >= 2 * usualGap || daysAway >= LONG_BREAK_DAYS

    /** The days between the last two of [activeDays] before [today]; 1 when there are not two. */
    fun usualGap(activeDays: Collection<Long>, today: Long): Int {
        val last = activeDays.filter { it < today }.sortedDescending().distinct().take(2)
        return if (last.size < 2) 1 else (last[0] - last[1]).toInt()
    }

    /** After a break: somebody who remembers the learner, the next lesson when there is time for it, and a handful of cards. */
    private fun comeback(length: SessionLength, d: DayInput): List<SessionStep> {
        val short = length == SessionLength.SHORT
        val talk = (d.knownScene ?: d.scene)?.let(::talkStep) ?: return if (short) short(d) else full(length, d)
        return listOfNotNull(talk, d.lesson?.let(::lessonStep).takeIf { !short }, review(d, RETURN_CARDS))
    }

    /** The last days are for a clear head: a few known cards and something to say. On the day itself, only the voice. */
    private fun beforeTheExam(d: DayInput): List<SessionStep> {
        if (d.examDaysLeft == 0) return listOfNotNull(speaking(d, preferScene = false))
        val talk = if (d.examDaysLeft == 1 || !d.canSpeak) speaking(d, preferScene = false) else ORAL_PART
        return listOfNotNull(review(d, RETURN_CARDS), talk)
    }

    /** About eight minutes: a lesson every other time, and in between a conversation, cards and speaking, or the story. */
    private fun short(d: DayInput): List<SessionStep> {
        val lesson = d.lesson?.let(::lessonStep)
        // From zero there is nobody to talk to yet and nothing to say.
        if (d.scene == null && !d.speakAvailable) return listOfNotNull(lesson)
        // In the exam's season two of the eight turns are for it.
        val season = examEvery(d) > 0 && inSeason(d)
        return when (Math.floorMod(d.round, TURNS)) {
            1, 5 -> listOfNotNull(review(d, SHORT_CARDS), speaking(d, preferScene = true))
            3 -> if (season && d.canSpeak) listOf(ORAL_PART) else listOfNotNull(weak(d) ?: older(d) ?: review(d, SHORT_CARDS_MAIN), OWN_SENTENCE.takeIf { d.wordsToUse && oddCycle(d) } ?: speaking(d, preferScene = false))
            7 -> d.shortExamWork?.takeIf { season }?.let { listOf(examStep(it)) }
                ?: listOfNotNull(review(d, SHORT_CARDS_TEXT), text(d, listenFirst = Math.floorDiv(d.round, TURNS) % 2 == 1) ?: speaking(d, preferScene = true))
            else -> listOfNotNull(lesson ?: d.scene?.let(::talkStep))
        }
    }

    /** For the short session: questions from older lessons every other time, so its cards are not the only thing that looks back. */
    private fun older(d: DayInput): SessionStep? = mix(d).takeIf { Math.floorDiv(d.round, TURNS) % 2 == 1 }

    private fun full(length: SessionLength, d: DayInput): List<SessionStep> {
        val room = length.minutes + SLACK
        val slot = slot(d)
        val review = review(d, if (length == SessionLength.NORMAL) NORMAL_CARDS else 0)
        val lesson = d.lesson?.let(::lessonStep)
        // The longer session always ends in a conversation, the normal one every other time.
        val scene = length == SessionLength.FULL || slot % 2 == 1
        // Once in eight sessions, from A2, the same story told three times.
        // On another of the eight, instead of lines to say, news to react to at once.
        val cycle = Math.floorDiv(turn(d), TURNS)
        val aboveA1 = d.speakAvailable && d.level != StartLevel.A1.id
        // And every other time round a sentence of the learner's own with words known but never used.
        val speaking = when {
            // Whoever has written a story of their own tells it when its day has come.
            slot == 0 && !scene && d.ownStoryDue && d.canSpeak && !d.voiceDue -> OWN_STORY
            slot == 2 && !scene && d.wordsToUse && !d.voiceDue && !oddCycle(d) -> OWN_SENTENCE
            slot == 4 && !scene && aboveA1 && d.canSpeak -> FLUENCY
            // In place of a scene, a talk of another kind: once in eight sessions, and twice every other time round.
            slot == 5 && aboveA1 && !d.voiceDue -> TALKS[Math.floorMod(cycle + (cycle + 1) / 2, TALKS.size)]
            slot == 3 && oddCycle(d) && aboveA1 && !d.voiceDue -> TALKS[Math.floorMod(cycle + cycle / 2, TALKS.size)]
            // What has to be ready in the mouth: news to react to, a word to describe, a move to make, sentences to change.
            (slot == 2 || slot == 6) && !scene && aboveA1 && !d.voiceDue ->
                QUICK[Math.floorMod(cycle + (if (slot == 2) QUICK.size / 2 else 0), QUICK.size)]
            else -> speaking(d, preferScene = scene)
        }
        if (isExamTurn(d)) {
            val n = d.round / examEvery(d)
            if (n % EXAM_TURNS == 1 && d.canSpeak) {
                if (d.oralRehearsalDue) return listOf(SessionStep(StepKind.EXAM, "Esame orale", 20, route = ORAL_EXAM_ROUTE))
                // Every other time three short tasks, recorded and heard again, instead of one with the examiner.
                if (n / EXAM_TURNS % 2 == 1) return listOfNotNull(review, ORAL_ROUND)
                val more = d.examWork?.let(::examStep)?.takeIf { (review?.minutes ?: 0) + ORAL_PART.minutes + it.minutes <= room }
                return listOfNotNull(review, more, ORAL_PART)
            }
            // Writing takes a quiet quarter of an hour, so in the normal session it comes alone; in the long one something is said too.
            if (d.writing != null && (n % EXAM_TURNS == EXAM_TURNS - 1 || d.examWork == null)) {
                return listOfNotNull(examStep(d.writing), speaking(d, preferScene = false).takeIf { length == SessionLength.FULL })
            }
            if (d.examWork != null) return listOfNotNull(review, examStep(d.examWork), speaking(d, preferScene = false))
        }
        // Once a month, from B1, the ear is measured in place of the drill.
        val drill = EAR_TEST.takeIf { d.earTestDue && earTestSuits(d.level) && !inSeason(d) } ?: d.drill?.let { SessionStep(StepKind.DRILL, it.label, 3, route = it.route) }
        val main: List<SessionStep> = when (slot) {
            2 -> listOfNotNull(text(d, listenFirst = false) ?: lesson)
            // The story every other time, so that recordings and episodes both keep coming.
            6 -> listOfNotNull(text(d, listenFirst = !oddCycle(d)) ?: lesson)
            3 -> {
                // A round of repair instead of something new: what was missed, and a drill.
                val repair = weak(d) ?: mix(d)
                if (repair == null) listOfNotNull(lesson, drill) else listOfNotNull(repair, drill)
            }
            // What earlier lessons taught comes back mixed up, on a day of its own: otherwise a rule is met in its unit and then dropped.
            4 -> listOfNotNull(mix(d) ?: lesson ?: text(d, listenFirst = false))
            // After the last lesson it is the learner's own Italian that carries on.
            else -> listOfNotNull(lesson ?: ownWords(d))
        }
        // On Sundays Italians eat with the family; on Saturdays there is the radio play. Not for whoever comes only once a week: they need their lesson.
        val table = d.sundayTable?.takeIf { d.usualGap < WEEKLY_GAP && !inSeason(d) }
        if (table != null) {
            val meal = tableStep(table)
            val beside = lesson?.takeIf { (review?.minutes ?: 0) + meal.minutes + it.minutes <= room }
            return listOfNotNull(review, beside ?: speaking, meal)
        }
        val used = listOfNotNull(review, speaking).sumOf { it.minutes } + main.sumOf { it.minutes }
        val extra = when (slot) {
            2, 6 -> listOf(lesson)
            3 -> emptyList()
            4 -> listOf(d.addedLesson?.let(::lessonStep) ?: lesson, drill)
            // Words that are only understood get their turn to be used, once for sure and once when nothing was missed.
            0 -> listOf(weak(d), OWN_SENTENCE.takeIf { d.wordsToUse }, drill, mix(d))
            5 -> listOf(OWN_SENTENCE.takeIf { d.wordsToUse }, weak(d), drill, mix(d))
            // Twice in eight sessions there is a letter to answer, if one has come.
            else -> listOf(LETTER.takeIf { d.letterWaiting }, drill, mix(d), text(d, listenFirst = true).takeIf { lesson == null })
        }.filterNotNull().firstOrNull { e -> main.none { it.kind == e.kind } && used + e.minutes <= room }
        val middle = main + listOfNotNull(extra)
        return if (slot % 2 == 1 && speaking != null) listOfNotNull(speaking) + middle + listOfNotNull(review)
        else listOfNotNull(review) + middle + listOfNotNull(speaking)
    }

    /**
     * Once the course is done: writing, speaking at length, the diary and rebuilding a text take turns.
     * Before there is enough to say, something to read.
     */
    private fun ownWords(d: DayInput): SessionStep? {
        if (!d.speakAvailable) return text(d, listenFirst = slot(d) % 2 == 1)
        val steps = listOfNotNull(d.writing?.let(::examStep)) + ownRounds(d)
        // Four of the eight turns are for a lesson: 0, 1, 5 and 7.
        val n = Math.floorDiv(turn(d), TURNS) * 4 + listOf(0, 1, 5, 7).indexOf(slot(d)).coerceAtLeast(0)
        return steps[Math.floorMod(n, steps.size)]
    }

    private val ORAL_PART = SessionStep(StepKind.EXAM, "Una parte dell'orale", 8, route = ORAL_PART_ROUTE)
    private val ORAL_ROUND = SessionStep(StepKind.EXAM, "Prova orale", 15, route = ORAL_ROUND_ROUTE)

    /** Once a month in place of the round of speaking. */
    private val VOICE = SessionStep(StepKind.SPEAK, "La tua voce", 3, route = VOICE_ROUTE)
    private val LETTER = SessionStep(StepKind.DRILL, "La posta", 5, route = "letter")
    private val OWN_STORY = SessionStep(StepKind.DRILL, "Le tue storie", 4, route = "own-story")
    private val REACTIONS = SessionStep(StepKind.DRILL, "Reagisci al volo", 3, route = "reactions")
    private val ASKING = SessionStep(StepKind.DRILL, "Fai tu le domande", 4, route = "asking")
    private val DESCRIBE = SessionStep(StepKind.DRILL, "Dillo con altre parole", 4, route = "describe")
    private val INTERPRET = SessionStep(StepKind.DRILL, "Fai da interprete", 5, route = "interpret")
    private val ARGUE = SessionStep(StepKind.DRILL, "Non sono d'accordo", 5, route = "argue")
    private val CALL = SessionStep(StepKind.DRILL, "Pronto?", 4, route = "call")
    private val COMPANY = SessionStep(StepKind.DRILL, "In compagnia", 5, route = "company")
    private val RETELL = SessionStep(StepKind.DRILL, "Passaparola", 5, route = "retell")
    private val MOVES = SessionStep(StepKind.DRILL, "La tua mossa", 4, route = "moves")
    private val RAPID = SessionStep(StepKind.DRILL, "A raffica", 3, route = "rapid")
    private val QUICK = listOf(REACTIONS, DESCRIBE, MOVES, RAPID)
    private val TALKS = listOf(ASKING, CALL, ARGUE, RETELL, INTERPRET, COMPANY)
    private val OWN_SENTENCE = SessionStep(StepKind.DRILL, "Una frase tua", 4, route = "own-sentence")
    private val FLUENCY = SessionStep(StepKind.DRILL, "Scioltezza", 5, route = "fluency")

    private val EAR_TEST = SessionStep(StepKind.DRILL, "Prova d'orecchio", 5, route = EAR_TEST_ROUTE)

    /** Real people at their own pace are too much before B1. */
    fun earTestSuits(level: String): Boolean = StartLevel.LEVEL_ORDER.indexOf(level) >= StartLevel.LEVEL_ORDER.indexOf("B1")

    private val OWN_WORDS = listOf(
        SessionStep(StepKind.DRILL, "Diario", 5, route = "diary"),
        FLUENCY,
        SessionStep(StepKind.DRILL, "Ricostruisci", 5, route = "dictogloss"),
    )

    private fun ownRounds(d: DayInput): List<SessionStep> = if (d.canSpeak) OWN_WORDS else OWN_WORDS - FLUENCY

    /**
     * The course lesson of the day. Whoever has an exam ahead does its papers before C1, which it does not ask for;
     * they are also what is left once the course is done.
     */
    fun <T> mainLesson(level: String, next: T?, nextExam: T?, examAhead: Boolean): T? =
        if (level == "C1" && examAhead && nextExam != null) nextExam else next ?: nextExam

    /** Whose turn it is, 0 to 7. Exam sessions stand outside the turns, so no turn is always lost to them. */
    private fun slot(d: DayInput): Int = Math.floorMod(turn(d), TURNS)

    /** Sessions done, without those for the exam. */
    fun turn(d: DayInput): Int {
        val every = examEvery(d)
        return if (every == 0) d.round else d.round - d.round / every
    }

    /** The second, fourth… time through the turns. */
    private fun oddCycle(d: DayInput): Boolean = Math.floorMod(Math.floorDiv(turn(d), TURNS), 2) == 1

    /**
     * Something to read or hear. The story and the texts at the learner's own level take turns, so nobody reads
     * only a story from easier days for months. Close to the exam it is always a text or a recording.
     */
    private fun text(d: DayInput, listenFirst: Boolean): SessionStep? {
        val read = d.reading?.let { textStep("${SessionStep.READ_PREFIX}${it.title}", it) }
        val listen = d.listening?.let { textStep("${SessionStep.LISTEN_PREFIX}${it.title}", it) }
        val story = d.story?.let { textStep("${it.series.ifEmpty { STORY_TITLE }}: ${it.title}", it) }
        return when {
            listenFirst -> listen ?: read ?: story
            inSeason(d) -> read ?: listen ?: story
            // Turn 2 of an odd cycle; on turn 6 of the same cycle it is the story.
            oddCycle(d) && slot(d) == 2 -> read ?: story ?: listen
            else -> story ?: read ?: listen
        }
    }

    private fun weak(d: DayInput): SessionStep? {
        if (d.weakDue < WEAK_MIN) return null
        val items = minOf(d.weakDue, WeakSpots.SESSION_SIZE)
        return SessionStep(StepKind.WEAK, Practice.TITLE, ((items + 1) / 2).coerceAtLeast(1), Practice.UNIT_ID, Practice.WEAK_LESSON_ID)
    }

    private fun mix(d: DayInput): SessionStep? =
        if (d.mixAvailable) SessionStep(StepKind.MIX, Practice.MIX_TITLE, (DailyMix.SIZE + 1) / 2, Practice.UNIT_ID, Practice.MIX_LESSON_ID) else null

    /** One session in this many is for the exam; 0 when it is not on the learner's mind yet. Only with a date, from B1 up. */
    private fun examEvery(d: DayInput): Int {
        val left = d.examDaysLeft ?: return 0
        val level = StartLevel.LEVEL_ORDER.indexOf(d.level)
        val b1 = StartLevel.LEVEL_ORDER.indexOf("B1")
        if (d.examWork == null && d.writing == null) return 0
        if (left < 0 || level < b1 || (level == b1 && left > EARLY_EXAM_DAYS)) return 0
        return if (inSeason(d)) 2 else 3
    }

    /** True when this session is for the exam. */
    fun isExamTurn(d: DayInput): Boolean {
        val every = examEvery(d)
        return every > 0 && d.round % every == every - 1
    }

    private fun inSeason(d: DayInput): Boolean = (d.examWork != null || d.writing != null) && d.examDaysLeft in 0..EXAM_SEASON_DAYS

    private fun examStep(l: PlanItem) = SessionStep(StepKind.EXAM, l.title, l.minutes.coerceAtLeast(1), l.unitId, l.id)

    private fun review(d: DayInput, limit: Int = 0): SessionStep? {
        if (d.reviewReady <= 0) return null
        val cards = minOf(d.reviewReady, if (limit > 0) limit else ReviewLoad.DAILY_CAP)
        return SessionStep(StepKind.REVIEW, "Ripasso", cardMinutes(cards), cards = limit)
    }

    private fun cardMinutes(cards: Int): Int = ((cards + 5) / 6).coerceAtLeast(1)

    private fun lessonStep(l: PlanItem) = SessionStep(StepKind.LESSON, l.title, l.minutes.coerceAtLeast(1), l.unitId, l.id)

    private fun tableStep(t: PlanItem) =
        if (t.id.startsWith(RadioDrama.ID)) {
            SessionStep(StepKind.DRILL, "Radiodramma: ${t.title}", t.minutes, route = DRAMA_ROUTE)
        } else {
            SessionStep(StepKind.DRILL, "A tavola: ${t.title}", t.minutes, route = TABLE_ROUTE)
        }

    private fun textStep(label: String, t: PlanItem) = SessionStep(StepKind.TEXT, label, t.minutes.coerceAtLeast(1), t.unitId, t.id)

    private fun talkStep(s: PlanItem) =
        SessionStep(StepKind.TALK, "${SessionStep.TALK_PREFIX}${s.title}", s.minutes.coerceAtLeast(1), route = TALK_ROUTE, scene = s.id)

    private fun speaking(d: DayInput, preferScene: Boolean): SessionStep? {
        // The last days before the exam are no time to look back.
        val round = VOICE.takeIf { d.voiceDue && d.examDaysLeft !in 0..LAST_DAYS }
            ?: SessionStep(StepKind.SPEAK, Practice.SPEAK_TITLE, 3, Practice.UNIT_ID, Practice.SPEAK_LESSON_ID)
                .takeIf { d.speakAvailable && !d.speakDoneToday }
        val scene = d.scene?.let(::talkStep)
        return if (preferScene) scene ?: round else round ?: scene
    }

    /** "In giro?": a session for busy hands and eyes, said aloud and then heard. Null before there are lessons to draw on. */
    fun outAndAbout(d: DayInput): List<SessionStep>? =
        if (!d.mixAvailable) null else listOf(SessionStep(StepKind.LISTEN, "In cammino", 5, route = "walk"), SessionStep(StepKind.LISTEN, "Radio", Radio.MINUTES, route = "radio"))

    /**
     * "Ancora un po'?": every other time the next episode (somebody to talk to once the story is read), and in between
     * the rounds that no plan holds, one after another, so that they are met at all. A day whose plan had no
     * lesson ([lessonToday] false) offers that first: whoever has time left mostly wants to get on.
     */
    fun more(d: DayInput, lessonToday: Boolean = true): SessionStep? {
        if (!lessonToday) d.lesson?.let { return lessonStep(it) }
        val usual = d.story?.let { textStep("${it.series.ifEmpty { STORY_TITLE }}: ${it.title}", it) } ?: d.scene?.let(::talkStep)
        if (!d.speakAvailable || (usual != null && d.round % 2 == 0)) return usual
        val extras = listOfNotNull(
            LETTER.takeIf { d.letterWaiting },
            OWN_STORY.takeIf { d.ownStoryDue && d.canSpeak },
            *ownRounds(d).toTypedArray(),
            REACTIONS.takeIf { d.level != StartLevel.A1.id },
            DESCRIBE.takeIf { d.level != StartLevel.A1.id },
            MOVES.takeIf { d.level != StartLevel.A1.id },
            INTERPRET.takeIf { d.level != StartLevel.A1.id },
            ARGUE.takeIf { d.level != StartLevel.A1.id },
            CALL.takeIf { d.level != StartLevel.A1.id },
            COMPANY.takeIf { d.level != StartLevel.A1.id },
            RETELL.takeIf { d.level != StartLevel.A1.id },
            RAPID.takeIf { d.level != StartLevel.A1.id },
            ASKING.takeIf { d.level != StartLevel.A1.id },
            OWN_SENTENCE.takeIf { d.wordsToUse },
            // Italian with something else to look forward to: a story to steer, a thought, a dish.
            SessionStep(StepKind.DRILL, "Al bivio", 5, route = "bivio"),
            SessionStep(StepKind.DRILL, "Tra te e te", 2, route = "pensieri"),
            SessionStep(StepKind.DRILL, "Ai fornelli", 30, route = "fornelli"),
            // Whoever has time left may as well spend it among Italians.
            SessionStep(StepKind.DRILL, "Notizie", 5, route = NEWS_ROUTE).takeIf { d.level != StartLevel.A1.id },
            SessionStep(StepKind.DRILL, "Vocali", 3, route = VOICE_NOTES_ROUTE).takeIf { d.level != StartLevel.A1.id },
            SessionStep(StepKind.DRILL, "Italiano vero", 15, route = REAL_ROUTE),
            SessionStep(StepKind.MIX, Practice.PROBE_TITLE, 5, Practice.UNIT_ID, Practice.PROBE_LESSON_ID).takeIf { d.probeAvailable },
        )
        return extras[Math.floorMod(d.round / 2, extras.size)]
    }

    /** What to look forward to in a plan: the story, then somebody to talk to, then the lesson. */
    fun highlight(steps: List<SessionStep>): SessionStep? =
        steps.firstOrNull { it.kind == StepKind.TEXT }
            ?: steps.firstOrNull { it.kind == StepKind.TALK }
            ?: steps.firstOrNull { it.kind == StepKind.LESSON }
            ?: steps.firstOrNull()

    /** The first story, for an episode that does not name its own. */
    const val STORY_TITLE = "La chiave di ottone"
    const val TALK_ROUTE = "conversation"
    const val TABLE_ROUTE = "table"
    const val DRAMA_ROUTE = "drama"
    const val REAL_ROUTE = "real"
    const val EAR_TEST_ROUTE = "ear-test"
    const val NEWS_ROUTE = "news"
    const val VOICE_NOTES_ROUTE = "voice-notes"

    /** So many days between sessions is once a week. */
    private const val WEEKLY_GAP = 5

    /**
     * The scene to play next: the least played at the learner's level or the one below; easier ones only when there
     * are none. At A1 only the scenes whose unit is done ([unitDone]), in the order of the course: nobody has to ask
     * for a coffee before the lesson that teaches it. One played once comes back when it has rested [daysSince] its last
     * time for some days, one played twice after a week, and longer after every further one; null while all of them rest.
     */
    fun sceneFor(
        scenes: List<Scenario>,
        timesDone: Map<String, Int>,
        level: String,
        daysSince: Map<String, Int> = emptyMap(),
        unitDone: (String) -> Boolean = { true },
    ): PlanItem? {
        if (level == StartLevel.A1.id) {
            val here = scenes.filter { it.level == level }
            val taught = here.filter { it.after.isEmpty() || unitDone(it.after) }
            if (taught.size < here.size) {
                fun rested(id: String): Boolean {
                    val rest = when (val times = timesDone[id] ?: 0) {
                        0 -> 0
                        1 -> FIRST_REST_DAYS
                        else -> REST_DAYS * (times - PLAYS_ENOUGH + 1)
                    }
                    return (daysSince[id] ?: 0) >= rest
                }
                return taught.filter { rested(it.id) }
                    .minWithOrNull(compareBy<Scenario> { timesDone[it.id] ?: 0 }.thenBy { it.after }.thenBy { it.title })
                    ?.let { PlanItem(it.id, it.title, it.minutes) }
            }
        }
        val order = StartLevel.LEVEL_ORDER
        val mine = order.indexOf(level)
        val open = scenes.filter { order.indexOf(it.level) in 0..mine }
        val mineNow = open.filter { order.indexOf(it.level) >= mine - 1 }.ifEmpty { open }
        // Every one of them played twice: time for the people one level up.
        val harder = scenes.filter { order.indexOf(it.level) == mine + 1 }
        return (if (mineNow.isNotEmpty() && mineNow.all { (timesDone[it.id] ?: 0) >= PLAYS_ENOUGH }) mineNow + harder else mineNow)
            .sortedWith(
                compareBy<Scenario> { timesDone[it.id] ?: 0 }
                    .thenByDescending { order.indexOf(it.level) }
                    .thenBy { it.after }
                    .thenBy { it.title },
            )
            .firstOrNull()
            ?.let { PlanItem(it.id, it.title, it.minutes) }
    }

    /** A scene the learner has played, the least often first: its people say "so we meet again". */
    fun knownScene(scenes: List<Scenario>, timesDone: Map<String, Int>): PlanItem? =
        scenes.filter { (timesDone[it.id] ?: 0) > 0 }
            .minWithOrNull(compareBy<Scenario> { timesDone[it.id] ?: 0 }.thenBy { it.title })
            ?.let { PlanItem(it.id, it.title, it.minutes) }

    private const val PLAYS_ENOUGH = 2

    /** How long an A1 scene rests after its first time: long enough to have to remember it. */
    private const val FIRST_REST_DAYS = 4

    /** How long it rests after its second time; after the third, twice as long. */
    private const val REST_DAYS = 7
}

/**
 * What the learner did well during one session, collected as it happens, for the closing screen.
 * Never what went wrong. Pure Kotlin.
 */
@Serializable
data class SessionLog(
    /** Sentences the learner said or wrote correctly. */
    val said: List<String> = emptyList(),
    /** Those of [said] that were spoken aloud. */
    val spoken: Set<String> = emptySet(),
    /** Things missed on an earlier day and right today. */
    val learned: List<String> = emptyList(),
    /** Course lines heard today, to listen to once more. */
    val lines: List<String> = emptyList(),
) {
    fun withSaid(text: String, aloud: Boolean = false): SessionLog =
        if (words(text) < MIN_WORDS) this else copy(said = add(said, text), spoken = if (aloud) spoken + clean(text) else spoken)
    fun withLearned(text: String): SessionLog = if (text.isBlank() || text.length > MAX_LENGTH) this else copy(learned = add(learned, text))
    fun withLine(text: String): SessionLog = if (words(text) < MIN_WORDS) this else copy(lines = add(lines, text))

    /** One or two sentences worth showing: spoken ones before written ones, then the longest, in the order they came. */
    fun best(count: Int = 2): List<String> {
        val chosen = said.sortedWith(compareByDescending<String> { it in spoken }.thenByDescending { words(it) }).take(count).toSet()
        return said.filter { it in chosen }
    }

    private fun words(text: String): Int = text.trim().split(' ').count { it.isNotBlank() }

    private fun clean(text: String): String = text.trim().replaceFirstChar { it.uppercase() }

    private fun add(list: List<String>, text: String): List<String> {
        val clean = clean(text)
        return if (list.any { it.equals(clean, ignoreCase = true) }) list else (list + clean).takeLast(MAX_KEPT)
    }

    private companion object {
        const val MIN_WORDS = 3
        const val MAX_LENGTH = 90
        const val MAX_KEPT = 40
    }
}
