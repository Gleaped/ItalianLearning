package com.gleaped.italianlearning.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Flashcard
import com.gleaped.italianlearning.data.db.ActivityDayEntity
import com.gleaped.italianlearning.data.db.AppDatabase
import com.gleaped.italianlearning.data.db.ExerciseResultEntity
import com.gleaped.italianlearning.data.db.LessonProgressEntity
import com.gleaped.italianlearning.data.db.SrsCardEntity
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.progress.DayCount
import com.gleaped.italianlearning.domain.srs.CardKind
import com.gleaped.italianlearning.domain.srs.Cards
import com.gleaped.italianlearning.domain.srs.CoreDeck
import com.gleaped.italianlearning.domain.srs.Rating
import com.gleaped.italianlearning.domain.srs.ReviewCounts
import com.gleaped.italianlearning.domain.srs.ReviewLoad
import com.gleaped.italianlearning.domain.srs.Fsrs
import com.gleaped.italianlearning.domain.srs.Sm2
import com.gleaped.italianlearning.domain.srs.SrsState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import com.gleaped.italianlearning.domain.practice.WeakSpot
import com.gleaped.italianlearning.domain.practice.WeakSpots
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Result of one exercise within a lesson run. */
data class ExerciseOutcome(
    val index: Int,
    val exerciseId: String?,
    val type: String,
    val verdict: Verdict?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LearningRepository(private val db: AppDatabase) {
    private val progress = db.progressDao()
    private val srs = db.srsDao()

    private fun today(): Long = LocalDate.now().toEpochDay()

    /** The day the counts below are for. A screen left open past midnight moves on with [refreshDay]. */
    private val day = MutableStateFlow(today())

    /** Moves the counts to the current date; does nothing while the day is the same. */
    fun refreshDay() {
        day.value = today()
    }

    val completedLessonIds: Flow<Set<String>> =
        progress.observeLessons().map { list -> list.map { it.lessonId }.toSet() }

    /**
     * Each finished lesson with its day. Lessons ticked off together by a level test have one and the same time and are
     * left out: nobody did them that day.
     */
    val lessonDays: Flow<List<Pair<String, Long>>> = progress.observeLessons().map { list ->
        val zone = java.time.ZoneId.systemDefault()
        list.groupBy { it.completedAtMillis }.values.filter { it.size == 1 }.flatten()
            .map { it.lessonId to java.time.Instant.ofEpochMilli(it.completedAtMillis).atZone(zone).toLocalDate().toEpochDay() }
    }

    val activeDays: Flow<List<Long>> =
        progress.observeActivity().map { list -> list.filter { it.lessonsCompleted > 0 || it.cardsReviewed > 0 }.map { it.epochDay } }

    fun dueReviewCount(): Flow<Int> = day.flatMapLatest { srs.observeDueReviewCount(it) }
    fun newCardCount(): Flow<Int> = srs.observeNewCount()

    /** New cards first reviewed today; they use up the daily new-card allowance. */
    fun newIntroducedTodayCount(): Flow<Int> = day.flatMapLatest { srs.observeNewIntroducedOn(it) }

    /**
     * What a review session offers right now, as (due reviews, new cards). New cards already
     * met today use up the daily allowance, as in [reviewQueue].
     */
    fun reviewCounts(dailyNewCards: Flow<Int>): Flow<Pair<Int, Int>> =
        reviewLoad(dailyNewCards).map { it.due to it.fresh }

    /** Like [reviewCounts], with the day's review cap applied and a note of whether a backlog is being eased. */
    fun reviewLoad(dailyNewCards: Flow<Int>): Flow<ReviewCounts> = combine(
        dueReviewCount(),
        newCardCount(),
        newIntroducedTodayCount(),
        dailyNewCards,
        combine(day.flatMapLatest { srs.observeReviewedOldOn(it) }, activeDays, day) { reviewed, days, today -> reviewed to ReviewLoad.cap(days, today) },
    ) { due, fresh, introducedToday, perDay, (reviewedToday, cap) ->
        ReviewCounts(
            due = ReviewLoad.shown(due, reviewedToday, cap),
            fresh = minOf(fresh, ReviewLoad.newLeft(due, reviewedToday, perDay, introducedToday, cap)),
            eased = ReviewLoad.eased(due, reviewedToday, cap),
        )
    }

    /** Lessons and cards per day, for the weekly recap. */
    val dayCounts: Flow<List<DayCount>> = progress.observeActivity().map { list ->
        list.map { DayCount(it.epochDay, it.lessonsCompleted, it.cardsReviewed) }
    }

    /** Lessons finished today. */
    val lessonsToday: Flow<Int> = combine(progress.observeActivity(), day) { list, day ->
        list.firstOrNull { it.epochDay == day }?.lessonsCompleted ?: 0
    }

    /** New cards still waiting in the deck, whether or not today's allowance has room for them. */
    suspend fun waitingNewCardCount(): Int = srs.newCount()

    /** True while reviews have piled up enough that core words should wait (see [ReviewLoad.pauseCoreWords]). */
    suspend fun coreWordsShouldWait(): Boolean {
        val day = today()
        return ReviewLoad.pauseCoreWords(srs.dueReviewCount(day), srs.reviewedOldOn(day))
    }
    fun totalCardCount(): Flow<Int> = srs.observeTotal()

    suspend fun completeLesson(unit: CourseUnit, lessonId: String, outcomes: List<ExerciseOutcome>) = db.withTransaction {
        val now = System.currentTimeMillis()
        val scored = outcomes.mapNotNull { it.verdict }
        val previous = progress.lesson(lessonId)
        progress.upsertLesson(
            LessonProgressEntity(
                lessonId = lessonId,
                unitId = unit.id,
                completedAtMillis = now,
                correct = scored.count { it == Verdict.CORRECT },
                almost = scored.count { it == Verdict.ALMOST },
                wrong = scored.count { it == Verdict.WRONG },
                attempts = (previous?.attempts ?: 0) + 1,
            ),
        )
        progress.insertResults(
            outcomes.filter { it.verdict != null }.map {
                ExerciseResultEntity(
                    lessonId = lessonId,
                    exerciseIndex = it.index,
                    exerciseId = it.exerciseId,
                    type = it.type,
                    verdict = it.verdict!!.name,
                    answeredAtMillis = now,
                )
            },
        )
        recordActivity(lessons = 1, cards = 0)
        // Unit vocabulary feeds the review deck once the learner has met the unit.
        addVocabulary(unit)
        addGrammarCards(unit)
    }

    /**
     * Puts the unit's grammar-tip challenges into the review deck, in step with the lessons
     * finished: half the lessons done, half the tips in. Cards already there are left alone.
     */
    /**
     * Marks every lesson of [units] as done after a passed module check, without exercise results,
     * and puts the units' vocabulary and grammar tips into the review deck as finishing them would.
     */
    suspend fun markUnitsKnown(units: List<CourseUnit>) {
        val now = System.currentTimeMillis()
        units.forEach { unit ->
            unit.lessons.forEach { lesson ->
                if (progress.lesson(lesson.id) == null) {
                    progress.upsertLesson(
                        LessonProgressEntity(
                            lessonId = lesson.id,
                            unitId = unit.id,
                            completedAtMillis = now,
                            correct = 0,
                            almost = 0,
                            wrong = 0,
                            attempts = 1,
                        ),
                    )
                }
            }
            addVocabulary(unit)
            addGrammarCards(unit)
        }
    }

    suspend fun addGrammarCards(unit: CourseUnit) {
        val tips = unit.grammarTips.filter { it.challenge != null }
        if (tips.isEmpty() || unit.lessons.isEmpty()) return
        val done = unit.lessons.count { progress.lesson(it.id) != null }
        if (done == 0) return
        val share = (tips.size * done + unit.lessons.size - 1) / unit.lessons.size
        val cards = tips.take(share).map { tip ->
            newCard(
                id = Cards.grammarId(unit.id, tip.id),
                front = tip.rule,
                back = tip.tip,
                example = tip.example?.it,
                unitId = unit.id,
            )
        }
        srs.insertIfAbsent(cards)
    }

    /** Adds grammar cards for every unit with a finished lesson; covers lessons done before grammar cards existed. */
    suspend fun syncGrammarCards(unit: suspend (String) -> CourseUnit?) {
        progress.startedUnitIds().forEach { id -> unit(id)?.let { addGrammarCards(it) } }
    }

    /** Every stored exercise answer, oldest first; the source for [WeakSpots]. */
    val attempts: Flow<List<AttemptRecord>> = progress.observeResults().conflate().map { it.toAttempts() }.flowOn(Dispatchers.Default)

    suspend fun attemptsNow(): List<AttemptRecord> = withContext(Dispatchers.Default) { progress.results().toAttempts() }

    private fun List<ExerciseResultEntity>.toAttempts(): List<AttemptRecord> {
        val zone = ZoneId.systemDefault()
        return mapNotNull { r ->
            val verdict = Verdict.entries.firstOrNull { it.name == r.verdict } ?: return@mapNotNull null
            AttemptRecord(
                lessonId = r.lessonId,
                exerciseIndex = r.exerciseIndex,
                exerciseId = r.exerciseId,
                type = r.type,
                verdict = verdict,
                epochDay = Instant.ofEpochMilli(r.answeredAtMillis).atZone(zone).toLocalDate().toEpochDay(),
            )
        }
    }

    /**
     * Stores the answers of a practice round against the lessons the exercises came from,
     * which moves each weak spot along (see [WeakSpots]). Counts as activity for the day.
     */
    suspend fun recordPractice(answers: List<Pair<WeakSpot, Verdict>>) {
        if (answers.isEmpty()) return
        val now = System.currentTimeMillis()
        progress.insertResults(
            answers.map { (spot, verdict) ->
                ExerciseResultEntity(
                    lessonId = spot.lessonId,
                    exerciseIndex = spot.exerciseIndex,
                    exerciseId = spot.exerciseId,
                    type = spot.type,
                    verdict = verdict.name,
                    answeredAtMillis = now,
                )
            },
        )
        recordActivity(lessons = 0, cards = answers.size)
    }

    suspend fun addVocabulary(unit: CourseUnit) {
        val cards = unit.vocabulary.map { v ->
            newCard(id = "v:${unit.id}:${v.it}", front = v.it, back = v.en, example = v.example, unitId = unit.id)
        }
        val there = courseFronts()
        val fresh = cards.filter { it.front.trim().lowercase() !in there }
        if (fresh.isNotEmpty()) srs.insertIfAbsent(fresh)
    }

    private suspend fun courseFronts(): Set<String> = srs.courseFronts().map { it.trim().lowercase() }.toSet()

    /** Sets aside cards that ask a word twice; a word with the same front is one word to learn. */
    suspend fun parkDuplicates() {
        val cards = srs.all().filter { it.dueEpochDay < Cards.PARKED_DAY }
        val twice = Cards.duplicates(
            cards.map { Cards.Known(it.id, it.front, it.repetitions, it.intervalDays, it.firstReviewedEpochDay != null) },
        )
        // SQLite takes a limited number of values in one statement.
        twice.chunked(500).forEach { srs.park(it) }
    }

    /** Adds a flashcard met in a lesson, unless its [unit]'s vocabulary brings the same word or the deck has it. */
    suspend fun addFlashcard(unitId: String, lessonId: String, card: Flashcard, unit: CourseUnit? = null) {
        val front = card.front.trim().lowercase()
        if (unit?.vocabulary.orEmpty().any { it.it.trim().lowercase() == front } || front in courseFronts()) return
        srs.insertIfAbsent(
            listOf(newCard("f:$lessonId:${card.front}", card.front, card.back, card.example, unitId)),
        )
    }

    /** True while the dictionary word [lemmaId] is in the review deck. */
    fun hasDictionaryWord(lemmaId: Long): Flow<Boolean> =
        srs.observeCount(Cards.dictionaryId(lemmaId)).map { it > 0 }

    /** Adds a word from the dictionary to the review deck; it is offered before other new words. */
    suspend fun addDictionaryWord(lemmaId: Long, lemma: String, glosses: List<String>, example: String?) {
        val back = Cards.dictionaryBack(glosses)
        if (lemma.isBlank() || back.isBlank()) return
        srs.insertIfAbsent(
            listOf(newCard(Cards.dictionaryId(lemmaId), lemma.trim(), back, example?.takeIf { it.isNotBlank() }, Cards.DICTIONARY_UNIT_ID)),
        )
    }

    /** A sentence the learner looked for and found ([com.gleaped.italianlearning.domain.life.Gaps]): a card that asks for the Italian. */
    suspend fun addOwnSentence(gap: com.gleaped.italianlearning.domain.life.Gap) {
        val id = com.gleaped.italianlearning.domain.life.Gaps.cardId(gap)
        // A new answer for the same English takes the place of the old card.
        srs.delete(id, id)
        srs.insertIfAbsent(listOf(newCard(id, gap.italian, gap.english, null, com.gleaped.italianlearning.domain.life.Gaps.UNIT_ID)))
    }

    suspend fun removeOwnSentence(gap: com.gleaped.italianlearning.domain.life.Gap) {
        val id = com.gleaped.italianlearning.domain.life.Gaps.cardId(gap)
        srs.delete(id, id)
    }

    /** Adds core-word cards (see [CoreDeck]); cards already in the deck are left alone. */
    suspend fun addCoreWords(rows: List<com.gleaped.italianlearning.domain.dictionary.LemmaRow>) {
        val cards = rows.mapNotNull { row ->
            val back = CoreDeck.back(row) ?: return@mapNotNull null
            newCard(CoreDeck.cardId(row.id), CoreDeck.front(row), back, CoreDeck.example(row), CoreDeck.UNIT_ID)
        }
        if (cards.isNotEmpty()) srs.insertIfAbsent(cards)
    }

    /**
     * Gives core cards already in the deck their hand-written text. Progress is untouched, and so is
     * a sentence the learner wrote.
     */
    suspend fun refreshCoreWords(entry: suspend (Long) -> com.gleaped.italianlearning.domain.dictionary.LemmaRow?) {
        for (card in srs.ofUnit(CoreDeck.UNIT_ID)) {
            val row = CoreDeck.lemmaId(card.id)?.let { entry(it) } ?: continue
            if (row.core == null) continue
            val front = CoreDeck.front(row)
            val back = CoreDeck.back(row) ?: continue
            val example = if (card.example == row.exampleIt || card.example.isNullOrBlank()) CoreDeck.example(row) else card.example
            if (card.front != front || card.back != back || card.example != example) srs.setText(card.id, front, back, example)
        }
    }

    /** Takes a dictionary word (and its produce twin) out of the deck again. */
    suspend fun removeDictionaryWord(lemmaId: Long) {
        val id = Cards.dictionaryId(lemmaId)
        srs.delete(id, Cards.produceId(id))
    }

    private fun newCard(id: String, front: String, back: String, example: String?, unitId: String) = SrsCardEntity(
        id = id,
        front = front,
        back = back,
        example = example,
        sourceUnitId = unitId,
        easiness = Sm2.INITIAL_EASINESS,
        repetitions = 0,
        intervalDays = 0,
        dueEpochDay = today(),
        lapses = 0,
        firstReviewedEpochDay = null,
        lastReviewedEpochDay = null,
    )

    /** Due reviews plus today's allowance of new cards; at most [limit] in all when a short session asks for fewer. */
    suspend fun reviewQueue(dailyNewCards: Int, limit: Int = 0): List<SrsCardEntity> {
        val day = today()
        val waiting = srs.dueReviews(day)
        val reviewedToday = srs.reviewedOldOn(day)
        val cap = ReviewLoad.cap(activeDays.first(), day)
        val (old, allowance) = ReviewLoad.split(
            due = ReviewLoad.shown(waiting.size, reviewedToday, cap),
            fresh = minOf(srs.newCount(), ReviewLoad.newLeft(waiting.size, reviewedToday, dailyNewCards, srs.newIntroducedOn(day), cap)),
            limit = limit,
        )
        val due = ReviewLoad.pick(waiting, old, cap) { Fsrs.recallOn(it.toState(), day) }
        if (allowance == 0) return due
        // About a quarter of the day's new cards are grammar, so rules are not stuck behind the vocabulary.
        val grammar = srs.newGrammarCards((allowance + 3) / 4)
        val room = allowance - grammar.size
        val words = ReviewLoad.newWords(srs.newCards(room), srs.newestUnitCards(room), room, { it.id }) { it.sourceUnitId == Cards.DICTIONARY_UNIT_ID }
        val spare = allowance - grammar.size - words.size
        val moreGrammar = if (spare > 0) srs.newGrammarCards(grammar.size + spare).drop(grammar.size) else emptyList()
        return due + Cards.spread(words, grammar + moreGrammar)
    }

    suspend fun review(card: SrsCardEntity, rating: Rating): SrsCardEntity = db.withTransaction {
        val day = today()
        val next = Fsrs.review(card.toState(), rating, day)
        val updated = card.copy(
            easiness = next.easiness,
            repetitions = next.repetitions,
            intervalDays = next.intervalDays,
            dueEpochDay = next.dueEpochDay,
            lapses = next.lapses,
            firstReviewedEpochDay = card.firstReviewedEpochDay ?: day,
            lastReviewedEpochDay = day,
        )
        srs.update(updated)
        // A word known twice running gets its produce twin: meaning shown, Italian asked.
        // Core words are for understanding, so they stay one card each.
        if (!CoreDeck.isCoreCard(card.id) && Cards.wantsTwin(card.sourceUnitId) && Cards.kindOf(card.id) == CardKind.RECOGNISE &&
            next.repetitions >= Cards.PRODUCE_AFTER_REPETITIONS && srs.count(Cards.produceId(card.id)) == 0
        ) {
            val room = ReviewLoad.roomForTwin(srs.dueReviewCount(day), srs.reviewedOldOn(day))
            // An ordinary review: the word is not new, only the direction is. It starts tomorrow, or on a full day in the word's place.
            val twin = newCard(Cards.produceId(card.id), card.front, card.back, card.example, card.sourceUnitId)
                .copy(dueEpochDay = if (room) day + 1 else updated.dueEpochDay, firstReviewedEpochDay = day)
            srs.insertIfAbsent(listOf(twin))
            if (!room) srs.update(updated.copy(dueEpochDay = ReviewLoad.afterTwin(updated.dueEpochDay, updated.intervalDays)))
        }
        recordActivity(lessons = 0, cards = 1)
        updated
    }

    /** Makes the learner's own sentence the example of a word card and of its produce twin. */
    suspend fun setOwnExample(cardId: String, sentence: String) {
        val text = sentence.trim()
        if (text.isEmpty()) return
        srs.setExample(cardId, Cards.produceId(cardId), text)
    }

    /**
     * Takes back a rating: puts [original] (the card as it was before [review]) back and
     * removes the review from today's activity count, with the twin that the rating may have made.
     */
    suspend fun undoReview(original: SrsCardEntity) = db.withTransaction {
        srs.update(original)
        if (Cards.kindOf(original.id) == CardKind.RECOGNISE) srs.deleteUnanswered(Cards.produceId(original.id), today())
        recordActivity(lessons = 0, cards = -1)
    }

    /** Counts practice that is not a lesson or the deck (a drill, a conversation, a diary entry) as activity for the day. */
    suspend fun recordExtraPractice(answers: Int) {
        if (answers > 0) recordActivity(lessons = 0, cards = answers)
    }

    /** In a transaction, or two answers counted at the same moment would count as one. */
    private suspend fun recordActivity(lessons: Int, cards: Int) = db.withTransaction {
        val day = today()
        val existing = progress.activity(day)
        progress.upsertActivity(
            ActivityDayEntity(
                epochDay = day,
                lessonsCompleted = (existing?.lessonsCompleted ?: 0) + lessons,
                cardsReviewed = ((existing?.cardsReviewed ?: 0) + cards).coerceAtLeast(0),
            ),
        )
    }

    /** Units with at least one completed lesson. */
    suspend fun startedUnitIds(): Set<String> = progress.startedUnitIds().toSet()

    /** Cards a review session would offer right now: due reviews plus today's new-card allowance. */
    /** Deck words for the hands-free round ([WalkRound]): word cards only, Italian ready to be spoken. */
    suspend fun walkCards(): List<com.gleaped.italianlearning.domain.practice.WalkCard> = withContext(Dispatchers.Default) {
        srs.all()
            .filter { Cards.kindOf(it.id) == CardKind.RECOGNISE && it.dueEpochDay < Cards.PARKED_DAY }
            .map { c ->
                com.gleaped.italianlearning.domain.practice.WalkCard(
                    id = c.id,
                    italian = com.gleaped.italianlearning.domain.speech.SpeakableText.forCard(c.front),
                    english = com.gleaped.italianlearning.domain.practice.WalkRound.prompt(c.back),
                    dueEpochDay = c.dueEpochDay,
                    lapses = c.lapses,
                    firstEpochDay = c.firstReviewedEpochDay,
                    example = com.gleaped.italianlearning.domain.practice.WalkRound.example(c.example),
                )
            }
    }

    /** The words for this evening (see [com.gleaped.italianlearning.domain.practice.EveningWords]); empty when there are too few. */
    suspend fun wordsOfToday(): List<com.gleaped.italianlearning.domain.practice.DayWord> {
        val day = today()
        val met = srs.all().filter { it.lastReviewedEpochDay == day && it.dueEpochDay < Cards.PARKED_DAY && Cards.kindOf(it.id) == CardKind.RECOGNISE }
        return com.gleaped.italianlearning.domain.practice.EveningWords.pick(
            met.filter { it.firstReviewedEpochDay == day || it.repetitions == 0 }
                .map { com.gleaped.italianlearning.domain.practice.DayWord(it.front, it.back, it.example, missed = it.repetitions == 0) },
        )
    }

    /** The memory of every word already met, for [com.gleaped.italianlearning.domain.srs.MemoryCurve]. */
    suspend fun wordStates(): List<SrsState> =
        srs.all().filter { it.firstReviewedEpochDay != null && it.dueEpochDay < Cards.PARKED_DAY && Cards.kindOf(it.id) == CardKind.RECOGNISE }.map { it.toState() }

    /** The word cards already met, for [com.gleaped.italianlearning.domain.words.ActiveWords]. */
    suspend fun deckWords(): List<com.gleaped.italianlearning.domain.words.DeckWord> =
        srs.all().filter { it.firstReviewedEpochDay != null && it.dueEpochDay < Cards.PARKED_DAY && Cards.kindOf(it.id) == CardKind.RECOGNISE }.map {
            com.gleaped.italianlearning.domain.words.DeckWord(it.id, it.sourceUnitId, it.front, it.back, it.example, it.intervalDays, it.repetitions)
        }

    /** Italian of word cards reviewed long enough to be safely known (interval of [days] or more). */
    suspend fun secureWordFronts(days: Int): List<String> =
        srs.all().filter { Cards.kindOf(it.id) == CardKind.RECOGNISE && it.intervalDays >= days }.map { it.front }

    suspend fun reviewReadyCount(dailyNewCards: Int): Int {
        val day = today()
        val due = srs.dueReviewCount(day)
        val reviewedToday = srs.reviewedOldOn(day)
        val cap = ReviewLoad.cap(activeDays.first(), day)
        val fresh = ReviewLoad.newLeft(due, reviewedToday, dailyNewCards, srs.newIntroducedOn(day), cap)
        return ReviewLoad.shown(due, reviewedToday, cap) + minOf(srs.newCount(), fresh)
    }

    suspend fun practicedToday(): Boolean {
        val a = progress.activity(today()) ?: return false
        return a.lessonsCompleted > 0 || a.cardsReviewed > 0
    }

    suspend fun resetProgress() {
        progress.clearLessons()
        progress.clearResults()
        progress.clearActivity()
        srs.clear()
    }
}

fun SrsCardEntity.toState() = SrsState(
    easiness = easiness,
    repetitions = repetitions,
    intervalDays = intervalDays,
    dueEpochDay = dueEpochDay,
    lapses = lapses,
)
