package com.gleaped.italianlearning.ui.review

import com.gleaped.italianlearning.ui.components.inItalian
import com.gleaped.italianlearning.R
import com.gleaped.italianlearning.data.dictionary.DictionaryAvailability
import com.gleaped.italianlearning.domain.srs.CardFace
import com.gleaped.italianlearning.domain.srs.CardFaces
import com.gleaped.italianlearning.domain.srs.CardSentence
import com.gleaped.italianlearning.domain.srs.CoreDeck
import com.gleaped.italianlearning.domain.srs.GapSentence
import com.gleaped.italianlearning.domain.srs.MetSentences
import com.gleaped.italianlearning.domain.srs.WordInSentence
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import android.os.SystemClock
import com.gleaped.italianlearning.ui.components.BEGINNER_LEVELS
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.domain.practice.FreshChallenge
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.InstructionText
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.gleaped.italianlearning.ui.components.Loading
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gleaped.italianlearning.AppContainer
import com.gleaped.italianlearning.content.GrammarTip
import com.gleaped.italianlearning.data.db.SrsCardEntity
import com.gleaped.italianlearning.data.toState
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.srs.CardKind
import com.gleaped.italianlearning.domain.srs.Cards
import com.gleaped.italianlearning.domain.srs.Rating
import com.gleaped.italianlearning.domain.srs.Sm2
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.RatingChoices
import com.gleaped.italianlearning.ui.challenge.TipCard
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.ExerciseActions
import com.gleaped.italianlearning.ui.lesson.ExerciseView
import com.gleaped.italianlearning.ui.lesson.Feedback
import com.gleaped.italianlearning.ui.lesson.FeedbackBody
import com.gleaped.italianlearning.ui.lesson.verdictColor
import androidx.compose.material3.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import java.time.LocalDate
import com.gleaped.italianlearning.domain.srs.Leeches
import com.gleaped.italianlearning.domain.srs.OtherWord
import com.gleaped.italianlearning.domain.srs.SpokenRecall
import com.gleaped.italianlearning.speech.SpeechCapture

data class ReviewUiState(
    val loading: Boolean = true,
    val queue: List<SrsCardEntity> = emptyList(),
    val revealed: Boolean = false,
    val reviewed: Int = 0,
    val initialSize: Int = 0,
    /** True at the end of a set of [ReviewViewModel.SET_SIZE] cards, until the learner chooses to go on. */
    val setBreak: Boolean = false,
    /** New cards still in the deck that today's allowance does not cover. */
    val newWaiting: Int = 0,
    /** The last rating can be taken back. */
    val canUndo: Boolean = false,
    /** The grammar tips behind the grammar cards in [queue], by card id. */
    val tips: Map<String, GrammarTip> = emptyMap(),
    /** A grammar card's challenge has been answered (or skipped); [grammarFeedback] is null when skipped. */
    val grammarDone: Boolean = false,
    val grammarFeedback: Feedback? = null,
    /** Sentences and gaps for the cards in [queue], by card id; they arrive a moment after the cards. */
    val help: Map<String, CardHelp> = emptyMap(),
    val autoPlay: Boolean = true,
    val speechEnabled: Boolean = true,
) {
    val current: SrsCardEntity? get() = queue.firstOrNull()

    /** The challenge to answer when the current card is a grammar card whose tip still exists. */
    val currentTip: GrammarTip? get() = current?.let { tips[it.id] }?.takeIf { it.challenge != null }

    /** How a grammar card is rated from the challenge result: no self-rating needed. */
    val grammarRating: Rating
        get() = when (grammarFeedback?.verdict) {
            Verdict.CORRECT -> Rating.GOOD
            Verdict.ALMOST -> Rating.HARD
            else -> Rating.AGAIN
        }
}

/** What the dictionary and the lessons done so far add to a card. */
data class CardHelp(
    /** The sentence shown with the answer this time. */
    val sentence: CardSentence?,
    /** That sentence with the word left out. */
    val gap: GapSentence?,
    /** A common word worth using, whose card has no twin for the other direction. */
    val toUse: Boolean,
)

/** Never answered before. */
private val SrsCardEntity.isNew: Boolean get() = lastReviewedEpochDay == null && firstReviewedEpochDay == null

class ReviewViewModel(private val container: AppContainer) : ViewModel() {
    /** A rating is kept even when the learner leaves the screen at that very moment. */
    private val saving: CoroutineScope = container.appScope + Dispatchers.Main.immediate

    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state.asStateFlow()

    /** The state and the card as they were just before the last rating, for [undo]. */
    private var beforeLastRating: Pair<ReviewUiState, SrsCardEntity>? = null

    init {
        reload()
    }

    /** The day and the session length the queue was made for. */
    private var loadedFor: Pair<Long, Int>? = null

    private fun today(): Long = LocalDate.now().toEpochDay()

    fun reload() {
        loadedFor = today() to sessionCards()
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.Default) { queueForToday() }
            beforeLastRating = null
            _state.value = loaded
            prepare(loaded.queue)
        }
    }

    /** Looks up sentences for the cards, in the order they will be shown. A card that comes too soon does without. */
    private suspend fun prepare(queue: List<SrsCardEntity>) = withContext(Dispatchers.Default) {
        val lookup = (container.dictionary.availability() as? DictionaryAvailability.Ready)?.lookup ?: return@withContext
        val units = runCatching { container.content.load().units.values }.getOrNull() ?: return@withContext
        val met = MetSentences.collect(units, container.learning.completedLessonIds.first())
        val ready = HashMap<String, CardHelp>()
        for (card in queue) {
            if (Cards.kindOf(card.id) == CardKind.GRAMMAR) continue
            val help = runCatching {
                val own = card.example?.takeIf { it.isNotBlank() }
                val others = if (card.repetitions == 0) emptyList() else met.of(card.front, card.sourceUnitId, own) { lookup.readings(it) }
                val sentence = MetSentences.turn(own, others, card.repetitions)
                val rank = CoreDeck.lemmaId(card.id)?.let { lookup.entry(it) }?.freqRank
                CardHelp(
                    sentence = sentence,
                    gap = sentence?.let { WordInSentence.gap(it.text, card.front, sure = it.from != null) { w -> lookup.readings(w) } },
                    toUse = rank != null && rank <= CardFaces.USE_TO_RANK,
                )
            }.getOrNull() ?: continue
            ready[card.id] = help
            // The first few at once, the rest together: each change redraws the card on screen.
            if (ready.size <= FIRST_HELP) _state.update { it.copy(help = HashMap(ready)) }
        }
        _state.update { it.copy(help = ready) }
    }

    private suspend fun queueForToday(): ReviewUiState {
        val settings = container.settings.current()
        // Grammar cards for lessons finished before the deck held grammar.
        runCatching { container.learning.syncGrammarCards { container.content.unit(it) } }
        val queue = container.learning.reviewQueue(settings.dailyNewCards, limit = sessionCards())
        val tips = HashMap<String, GrammarTip>()
        for (card in queue) {
            if (Cards.kindOf(card.id) != CardKind.GRAMMAR) continue
            val tipId = Cards.tipIdOf(card.id, card.sourceUnitId) ?: continue
            val unit = runCatching { container.content.unit(card.sourceUnitId) }.getOrNull() ?: continue
            val tip = unit.grammarTips.firstOrNull { it.id == tipId } ?: continue
            // Another sentence on the same rule each time, so the card tests the rule and not the sentence.
            tips[card.id] = tip.copy(challenge = FreshChallenge.pick(tip, FreshChallenge.pool(unit, tip), card.repetitions))
        }
        val waiting = (container.learning.waitingNewCardCount() - queue.count { it.firstReviewedEpochDay == null })
            .coerceAtLeast(0)
        return ReviewUiState(
            loading = false,
            queue = queue,
            initialSize = queue.size,
            newWaiting = waiting,
            tips = tips,
            autoPlay = settings.autoPlayAudio,
            speechEnabled = settings.speechNow(),
        )
    }

    /** A short session asks for fewer cards than the day allows; 0 for no limit. */
    private fun sessionCards(): Int = GuidedSessionHolder.state.value?.takeIf { it.onReview }?.current?.cards ?: 0

    private var revealedAt = 0L

    fun reveal() {
        revealedAt = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(revealed = true)
        // Grammar cards without a challenge show a rule in English, so there is nothing to say.
        _state.value.current?.takeIf { Cards.kindOf(it.id) != CardKind.GRAMMAR }
            ?.let { container.tts.speak(SpeakableText.forCard(it.front)) }
    }

    /** Says the word of [card], for a card that asks by ear. */
    fun say(card: SrsCardEntity) = container.tts.speak(SpeakableText.forCard(card.front))

    /** The challenge of the current grammar card was answered. */
    fun answerGrammar(feedback: Feedback) {
        val s = _state.value
        val tip = s.currentTip ?: return
        if (s.grammarDone) return
        val explanation = feedback.explanation ?: tip.challenge?.explanation
        _state.value = s.copy(grammarDone = true, grammarFeedback = feedback.copy(explanation = explanation, canOverride = false))
    }

    /** The challenge ended without an answer (skipped): the card comes back in this session. */
    fun skipGrammar() {
        val s = _state.value
        if (s.currentTip == null || s.grammarDone) return
        _state.value = s.copy(grammarDone = true)
    }

    /** Moves on from an answered grammar card, rating it from the result. */
    fun continueGrammar() {
        val s = _state.value
        if (s.currentTip == null || !s.grammarDone) return
        submit(s, s.grammarRating)
    }

    /**
     * Called when the screen is shown again. The tab keeps this view model alive, so without
     * this a queue loaded earlier (often empty) would hide cards added by a lesson since.
     * A session in progress is left alone, and so is a finished one when only the app comes back ([entering] false):
     * the round just done must not fill up again.
     */
    fun refreshIfIdle(entering: Boolean) {
        val s = _state.value
        if (s.loading) return
        val untouched = s.reviewed == 0 && !s.revealed && !s.grammarDone
        // Left open overnight, or with a session of another length: the queue is not today's any more.
        val stale = !s.revealed && !s.grammarDone && loadedFor != today() to sessionCards()
        if ((s.current == null && entering) || untouched || stale) reload()
    }

    /** Starts the next set after a break. */
    fun continueAfterBreak() {
        _state.value = _state.value.copy(setBreak = false)
    }

    /** Takes back the last rating and shows that card again, answer side up. */
    fun undo() {
        val (previous, original) = beforeLastRating ?: return
        beforeLastRating = null
        saving.launch {
            container.learning.undoReview(original)
            container.memory.undo()
            _state.value = previous.copy(help = _state.value.help, setBreak = false, canUndo = false)
        }
    }

    /**
     * The learner's own sentence becomes the card's example: in the queue at once (so the rating
     * that follows keeps it) and in the deck.
     */
    fun saveOwnExample(card: SrsCardEntity, sentence: String) {
        val text = sentence.trim()
        if (text.isEmpty()) return
        val s = _state.value
        if (s.current?.id != card.id) return
        _state.value = s.copy(queue = listOf(card.copy(example = text)) + s.queue.drop(1))
        saving.launch { container.learning.setOwnExample(card.id, text) }
    }

    fun rate(rating: Rating) {
        val s = _state.value
        // The rating buttons appear where "show" was: a double tap must not grade the card.
        if (!s.revealed || SystemClock.elapsedRealtime() - revealedAt < DOUBLE_TAP_MILLIS) return
        submit(s, rating)
    }

    private fun submit(s: ReviewUiState, rating: Rating) {
        val card = s.current ?: return
        val rest = s.queue.drop(1)
        val again = rating == Rating.AGAIN
        val reviewed = s.reviewed + 1
        val moved = s.copy(
            queue = rest,
            revealed = false,
            grammarDone = false,
            grammarFeedback = null,
            reviewed = reviewed,
            // A pause after every full set, so a long queue comes in manageable pieces.
            setBreak = (rest.isNotEmpty() || again) && reviewed % SET_SIZE == 0,
            canUndo = false,
        )
        // The next card at once, without waiting for the storage. Only the very last card, when it is to come back, has to wait for its new dates.
        _state.value = if (rest.isEmpty() && again) s.copy(revealed = false, grammarDone = false, grammarFeedback = null) else moved
        GuidedSessionHolder.touch()
        saving.launch {
            val updated = container.learning.review(card, rating)
            container.memory.record(card.toState(), rating, today())
            // A word that used to slip and was still there on a later day is worth showing at the end of the session.
            val slipped = card.lapses > 0 || (card.repetitions == 0 && card.lastReviewedEpochDay != null)
            if (slipped && card.lastReviewedEpochDay != today() && !again && rating != Rating.HARD && Cards.kindOf(card.id) != CardKind.GRAMMAR) {
                GuidedSessionHolder.note { it.withLearned("${card.front}: ${card.back}") }
            }
            beforeLastRating = s to card
            val now = if (rest.isEmpty() && again) moved else _state.value
            // Cards marked "Again" come back at the end of this session.
            _state.value = now.copy(queue = if (again) now.queue + updated else now.queue, canUndo = true)
        }
    }

    companion object {
        /** Cards per set; after each set the learner chooses to continue or stop. */
        const val SET_SIZE = 20
        private const val FIRST_HELP = 3
        private const val DOUBLE_TAP_MILLIS = 350L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { ReviewViewModel(container) }
        }
    }
}

@Composable
fun ReviewScreen(onDone: () -> Unit, sessionNextLabel: String? = null) {
    val container = LocalAppContainer.current
    val vm: ReviewViewModel = viewModel(factory = ReviewViewModel.factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    val level = rememberLearnerLevel()
    LaunchedEffect(vm) { vm.refreshIfIdle(entering = true) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.refreshIfIdle(entering = false) }

    if (state.loading) {
        Box(Modifier.fillMaxSize()) { Loading(Modifier.align(Alignment.Center)) }
        return
    }
    val card = state.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (card == null) {
            Text(
                when {
                    state.reviewed > 0 -> "Finito! You reviewed ${state.reviewed} card(s). Ci vediamo domani."
                    state.newWaiting > 0 ->
                        "All done for today. New words come a few at a time, from tomorrow."
                    else -> "Nothing to review right now. Finish a lesson to add new words to your deck."
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(sessionNextLabel ?: "Back to Today") }
            if (state.canUndo) UndoButton(vm::undo)
            return@Column
        }
        if (state.setBreak) {
            Text("${state.reviewed} cards done", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${state.queue.size} left. Carry on, or stop here: the rest will keep until later.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = vm::continueAfterBreak, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("Continua")
            }
            OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(sessionNextLabel ?: "Stop for now")
            }
            if (state.canUndo) UndoButton(vm::undo)
            return@Column
        }
        val total = state.reviewed + state.queue.size
        ProgressBar(
            progress = { if (total == 0) 0f else state.reviewed.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
        )
        val kind = Cards.kindOf(card.id)
        val tip = state.currentTip
        val beginner = level in BEGINNER_LEVELS
        // Chosen when the card appears, so that it does not change its question under the learner's eyes.
        val help = remember(card.id, state.reviewed) { state.help[card.id] }
        var face by remember(card.id, state.reviewed) {
            // Without automatic sound the learner may be somewhere quiet, and a card to listen to would be no card.
            val face = CardFaces.of(card.repetitions, canHear = state.autoPlay, hasGap = help?.toUse == true && help.gap != null)
            mutableStateOf(if (kind == CardKind.RECOGNISE) face else CardFace.READ)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                when {
                    kind == CardKind.PRODUCE -> if (beginner) "Say it in Italian" else "Dillo in italiano"
                    kind == CardKind.GRAMMAR -> "Grammatica"
                    face == CardFace.GAP -> if (beginner) "Which word is missing?" else "Quale parola manca?"
                    face == CardFace.HEAR -> if (beginner) "Listen: what does it mean?" else "Ascolta: che cosa significa?"
                    else -> if (beginner) "What does it mean?" else "Che cosa significa?"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text("${state.queue.size} left", style = MaterialTheme.typography.labelMedium)
        }
        val today = LocalDate.now().toEpochDay()
        val whenBack: (Rating) -> String = { r ->
            if (r == Rating.AGAIN) "in this session" else Sm2.describeInterval(com.gleaped.italianlearning.domain.srs.Fsrs.review(card.toState(), r, today).let { (it.dueEpochDay - today).toInt() })
        }
        // Each showing of a card starts clean, also when "Again" brings it back in this session.
        key(card.id, state.reviewed) {
            when {
                tip != null -> GrammarCard(state, tip, vm, whenBack)
                kind == CardKind.PRODUCE -> ProduceCard(state, card, vm, whenBack, help)
                face == CardFace.GAP -> ProduceCard(state, card, vm, whenBack, help, asForm = true)
                else -> RecogniseCard(state, card, vm, whenBack, speak = kind != CardKind.GRAMMAR, help, face, onShowWord = { face = CardFace.READ })
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun UndoButton(onUndo: () -> Unit) {
    TextButton(onClick = onUndo, modifier = Modifier.fillMaxWidth()) { Text("Undo last rating") }
}


/** Italian shown, meaning recalled: tap to reveal, then rate. Also a grammar card whose challenge is gone. */
@Composable
private fun RecogniseCard(
    state: ReviewUiState,
    card: SrsCardEntity,
    vm: ReviewViewModel,
    whenBack: (Rating) -> String,
    speak: Boolean,
    help: CardHelp?,
    face: CardFace,
    onShowWord: () -> Unit,
) {
    val listening = face == CardFace.HEAR && !state.revealed
    if (face == CardFace.HEAR) LaunchedEffect(Unit) { vm.say(card) }
    Card(
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        onClick = { if (!state.revealed) vm.reveal() },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (listening) {
                FilledTonalIconButton(onClick = { vm.say(card) }, modifier = Modifier.size(88.dp)) {
                    Icon(painterResource(R.drawable.ic_volume), contentDescription = "Listen again", modifier = Modifier.size(40.dp))
                }
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                // Once the answer is out, any word of it can be looked up with a long press.
                if (state.revealed) {
                    LookupText(card.front, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                } else {
                    Text(inItalian(card.front), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                }
                if (speak) SpeakerButton(SpeakableText.forCard(card.front))
            }
            if (state.revealed) {
                HorizontalDivider()
                Text(
                    card.back,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                ExampleLine(card, help)
                if (Leeches.isLeech(card.lapses)) {
                    Text(
                        "This one keeps slipping. " + Leeches.tip(card.id),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Text(if (card.isNew) "Parola nuova · New word. A guess is fine." else "Tap to reveal", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (state.revealed) {
        // A word that keeps slipping gets a sentence of the learner's own: self-made, self-relevant
        // examples are remembered far better than given ones.
        if (Leeches.isLeech(card.lapses)) OwnSentence(card, onSave = { vm.saveOwnExample(card, it) })
        RatingChoices(onRate = vm::rate, whenBack = whenBack, newWord = card.isNew)
    } else {
        Button(onClick = vm::reveal, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
        if (listening) TextButton(onClick = onShowWord, modifier = Modifier.fillMaxWidth()) { Text("Show the word") }
        if (state.canUndo) UndoButton(vm::undo)
    }
}

/**
 * Meaning shown, Italian produced. The learner can say it into the microphone (checked by the
 * recogniser), type it (checked by the answer checker) or just say it to themselves and tap
 * "Show answer". Either way the learner still rates how it went.
 */
@Composable
private fun ProduceCard(
    state: ReviewUiState,
    card: SrsCardEntity,
    vm: ReviewViewModel,
    whenBack: (Rating) -> String,
    help: CardHelp?,
    /** The form the sentence needs is asked for ("vanno"), not the word as the card has it ("andare"). */
    asForm: Boolean = false,
) {
    val gap = help?.gap
    var typed by remember { mutableStateOf("") }
    var spoken by remember { mutableStateOf<SpokenRecall?>(null) }
    var micOff by remember { mutableStateOf(false) }
    // Another form of the word in the sentence would send the learner looking for that form, so only the word itself is left out.
    val context = when {
        asForm -> gap?.gapped
        gap != null && Cards.gradeRecall(gap.answer, card.front) == Verdict.CORRECT -> gap.gapped
        else -> remember(card.id) { Cards.cloze(card.example, card.front) }
    }
    fun gradeTyped(text: String): Verdict =
        if (asForm && gap != null) WordInSentence.grade(text, gap, card.front) else Cards.gradeRecall(text, card.front)
    Card(
        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(card.back, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            if (!state.revealed) {
                // The example with the word left out gives a context to recall it in.
                context?.let { Text(it, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center) }
            } else {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(card.front, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    SpeakerButton(SpeakableText.forCard(card.front))
                }
                ExampleLine(card, help)
            }
        }
    }
    if (state.revealed) {
        spoken?.let { s ->
            Surface(color = verdictColor(s.verdict), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Text(
                    when (s.verdict) {
                        Verdict.CORRECT -> "✓ You said: ${s.heard}"
                        Verdict.ALMOST -> "≈ The right word: ${s.heard}. Here it is “${gap?.answer}”."
                        Verdict.WRONG -> "✗ I heard: ${s.heard}"
                    },
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (spoken == null && typed.isNotBlank()) {
            val verdict = remember(typed) { gradeTyped(typed) }
            val rightWord = asForm && gap != null && verdict == Verdict.ALMOST && Cards.gradeRecall(typed, gap.answer) == Verdict.WRONG
            Surface(color = verdictColor(verdict), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Text(
                    when (verdict) {
                        Verdict.CORRECT -> "✓ You wrote: $typed"
                        Verdict.ALMOST -> if (rightWord) "≈ The right word: $typed. Here it is “${gap?.answer}”." else "≈ You wrote: $typed (check the accents)"
                        Verdict.WRONG -> "✗ You wrote: $typed"
                    },
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        val wrong = spoken?.let { it.heard.takeIf { _ -> it.verdict == Verdict.WRONG } }
            ?: typed.takeIf { spoken == null && it.isNotBlank() && gradeTyped(it) == Verdict.WRONG }
        if (wrong != null) OtherWordLine(wrong, right = card.front, back = card.back)
        RatingChoices(onRate = vm::rate, whenBack = whenBack, newWord = card.isNew)
    } else {
        if (state.speechEnabled && !micOff) {
            // Saying it is the default: retrieval out loud is speaking practice too.
            SpeechCapture(
                enabled = true,
                onResult = { heard ->
                    spoken = if (asForm && gap != null) WordInSentence.gradeSpoken(heard, gap, card.front) else Cards.gradeSpoken(heard, card.front)
                    vm.reveal()
                },
                onUnavailable = { micOff = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AnswerField(
            value = typed,
            onValueChange = { typed = it },
            enabled = true,
            onDone = vm::reveal,
            label = if (state.speechEnabled && !micOff) "Or type it" else "Type it, or just say it aloud",
        )
        CheckButton(enabled = true, onClick = vm::reveal, label = if (typed.isBlank()) "Show answer" else "Check")
        if (state.canUndo) UndoButton(vm::undo)
    }
}

/** What the wrong answer means, when it is a word of its own: it keeps the two apart the next time. */
@Composable
private fun OtherWordLine(answer: String, right: String, back: String) {
    val dictionary = LocalAppContainer.current.dictionary
    val note by produceState<String?>(null, answer, right) {
        value = OtherWord.asked(answer)?.let { dictionary.entryFor(it) }?.let { OtherWord.note(it, right, back) }
    }
    note?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
}

/** A grammar tip's quick challenge; the result rates the card, so there is nothing to self-assess. */
@Composable
private fun GrammarCard(
    state: ReviewUiState,
    tip: GrammarTip,
    vm: ReviewViewModel,
    whenBack: (Rating) -> String,
) {
    val challenge = tip.challenge ?: return
    val actions = remember(vm) {
        ExerciseActions(
            answer = vm::answerGrammar,
            continueWith = { vm.skipGrammar() },
            flashcardSeen = {},
        )
    }
    Text(tip.rule, style = MaterialTheme.typography.titleLarge)
    InstructionText(challenge, rememberLearnerLevel())
    ExerciseView(
        exercise = challenge,
        answered = state.grammarDone,
        autoPlay = state.autoPlay,
        speechEnabled = state.speechEnabled,
        actions = actions,
    )
    if (state.grammarDone) {
        state.grammarFeedback?.let { feedback ->
            Surface(color = verdictColor(feedback.verdict), shape = MaterialTheme.shapes.medium) {
                Box(Modifier.fillMaxWidth().padding(16.dp)) { FeedbackBody(feedback) }
            }
        }
        TipCard(tip)
        Button(onClick = vm::continueGrammar, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("Continue · back ${whenBack(state.grammarRating)}")
        }
    } else if (state.canUndo) {
        UndoButton(vm::undo)
    }
}

/** The sentence of this turn, and the lesson it was met in when it is not the card's own. */
@Composable
private fun ExampleLine(card: SrsCardEntity, help: CardHelp?) {
    val met = help?.sentence?.takeIf { it.from != null }
    val text = met?.text ?: card.example
    if (text.isNullOrBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        LookupText(text, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
        SpeakerButton(text, second = met?.man)
    }
    met?.from?.let {
        Text("Già incontrata in “$it”", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

/** "Write your own sentence" for a leech card; the sentence becomes the card's example. */
@Composable
private fun OwnSentence(card: SrsCardEntity, onSave: (String) -> Unit) {
    var text by remember(card.id) { mutableStateOf("") }
    var saved by remember(card.id) { mutableStateOf(false) }
    if (saved) {
        Text(
            "Saved. Your sentence is this card's example from now on.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        return
    }
    AnswerField(
        value = text,
        onValueChange = { text = it },
        enabled = true,
        onDone = {},
        label = "Your own sentence with “${SpeakableText.forCard(card.front)}”",
        singleLine = false,
        minLines = 2,
    )
    if (text.isNotBlank()) {
        if (Cards.cloze(text, card.front) == null) {
            Text(
                "Tip: use the word itself in the sentence, so it shows when the card comes back.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = {
            onSave(text)
            saved = true
        }) { Text("Keep this sentence as the example") }
    }
}
