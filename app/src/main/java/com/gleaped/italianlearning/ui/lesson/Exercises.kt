package com.gleaped.italianlearning.ui.lesson

import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.domain.speech.SaidEnough
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.SceneImage
import com.gleaped.italianlearning.domain.practice.FollowUp
import com.gleaped.italianlearning.data.writing.Drafts
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.speech.QuietSpeech
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.gleaped.italianlearning.domain.writing.SavedWriting
import com.gleaped.italianlearning.domain.progress.MockMarks
import com.gleaped.italianlearning.domain.writing.CeliCriterion
import com.gleaped.italianlearning.domain.writing.WritingMarks
import com.gleaped.italianlearning.domain.speech.PairSaid
import com.gleaped.italianlearning.domain.speech.SoundHint
import com.gleaped.italianlearning.domain.speech.SpokenWord
import com.gleaped.italianlearning.domain.speech.SpokenWords
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.R
import com.gleaped.italianlearning.content.ChooseMood
import com.gleaped.italianlearning.content.Conjugation
import com.gleaped.italianlearning.content.FindTrigger
import com.gleaped.italianlearning.content.MinimalPair
import com.gleaped.italianlearning.content.MinimalPairSay
import com.gleaped.italianlearning.content.Shadow
import com.gleaped.italianlearning.content.ListenOrder
import com.gleaped.italianlearning.content.ClozeText
import com.gleaped.italianlearning.content.GapListen
import com.gleaped.italianlearning.content.SortBuckets
import com.gleaped.italianlearning.content.Transform
import com.gleaped.italianlearning.content.ErrorCorrection
import com.gleaped.italianlearning.content.Exercise
import com.gleaped.italianlearning.content.Flashcard
import com.gleaped.italianlearning.content.FreeWrite
import com.gleaped.italianlearning.content.GapFill
import com.gleaped.italianlearning.content.GrammarNote
import com.gleaped.italianlearning.content.Invalid
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.content.ListenTranscribe
import com.gleaped.italianlearning.content.MatchPairs
import com.gleaped.italianlearning.content.MultipleChoice
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.content.Roleplay
import com.gleaped.italianlearning.content.SentenceBuild
import com.gleaped.italianlearning.content.SpeakRepeat
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.content.Translate
import com.gleaped.italianlearning.content.Unsupported
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.srs.Rating
import com.gleaped.italianlearning.speech.SpeechCapture
import com.gleaped.italianlearning.speech.TtsStatus
import com.gleaped.italianlearning.ui.components.ItalianExample
import com.gleaped.italianlearning.ui.components.ItalianText
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.WritingNotes
import com.gleaped.italianlearning.ui.components.RatingChoices
import com.gleaped.italianlearning.ui.components.RichText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import kotlin.math.roundToInt

/** A link from a grammar note to its page in the grammar reference. */
class RuleLink(val title: String, val open: () -> Unit)

/** Callbacks from an exercise to the lesson player. */
class ExerciseActions(
    val answer: (Feedback) -> Unit,
    val continueWith: (Verdict?) -> Unit,
    val flashcardSeen: (Flashcard) -> Unit,
    /** The reference topic for a grammar note, when one lists this unit. */
    val ruleFor: (GrammarNote) -> RuleLink? = { null },
)

@Composable
fun ExerciseView(
    exercise: Exercise,
    answered: Boolean,
    autoPlay: Boolean,
    speechEnabled: Boolean,
    actions: ExerciseActions,
    /** False inside a run of questions on one recording: the transcript waits until the last one. */
    revealTranscript: Boolean = true,
    /** False on a timed paper, where nothing is added to the answer. */
    followUp: Boolean = true,
) {
    when (exercise) {
        is GrammarNote -> GrammarNoteView(exercise, actions.ruleFor(exercise)) { actions.continueWith(null) }
        is Flashcard -> FlashcardView(exercise, actions)
        is MultipleChoice -> ChoiceView(exercise.prompt, null, exercise.options, exercise.answer, answered, actions)
        is GapFill -> GapFillView(exercise, answered, actions)
        is Conjugation -> ConjugationView(exercise, answered, actions)
        is SentenceBuild -> SentenceBuildView(exercise, answered, actions)
        is Translate -> TranslateView(exercise, answered, actions)
        is MatchPairs -> MatchPairsView(exercise, answered, actions)
        is ErrorCorrection -> ErrorCorrectionView(exercise, answered, actions)
        is ListenTranscribe -> ListenTranscribeView(exercise, answered, autoPlay, actions)
        is ListenChoose -> ChoiceView(exercise.question, exercise, exercise.options, exercise.answer, answered, actions, autoPlay, revealTranscript)
        is Reading -> ReadingView(exercise, answered, actions)
        is SpeakRepeat -> SpeakRepeatView(exercise, answered, speechEnabled, actions)
        is SpeakRespond -> SpeakRespondView(exercise, answered, speechEnabled, followUp, actions)
        is Roleplay -> RoleplayView(exercise, answered, autoPlay, speechEnabled, actions)
        is FreeWrite -> FreeWriteView(exercise, answered, sayIt = followUp && speechEnabled, actions)
        is ChooseMood -> ChooseMoodView(exercise, answered, actions)
        is FindTrigger -> FindTriggerView(exercise, answered, actions)
        is Transform -> TransformView(exercise, answered, actions)
        is SortBuckets -> SortBucketsView(exercise, answered, actions)
        is MinimalPair -> MinimalPairView(exercise, answered, actions)
        is Shadow -> ShadowView(exercise, answered, autoPlay, speechEnabled, actions)
        is MinimalPairSay -> MinimalPairSayView(exercise, answered, speechEnabled, actions)
        is ListenOrder -> ListenOrderView(exercise, answered, actions)
        is GapListen -> GapListenView(exercise, answered, autoPlay, actions)
        is ClozeText -> ClozeTextView(exercise, answered, actions)
        is Unsupported -> UnavailableView("This exercise type (\"${exercise.type}\") needs a newer version of the app.") { actions.continueWith(null) }
        is Invalid -> UnavailableView("This exercise could not be loaded.") { actions.continueWith(null) }
    }
}

@Composable
private fun UnavailableView(message: String, onSkip: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
        CheckButton(enabled = true, onClick = onSkip, label = "Skip")
    }
}

// ---------------------------------------------------------------- grammar_note

@Composable
private fun GrammarNoteView(e: GrammarNote, rule: RuleLink?, onContinue: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (e.title.isNotBlank()) Text(e.title, style = MaterialTheme.typography.headlineSmall)
        RichText(e.body)
        e.image?.let { SceneImage(it, e.imageText) }
        if (e.examples.isNotEmpty()) {
            SectionLabel("Esempi")
            e.examples.forEach { ex ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)) {
                        ItalianExample(ex.it, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                        if (ex.en.isNotBlank()) {
                            Text(ex.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (rule != null) {
            TextButton(onClick = rule.open, contentPadding = ButtonDefaults.TextButtonContentPadding) {
                Text("Vedi la regola: ${rule.title}", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }
        CheckButton(enabled = true, onClick = onContinue, label = "Continua")
    }
}

// ---------------------------------------------------------------- flashcard

@Composable
private fun FlashcardView(e: Flashcard, actions: ExerciseActions) {
    var flipped by remember { mutableStateOf(false) }
    LaunchedEffect(e) { actions.flashcardSeen(e) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            onClick = { flipped = !flipped },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(e.front, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    SpeakerButton(SpeakableText.forCard(e.front))
                }
                if (flipped) {
                    HorizontalDivider()
                    Text(e.back, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    e.example?.let { ex ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LookupText(ex, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
                            SpeakerButton(ex)
                        }
                    }
                } else {
                    Text("Tap to flip", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (flipped) {
            RatingChoices(onRate = { actions.continueWith(ratingVerdict(it)) })
            Text(
                "This card is now in your review deck.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            CheckButton(enabled = true, onClick = { flipped = true }, label = "Show answer")
        }
    }
}

private fun ratingVerdict(r: Rating): Verdict = when (r) {
    Rating.AGAIN -> Verdict.WRONG
    Rating.HARD -> Verdict.ALMOST
    Rating.GOOD, Rating.EASY -> Verdict.CORRECT
}

// ---------------------------------------------------------------- multiple_choice / listen_choose

@Composable
private fun ChoiceView(
    prompt: String,
    listen: ListenChoose?,
    options: List<String>,
    answer: Int,
    answered: Boolean,
    actions: ExerciseActions,
    autoPlay: Boolean = false,
    revealTranscript: Boolean = true,
) {
    var selected by remember { mutableIntStateOf(-1) }
    // Shown in a fresh random order each time, so the position of the right answer says nothing.
    val order = remember(options) { shuffledOrder(options.size) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (listen != null) {
            ListenControls(listen.audioText, autoPlay = autoPlay, revealAfterAnswer = answered && revealTranscript, talkers = listen.talkers)
        }
        if (prompt.isNotBlank()) {
            LookupText(prompt, style = MaterialTheme.typography.titleLarge)
        }
        order.forEach { i ->
            OptionButton(
                text = options[i],
                selected = selected == i,
                answered = answered,
                isCorrect = i == answer,
                onClick = {
                    selected = i
                    val r = Grader.gradeChoice(i, answer, options)
                    actions.answer(Feedback(r.verdict, expected = r.expected))
                },
            )
        }
    }
}

/** Display order for [size] answer options: indexes into the original list, shuffled. */
internal fun shuffledOrder(size: Int): List<Int> = (0 until size).shuffled()

// ---------------------------------------------------------------- listening helpers

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListenControls(
    audioText: String,
    autoPlay: Boolean,
    revealAfterAnswer: Boolean,
    slowByDefault: Boolean = false,
    talkers: Int = 1,
    /** Starts with the man's voice (true) or the woman's (false); null lets a lone line's text choose. */
    second: Boolean? = null,
) {
    val tts = LocalAppContainer.current.tts
    val status by tts.status.collectAsState()
    var revealed by remember { mutableStateOf(false) }
    // Sound training: every play uses the next recorded voice, starting from a random one.
    var talker by remember(audioText) { mutableIntStateOf((0 until talkers.coerceIn(1, 6)).random()) }
    val play = { slow: Boolean ->
        val many = talkers.coerceIn(1, 6)
        if (many > 1) {
            talker = (talker + 1) % many
            if (!tts.speakTalker(audioText, talker, slow)) tts.speak(audioText, slow, second = second, dialogue = true)
        } else {
            tts.speak(audioText, slow, second = second, dialogue = true)
        }
    }
    LaunchedEffect(audioText, status) {
        if (autoPlay && status == TtsStatus.READY) {
            if (talkers > 1 && tts.speakTalker(audioText, talker, slowByDefault)) Unit
            else tts.speak(audioText, slowByDefault, second = second, dialogue = true)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalButton(onClick = { play(slowByDefault) }) {
                Icon(painterResource(R.drawable.ic_volume), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Play")
            }
            if (!LocalExamConditions.current) {
                OutlinedButton(onClick = { play(true) }) {
                    Icon(painterResource(R.drawable.ic_slow), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Slowly")
                }
                OutlinedButton(onClick = { tts.speak(audioText, second = second, dialogue = true, fast = true) }) { Text("Faster") }
            }
        }
        when (status) {
            TtsStatus.NO_ITALIAN_VOICE, TtsStatus.UNAVAILABLE -> {
                Text(
                    "Italian text-to-speech isn't available. Install the Italian voice in Android settings " +
                        "(Text-to-speech output), or read the text instead.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (!revealed) TextButton(onClick = { revealed = true }) { Text("Show text") }
            }
            else -> Unit
        }
        if (revealed || revealAfterAnswer) {
            LookupText(audioText, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
        }
    }
}

// ---------------------------------------------------------------- gap_fill

private val CUE = Regex("\\s*\\([^)]*\\)")

@Composable
private fun GapFillView(e: GapFill, answered: Boolean, actions: ExerciseActions) {
    var input by remember { mutableStateOf("") }
    val check = {
        val r = Grader.gradeTyped(input, e.answers, freedom = Freedom.FORM)
        // The whole sentence is compared, without a cue in brackets: what the gap needs depends on the words around it.
        val plain = e.sentence.replace(CUE, "")
        actions.answer(
            Feedback(
                r.verdict,
                expected = e.sentence.replace("___", r.expected),
                note = r.note,
                given = plain.replace("___", input.trim()),
                target = plain.replace("___", r.expected),
            ),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LookupText(e.sentence.replace("___", "_____"), style = MaterialTheme.typography.titleLarge)
        e.hint?.let { Hint(it) }
        AnswerField(input, { input = it }, enabled = !answered, onDone = check)
        CheckButton(enabled = !answered && input.isNotBlank(), onClick = check)
        // Read the whole sentence aloud; the missing word is picked out of it.
        SayInstead(answered, e.answers, freedom = Freedom.FORM) { heard ->
            input = heard
            check()
        }
    }
}

// ---------------------------------------------------------------- conjugation

@Composable
private fun ConjugationView(e: Conjugation, answered: Boolean, actions: ExerciseActions) {
    val inputs = remember { mutableStateListOf(*Array(e.items.size) { "" }) }
    val results = remember { mutableStateListOf<Verdict?>(*arrayOfNulls<Verdict>(e.items.size)) }
    val check = {
        val verdicts = e.items.mapIndexed { i, item -> Grader.gradeConjugation(inputs[i], item.answer).verdict }
        verdicts.forEachIndexed { i, v -> results[i] = v }
        val overall = Grader.combine(verdicts)
        val missed = e.items.filterIndexed { i, _ -> verdicts[i] != Verdict.CORRECT }
            .joinToString("\n") { "${it.person}: ${it.answer}" }
        actions.answer(
            Feedback(
                overall,
                expected = missed.ifBlank { null },
                note = if (verdicts.any { it == Verdict.ALMOST }) Grader.ACCENT_NOTE else null,
                expectedLabel = "Correct forms",
            ),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LookupText(e.verb, style = MaterialTheme.typography.headlineSmall)
        if (e.tense.isNotBlank()) Text(e.tense, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
        e.items.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.person, modifier = Modifier.width(96.dp), style = MaterialTheme.typography.bodyLarge)
                val last = i == e.items.lastIndex
                AnswerField(
                    value = inputs[i],
                    onValueChange = { inputs[i] = it },
                    enabled = !answered,
                    onDone = { if (last && inputs.any { it.isNotBlank() }) check() },
                    label = "",
                    modifier = Modifier.weight(1f),
                    spoken = item.person to when (results[i]) {
                        Verdict.CORRECT -> "Correct"
                        Verdict.ALMOST -> "Almost"
                        Verdict.WRONG -> "Not correct"
                        null -> null
                    },
                    imeAction = if (last) ImeAction.Done else ImeAction.Next,
                )
                val v = results[i]
                Text(
                    text = when (v) {
                        Verdict.CORRECT -> "✓"
                        Verdict.ALMOST -> "≈"
                        Verdict.WRONG -> "✗"
                        null -> ""
                    },
                    modifier = Modifier.width(28.dp).padding(start = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        CheckButton(enabled = !answered && inputs.any { it.isNotBlank() }, onClick = check)
    }
}

// ---------------------------------------------------------------- sentence_build

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceBuildView(e: SentenceBuild, answered: Boolean, actions: ExerciseActions) {
    val allTiles = remember(e) { e.tiles + e.distractors }
    val order = remember(e) { allTiles.indices.shuffled() }
    val chosen = remember(e) { mutableStateListOf<Int>() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (e.translation.isNotBlank()) Text(e.translation, style = MaterialTheme.typography.titleLarge)
        OutlinedCard(modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
            FlowRow(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                chosen.toList().forEach { idx ->
                    Button(onClick = { chosen.remove(idx) }, enabled = !answered) { Text(allTiles[idx]) }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            order.filter { it !in chosen }.forEach { idx ->
                OutlinedButton(onClick = { chosen.add(idx) }, enabled = !answered) { Text(allTiles[idx]) }
            }
        }
        CheckButton(enabled = !answered && chosen.isNotEmpty(), onClick = {
            val r = Grader.gradeSentenceBuild(chosen.map { allTiles[it] }, e.tiles, e.accepted)
            actions.answer(Feedback(r.verdict, expected = r.expected))
        })
    }
}

// ---------------------------------------------------------------- translate

@Composable
private fun TranslateView(e: Translate, answered: Boolean, actions: ExerciseActions) {
    // Up to a thousand right wordings: they are written out, and the answer is held against them, away from the main thread.
    val also by produceState<List<String>?>(null, e) { value = withContext(Dispatchers.Default) { e.alsoRight() } }
    val all = remember(e, also) { e.answers + also.orEmpty() }
    var input by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val check: () -> Unit = check@{
        if (checking) return@check
        checking = true
        val said = input
        scope.launch {
            // Only Italian answers say anything about Italian mistakes.
            val italian = !e.fromItalian
            val freedom = if (italian) Freedom.MEANING else Freedom.ENGLISH
            val (r, other) = withContext(Dispatchers.Default) {
                val graded = Grader.gradeTranslation(said, e.answers, also ?: e.alsoRight(), freedom)
                graded to (graded.verdict == Verdict.CORRECT && Grader.gradeTyped(said, e.answers, freedom = freedom).verdict != Verdict.CORRECT)
            }
            checking = false
            actions.answer(
                Feedback(
                    r.verdict,
                    expected = r.expected,
                    // Right in the learner's own words: the course's wording is one more way to say it.
                    expectedLabel = if (other) "You can also say" else "Answer",
                    note = r.note,
                    given = said.takeIf { italian },
                    target = r.expected.takeIf { italian },
                ),
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (e.joins) {
            LookupText(e.source, style = MaterialTheme.typography.titleLarge)
        } else if (e.fromItalian) {
            ItalianText(e.source, style = MaterialTheme.typography.titleLarge)
        } else {
            Text(e.source, style = MaterialTheme.typography.titleLarge)
        }
        AnswerField(input, { input = it }, enabled = !answered && !checking, onDone = check, singleLine = false, minLines = 2, accentKeys = !e.fromItalian, imeAction = ImeAction.Done)
        CheckButton(enabled = !answered && !checking && input.isNotBlank(), onClick = check)
        if (!e.fromItalian) {
            SayInstead(answered, all, allowSlip = true, freedom = Freedom.MEANING) { heard ->
                input = heard
                check()
            }
        }
    }
}

// ---------------------------------------------------------------- match_pairs

@Composable
private fun MatchPairsView(e: MatchPairs, answered: Boolean, actions: ExerciseActions) {
    val rightOrder = remember(e) { e.pairs.indices.shuffled() }
    val matched = remember(e) { mutableStateListOf<Int>() }
    var selectedLeft by remember(e) { mutableIntStateOf(-1) }
    var selectedRight by remember(e) { mutableIntStateOf(-1) }
    var wrongFlash by remember(e) { mutableIntStateOf(-1) }
    var mistakes by remember(e) { mutableIntStateOf(0) }
    val join: (Int, Int) -> Unit = { left, right ->
        selectedRight = -1
        if (left == right) {
            matched.add(right)
            selectedLeft = -1
            wrongFlash = -1
            if (matched.size == e.pairs.size) {
                actions.answer(Feedback(Grader.gradeMatchPairs(mistakes), note = if (mistakes > 0) "$mistakes wrong attempt(s)" else null))
            }
        } else {
            mistakes++
            selectedLeft = left
            wrongFlash = right
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tap two that belong together, one on each side.", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                e.pairs.forEachIndexed { i, pair ->
                    OptionButton(
                        text = pair.left,
                        selected = selectedLeft == i,
                        answered = i in matched,
                        isCorrect = i in matched,
                        onClick = {
                            wrongFlash = -1
                            if (selectedRight >= 0) join(i, selectedRight) else selectedLeft = i
                        },
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rightOrder.forEach { j ->
                    OptionButton(
                        text = e.pairs[j].right,
                        selected = wrongFlash == j || selectedRight == j,
                        answered = j in matched || wrongFlash == j,
                        isCorrect = j in matched,
                        onClick = {
                            if (answered) return@OptionButton
                            wrongFlash = -1
                            if (selectedLeft >= 0) join(selectedLeft, j) else selectedRight = j
                        },
                    )
                }
            }
        }
        if (wrongFlash >= 0) {
            TextButton(onClick = { wrongFlash = -1 }) { Text("Not a match — try again") }
        }
    }
}

// ---------------------------------------------------------------- error_correction

@Composable
private fun ErrorCorrectionView(e: ErrorCorrection, answered: Boolean, actions: ExerciseActions) {
    var input by remember { mutableStateOf(e.sentence) }
    val check = {
        val r = Grader.gradeTyped(input, e.answers, freedom = Freedom.FORM, unchanged = e.sentence)
        actions.answer(Feedback(r.verdict, expected = r.expected, note = r.note, given = input, target = r.expected))
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LookupText(e.sentence, style = MaterialTheme.typography.titleLarge)
        AnswerField(input, { input = it }, enabled = !answered, onDone = { if (input != e.sentence) check() }, label = "Corrected sentence", singleLine = false, minLines = 2, imeAction = ImeAction.Done)
        CheckButton(enabled = !answered && input.isNotBlank(), onClick = check)
        SayInstead(answered, e.answers, freedom = Freedom.FORM) { heard ->
            input = heard
            check()
        }
    }
}

// ---------------------------------------------------------------- listen_transcribe

@Composable
private fun ListenTranscribeView(e: ListenTranscribe, answered: Boolean, autoPlay: Boolean, actions: ExerciseActions) {
    var input by remember { mutableStateOf("") }
    val check = {
        val r = Grader.gradeTyped(input, e.answers, allowSlip = true)
        actions.answer(Feedback(r.verdict, expected = r.expected, note = r.note, given = input, target = r.expected, dictation = true))
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ListenControls(e.audioText, autoPlay = autoPlay, revealAfterAnswer = false, slowByDefault = e.slow)
        AnswerField(input, { input = it }, enabled = !answered, onDone = check, label = "What did you hear?", singleLine = false, minLines = 2, imeAction = ImeAction.Done)
        CheckButton(enabled = !answered && input.isNotBlank(), onClick = check)
    }
}

// ---------------------------------------------------------------- reading

@Composable
private fun ReadingView(e: Reading, answered: Boolean, actions: ExerciseActions) {
    val picks = remember(e) { mutableStateListOf(*Array(e.questions.size) { -1 }) }
    val orders = remember(e) { e.questions.map { shuffledOrder(it.options.size) } }
    val known = com.gleaped.italianlearning.ui.components.rememberKnownWords()
    var markNew by remember { mutableStateOf(MarkNewWords.on) }
    val exam = LocalExamConditions.current
    val audible = !exam && com.gleaped.italianlearning.domain.reading.ReadAlong.canBeRead(e.passage)
    var readAlong by remember(e) { mutableStateOf(false) }
    val newWords = remember(e, known) { known?.takeIf { !exam }?.let { com.gleaped.italianlearning.domain.coverage.TextCoverage.unknownWords(e.passage, it) }.orEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (e.title.isNotBlank()) Text(e.title, style = MaterialTheme.typography.headlineSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Reading while listening: one sentence at a time, highlighted as it is heard.
            if (audible) ChoiceChip(selected = readAlong, onClick = { readAlong = !readAlong }, label = { Text("Leggi e ascolta") })
            if (newWords.isNotEmpty() && !readAlong) {
                // New words marked: the learner sees at a glance where the stretch is, and long-presses only those.
                ChoiceChip(
                    selected = markNew,
                    onClick = {
                        markNew = !markNew
                        MarkNewWords.on = markNew
                    },
                    label = { Text("Mark new words (${newWords.size})") },
                )
            }
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                if (readAlong) {
                    ReadAlongPassage(e.passage)
                } else {
                    RichText(e.passage, markUnknown = known?.takeIf { markNew && !exam })
                    if (audible) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { SpeakerButton(e.passage) }
                }
            }
        }
        e.questions.forEachIndexed { qi, q ->
            LookupText(q.question, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            orders[qi].forEach { oi ->
                OptionButton(
                    text = q.options[oi],
                    selected = picks[qi] == oi,
                    answered = answered,
                    isCorrect = oi == q.answer,
                    onClick = { picks[qi] = oi },
                )
            }
        }
        if (e.questions.isEmpty()) {
            CheckButton(enabled = true, onClick = { actions.continueWith(null) }, label = "Continua")
        } else {
            CheckButton(enabled = !answered && picks.none { it < 0 }, onClick = {
                val verdicts = e.questions.mapIndexed { i, q -> if (picks[i] == q.answer) Verdict.CORRECT else Verdict.WRONG }
                val right = verdicts.count { it == Verdict.CORRECT }
                actions.answer(Feedback(Grader.combine(verdicts), note = "$right of ${verdicts.size} correct", share = right.toDouble() / verdicts.size))
            })
        }
    }
}

// ---------------------------------------------------------------- speaking

private fun heardNote(heard: String, percent: Int? = null): String =
    "We heard: “$heard”" + (percent?.let { " ($it% of the words)" } ?: "")

/** Shared mic / type-instead / skip block. Calls [onResponses] with the recogniser's alternatives or typed text. */
@Composable
internal fun SpeakOrType(
    answered: Boolean,
    speechEnabled: Boolean,
    onResponses: (List<String>) -> Unit,
    onSkip: () -> Unit,
    expected: String? = null,
    /** True where one answer follows another (a conversation): the box is empty again for the next one. */
    clearAfterAnswer: Boolean = false,
    /** See SpeechCapture: each new number opens the microphone. */
    listenNow: Int = 0,
    onSilence: () -> Unit = {},
    onFailure: () -> Unit = {},
    /** See SpeechCapture: longer where the words are the learner's own. */
    patience: Patience = Patience.REPEATING,
    /** See [SpeechFallbackRow]. */
    between: (@Composable () -> Unit)? = null,
    /** Whether the learner types instead of speaking; passed in where the choice must outlast this one answer. */
    typingChosen: MutableState<Boolean> = remember { mutableStateOf(!speechEnabled) },
    skipLabel: String = "Skip",
) {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    // "Can't talk now" applies at once, also to the step on screen.
    val quiet = QuietSpeech.active(settings?.quietSpeechUntilMillis ?: 0L, System.currentTimeMillis())
    var chosenTyping by typingChosen
    val typing = chosenTyping || quiet
    var unavailableReason by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    fun submitTyped() {
        val typed = input
        if (clearAfterAnswer) input = ""
        onResponses(listOf(typed))
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!typing) {
            SpeechCapture(
                enabled = !answered,
                onResult = onResponses,
                expected = expected,
                listenNow = listenNow,
                onSilence = onSilence,
                onFailure = onFailure,
                patience = patience,
                onUnavailable = { reason ->
                    unavailableReason = when (reason) {
                        com.gleaped.italianlearning.speech.SpeechUnavailable.PERMISSION_DENIED ->
                            "Microphone permission was not granted, so let's type instead. You can allow it later in Android settings."
                        com.gleaped.italianlearning.speech.SpeechUnavailable.NO_RECOGNIZER ->
                            "No speech recogniser is available on this device, so let's type instead."
                        com.gleaped.italianlearning.speech.SpeechUnavailable.LANGUAGE_UNAVAILABLE ->
                            "Italian speech recognition isn't installed, so let's type instead."
                    }
                    chosenTyping = true
                },
            )
        } else {
            unavailableReason?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            if (quiet) {
                Text(
                    "Speaking is paused for now, so type your answer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            val field = @Composable { modifier: Modifier ->
                AnswerField(
                    value = input,
                    onValueChange = { input = it },
                    enabled = !answered,
                    onDone = { if (input.isNotBlank()) submitTyped() },
                    modifier = modifier,
                    label = "Type your answer in Italian",
                    singleLine = false,
                    minLines = if (clearAfterAnswer) 1 else 2,
                    // In a conversation the keyboard stays open for the next answer.
                    imeAction = if (clearAfterAnswer) ImeAction.Send else ImeAction.Done,
                )
            }
            if (clearAfterAnswer) {
                // In a conversation the words are said to somebody, not checked. One line high, so the scene stays in view above the keyboard.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    field(Modifier.weight(1f))
                    Button(onClick = { submitTyped() }, enabled = !answered && input.isNotBlank()) { Text("Send") }
                }
            } else {
                field(Modifier)
                CheckButton(enabled = !answered && input.isNotBlank(), onClick = { submitTyped() })
            }
        }
        if (!answered) {
            SpeechFallbackRow(showTypeInstead = !typing, onTypeInstead = { chosenTyping = true }, onSkip = onSkip, enabled = true, between = between, skipLabel = skipLabel)
            if (quiet) {
                TextButton(onClick = {
                    chosenTyping = false
                    container.appScope.launch { container.settings.setQuietSpeechUntil(0L) }
                }) { Text("I can talk again: use the microphone") }
            } else if (!typing && !clearAfterAnswer) {
                // In a conversation "Type instead" already lasts to the end of the scene.
                TextButton(onClick = {
                    val until = QuietSpeech.until(System.currentTimeMillis())
                    container.appScope.launch { container.settings.setQuietSpeechUntil(until) }
                }) { Text("Can't talk now: type for the next hour") }
            }
        }
    }
}

@Composable
private fun SpeakRepeatView(e: SpeakRepeat, answered: Boolean, speechEnabled: Boolean, actions: ExerciseActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ItalianText(e.text, style = MaterialTheme.typography.headlineSmall, second = e.manVoice)
        e.translation?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(8.dp))
        SpeakOrType(
            answered = answered,
            speechEnabled = speechEnabled,
            expected = e.text,
            onResponses = { alternatives ->
                val (verdict, score) = Grader.gradeSpeakRepeat(alternatives, e.text)
                val best = alternatives.maxByOrNull { Grader.wordOverlap(it, e.text) }.orEmpty()
                actions.answer(
                    Feedback(
                        verdict,
                        expected = e.text,
                        secondVoice = e.manVoice,
                        note = heardNote(best, (score * 100).roundToInt()),
                        spoken = SpokenWords.mark(best, e.text),
                        soundHint = SoundHint.of(best, e.text),
                    ),
                )
            },
            onSkip = { actions.continueWith(null) },
        )
        if (answered && speechEnabled) CompareTake(e.text, second = e.manVoice)
    }
}

@Composable
private fun SpeakRespondView(e: SpeakRespond, answered: Boolean, speechEnabled: Boolean, followUp: Boolean, actions: ExerciseActions) {
    var question by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        e.image?.let { SceneImage(it, e.imageText) }
        val said = remember(e) { SpeakableText.italianPart(e.prompt) }
        if (said.isEmpty()) {
            LookupText(e.prompt, style = MaterialTheme.typography.titleLarge)
        } else {
            ItalianText(e.prompt, style = MaterialTheme.typography.titleLarge, speak = said, second = e.manVoice)
        }
        e.promptHelp?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (e.keywords.isNotEmpty() && e.showKeywords) {
            Text(
                "Try to use: " + e.keywords.joinToString(", ") { Grader.keywordLabel(it) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SpeakOrType(
            answered = answered,
            speechEnabled = speechEnabled,
            patience = Patience.THINKING,
            onResponses = { alternatives ->
                val (marked, used) = Grader.gradeKeywords(alternatives, e.keywords)
                val heard = alternatives.firstOrNull().orEmpty()
                // "È più meglio" has the right word in it and is still the old slip.
                val sameSlip = !e.showKeywords && LearnerErrors.find(heard).any { it.better in e.keywords }
                val verdict = if (sameSlip && marked == Verdict.CORRECT) Verdict.ALMOST else marked
                val note = heardNote(heard) +
                    (if (e.keywords.isNotEmpty() && e.showKeywords) "\nKeywords used: ${used.size} of ${e.keywords.size}" else "") +
                    SaidEnough.nudge(heard, e.modelAnswer)?.let { "\n$it" }.orEmpty()
                if (followUp) question = FollowUp.after(heard)
                actions.answer(Feedback(verdict, expected = e.modelAnswer.ifBlank { null }, secondVoice = e.manVoice.takeUnless { e.modelInOwnVoice }, note = note, expectedLabel = "Model answer", guesses = alternatives))
            },
            onSkip = { actions.continueWith(null) },
        )
        question?.takeIf { answered }?.let { FollowUpCard(it, e.manVoice, speechEnabled) }
    }
}

/** One more question about what the learner just said, as a listener or an examiner would ask. Optional and never marked. */
@Composable
private fun FollowUpCard(question: String, manVoice: Boolean, speechEnabled: Boolean) {
    var reply by remember(question) { mutableStateOf<String?>(null) }
    var closed by remember(question) { mutableStateOf(false) }
    if (closed) return
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ItalianText(question, style = MaterialTheme.typography.titleMedium, second = manVoice)
            val said = reply
            if (said == null) {
                SpeakOrType(
                    answered = false,
                    speechEnabled = speechEnabled,
                    patience = Patience.THINKING,
                    onResponses = { reply = it.firstOrNull().orEmpty() },
                    onSkip = { closed = true },
                )
            } else {
                Text("“$said”", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "You kept the conversation going. This one isn't marked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- shadow, say-the-word, order, listen-and-fill

@Composable
private fun ShadowView(e: Shadow, answered: Boolean, autoPlay: Boolean, speechEnabled: Boolean, actions: ExerciseActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ListenControls(e.text, autoPlay = autoPlay, revealAfterAnswer = true, second = e.manVoice)
        LookupText(e.text, style = MaterialTheme.typography.titleLarge)
        e.translation?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        SpeakOrType(
            answered = answered,
            speechEnabled = speechEnabled,
            expected = e.text,
            onResponses = { alternatives ->
                val (verdict, score) = Grader.gradeSpeakRepeat(alternatives, e.text)
                val best = alternatives.maxByOrNull { Grader.wordOverlap(it, e.text) }.orEmpty()
                actions.answer(
                    Feedback(verdict, expected = e.text, secondVoice = e.manVoice, note = heardNote(best, (score * 100).roundToInt()), spoken = SpokenWords.mark(best, e.text), soundHint = SoundHint.of(best, e.text)),
                )
            },
            onSkip = { actions.continueWith(null) },
        )
        if (answered && speechEnabled) CompareTake(e.text, second = e.manVoice)
    }
}

@Composable
private fun MinimalPairSayView(e: MinimalPairSay, answered: Boolean, speechEnabled: Boolean, actions: ExerciseActions) {
    val target = e.words.getOrElse(e.target) { "" }
    val other = e.words.firstOrNull { it != target }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        e.words.forEachIndexed { i, w ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(w, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                e.translations.getOrNull(i)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                SpeakerButton(w, second = e.manVoice)
            }
        }
        Text("Say: “$target”", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        SpeakOrType(
            answered = answered,
            speechEnabled = speechEnabled,
            onResponses = { alternatives ->
                val said = PairSaid.judge(alternatives, target, other)
                val (verdict, note) = when (said) {
                    PairSaid.Said.TARGET -> Verdict.CORRECT to "We heard “$target”."
                    PairSaid.Said.OTHER -> Verdict.WRONG to "We heard “$other” instead of “$target”. Listen to both once more."
                    PairSaid.Said.CLOSER_TO_OTHER -> Verdict.ALMOST to "It sounded closer to “$other”. Listen to both once more."
                    PairSaid.Said.UNCLEAR -> Verdict.ALMOST to "We couldn't tell which word you said. " + heardNote(alternatives.firstOrNull().orEmpty())
                }
                actions.answer(Feedback(verdict, expected = target, secondVoice = e.manVoice, note = note, soundHint = if (said == PairSaid.Said.OTHER || said == PairSaid.Said.CLOSER_TO_OTHER) SoundHint.between(target, other) else null))
            },
            onSkip = { actions.continueWith(null) },
        )
        if (answered && speechEnabled && target.isNotBlank()) CompareTake(target, second = e.manVoice)
    }
}

@Composable
private fun ListenOrderView(e: ListenOrder, answered: Boolean, actions: ExerciseActions) {
    val order = remember(e) {
        var shuffled = shuffledOrder(e.sentences.size)
        var tries = 0
        while (e.sentences.size > 1 && shuffled == e.sentences.indices.toList() && tries++ < 10) shuffled = shuffledOrder(e.sentences.size)
        shuffled
    }
    val picked = remember(e) { mutableStateListOf<Int>() }
    val men = remember(e) { e.voices() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(e.question, style = MaterialTheme.typography.titleMedium)
        order.forEachIndexed { line, i ->
            val place = picked.indexOf(i)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeakerButton(e.sentences[i], label = "Listen to line ${line + 1}", second = men[i])
                OutlinedButton(
                    // A second tap takes the line back.
                    onClick = { if (place < 0) picked.add(i) else picked.remove(i) },
                    enabled = !answered,
                    modifier = Modifier.weight(1f).semantics {
                        contentDescription = if (place < 0) "Place line ${line + 1}" else "Line ${line + 1} is number ${place + 1}. Tap to take it back"
                    },
                ) { Text(if (place >= 0) "${place + 1}" else "Tap to place") }
                if (answered) LookupText(e.sentences[i], style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(2f))
            }
        }
        if (!answered) TextButton(onClick = { picked.clear() }) { Text("Start again") }
        CheckButton(enabled = !answered && picked.size == e.sentences.size, onClick = {
            val right = picked.toList() == e.sentences.indices.toList()
            actions.answer(
                Feedback(
                    if (right) Verdict.CORRECT else Verdict.WRONG,
                    expected = e.sentences.joinToString("  "),
                    expectedLabel = "Right order",
                ),
            )
        })
    }
}

@Composable
private fun GapListenView(e: GapListen, answered: Boolean, autoPlay: Boolean, actions: ExerciseActions) {
    val parts = remember(e) { e.text.split("___") }
    val inputs = remember(e) { mutableStateListOf(*Array(e.answers.size) { "" }) }
    val check = {
        val results = e.answers.mapIndexed { i, a -> Grader.gradeTyped(inputs.getOrElse(i) { "" }, listOf(a), allowSlip = true).verdict }
        val right = results.count { it == Verdict.CORRECT }
        actions.answer(
            Feedback(
                Grader.combine(results),
                expected = e.answers.joinToString(", "),
                expectedLabel = "Missing words",
                note = "$right of ${results.size} words right",
                share = right.toDouble() / results.size,
            ),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ListenControls(e.audioText, autoPlay = autoPlay, revealAfterAnswer = answered)
        GapText(parts, inputs)
        e.answers.indices.forEach { i ->
            AnswerField(
                value = inputs[i],
                onValueChange = { inputs[i] = it },
                enabled = !answered,
                // The keyboard's key marks only a text with every gap filled, as the button does.
                onDone = { if (inputs.all { it.isNotBlank() }) check() },
                label = "Word ${i + 1}",
                imeAction = if (i == e.answers.lastIndex) ImeAction.Done else ImeAction.Next,
            )
        }
        CheckButton(enabled = !answered && inputs.all { it.isNotBlank() }, onClick = check)
    }
}

/** A text with numbered gaps; a word typed below shows in its place, so the sentence can be read as it will be. */
@Composable
private fun GapText(parts: List<String>, inputs: List<String>) {
    val filled = SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    Text(
        buildAnnotatedString {
            parts.forEachIndexed { i, part ->
                append(part)
                if (i < parts.lastIndex) {
                    append("[${i + 1}]")
                    val word = inputs.getOrNull(i)?.trim().orEmpty()
                    if (word.isNotEmpty()) withStyle(filled) { append(" $word") }
                }
            }
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

private const val NOT_PLACED = -1

/**
 * A text with gaps and its words beneath. A tapped word goes into the first empty gap; tapped
 * again, it comes back. [placed] holds the word (by its place in [bank]) in each gap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GapWords(parts: List<String>, inputs: MutableList<String>, bank: List<String>, placed: MutableList<Int>, answered: Boolean) {
    val next = placed.indexOf(NOT_PLACED)
    val filled = SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    val here = SpanStyle(fontWeight = FontWeight.Bold, background = MaterialTheme.colorScheme.secondaryContainer, color = MaterialTheme.colorScheme.onSecondaryContainer)
    Text(
        buildAnnotatedString {
            parts.forEachIndexed { i, part ->
                append(part)
                when {
                    i == parts.lastIndex -> Unit
                    placed[i] != NOT_PLACED -> withStyle(filled) { append(bank[placed[i]]) }
                    i == next && !answered -> withStyle(here) { append(" ${i + 1} … ") }
                    else -> append("${i + 1} …")
                }
            }
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    if (answered) return
    Hint("Tap the word for the marked gap. Tap a word again to take it back.")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        bank.forEachIndexed { idx, word ->
            val gap = placed.indexOf(idx)
            if (gap >= 0) {
                Button(onClick = { placed[gap] = NOT_PLACED; inputs[gap] = "" }) { Text("${gap + 1} $word") }
            } else {
                OutlinedButton(onClick = { placed[next] = idx; inputs[next] = word }, enabled = next >= 0) { Text(word) }
            }
        }
    }
}

/** One gap of a corrected text: its number, what the learner wrote and whether it was right. */
@Composable
private fun GapMark(index: Int, given: String, verdict: Verdict?) {
    val right = verdict == Verdict.CORRECT
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("[${index + 1}]", modifier = Modifier.width(48.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(given.trim(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            when (verdict) {
                Verdict.CORRECT -> "✓"
                Verdict.ALMOST -> "≈"
                Verdict.WRONG -> "✗"
                null -> ""
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (right) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ClozeTextView(e: ClozeText, answered: Boolean, actions: ExerciseActions) {
    val parts = remember(e) { e.text.split("___") }
    val inputs = remember(e) { mutableStateListOf(*Array(e.gaps.size) { "" }) }
    // One list of words for the whole text: they are tapped into place, not typed.
    val bank = remember(e) { e.gaps.firstOrNull()?.options.orEmpty().takeIf { words -> words.size >= e.gaps.size && e.gaps.all { it.options == words } } }
    val placed = remember(e) { mutableStateListOf(*Array(e.gaps.size) { NOT_PLACED }) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val marks = remember(e) { mutableStateListOf<Verdict>() }
    val check = {
        val results = e.gaps.mapIndexed { i, g -> Grader.gradeTyped(inputs.getOrElse(i) { "" }, g.answers, allowSlip = true).verdict }
        marks.clear()
        marks.addAll(results)
        val right = results.count { it == Verdict.CORRECT }
        // A C-test text: its score joins the history in Progress, so growth shows between takes.
        com.gleaped.italianlearning.domain.progress.CTestHistory.levelOf(e.id)?.let { level ->
            val score = com.gleaped.italianlearning.domain.progress.CTestScore(java.time.LocalDate.now().toEpochDay(), level, right, results.size)
            scope.launch { com.gleaped.italianlearning.data.progress.CTestRepository.get(context).record(score) }
        }
        actions.answer(
            Feedback(
                Grader.combine(results),
                // Only the gaps that went wrong, each with its number: the right ones already show a tick.
                expected = e.gaps.withIndex().filter { (i, _) -> results[i] != Verdict.CORRECT }
                    .joinToString("\n") { (i, g) -> "${i + 1}: ${g.answers.firstOrNull().orEmpty()}" }.ifBlank { null },
                expectedLabel = "Missing words",
                note = "$right of ${results.size} gaps right",
                share = right.toDouble() / results.size,
            ),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (e.title.isNotBlank()) Text(e.title, style = MaterialTheme.typography.titleMedium)
        if (bank != null) {
            GapWords(parts, inputs, bank, placed, answered)
            if (answered) {
                e.gaps.indices.forEach { i -> GapMark(i, inputs[i], marks.getOrNull(i)) }
            }
            CheckButton(enabled = !answered && inputs.all { it.isNotBlank() }, onClick = check)
            return@Column
        }
        GapText(parts, inputs)
        e.gaps.indices.forEach { i ->
            val options = e.gaps[i].options
            if (options.isNotEmpty()) Hint("[${i + 1}] " + options.joinToString(" / "))
            if (answered && marks.isNotEmpty()) {
                GapMark(i, inputs[i], marks.getOrNull(i))
            } else {
                AnswerField(
                    value = inputs[i],
                    onValueChange = { inputs[i] = it },
                    enabled = !answered,
                    // The keyboard's key marks only a text with every gap filled, as the button does.
                    onDone = { if (inputs.all { it.isNotBlank() }) check() },
                    label = "Gap ${i + 1}",
                    imeAction = if (i == e.gaps.lastIndex) ImeAction.Done else ImeAction.Next,
                )
            }
        }
        CheckButton(enabled = !answered && inputs.all { it.isNotBlank() }, onClick = check)
    }
}

// ---------------------------------------------------------------- roleplay

private data class RoleplayLine(
    val npc: Boolean,
    val text: String,
    val sub: String? = null,
    /** The model line word by word, when the learner's turn was to say exactly that. */
    val marks: List<SpokenWord>? = null,
    /** A partner's line is first only heard; false until its text may be shown. */
    val revealed: Boolean = true,
    /** A partner's line in the man's voice; false for a woman partner. */
    val man: Boolean = true,
    /** What is heard: the line without the name of who says it. */
    val said: String = text,
)

@Composable
private fun RoleplayView(e: Roleplay, answered: Boolean, autoPlay: Boolean, speechEnabled: Boolean, actions: ExerciseActions) {
    val container = LocalAppContainer.current
    val tts = container.tts
    val ttsStatus by tts.status.collectAsState()
    val listenFirstSetting by remember { container.settings.settings.map { it.listenFirst } }.collectAsState(initial = true)
    // Without sound there is nothing to listen to first, so the text is shown as before.
    val listenFirst = listenFirstSetting && autoPlay && ttsStatus == TtsStatus.READY
    var turn by remember(e) { mutableIntStateOf(0) }
    val transcript = remember(e) { mutableStateListOf<RoleplayLine>() }
    val verdicts = remember(e) { mutableStateListOf<Verdict>() }
    var awaitingNext by remember(e) { mutableStateOf(false) }
    // "Type instead" once is enough for the whole talk.
    val typingChosen = remember(e) { mutableStateOf(!speechEnabled) }

    val current = e.turns.getOrNull(turn)
    LaunchedEffect(turn) {
        val t = e.turns.getOrNull(turn) ?: return@LaunchedEffect
        if (t.isNpc) {
            val man = e.manVoice(t)
            transcript.add(RoleplayLine(true, t.text, revealed = false, man = man, said = t.said))
            if (autoPlay) tts.speak(t.said, second = man)
            // The learner's turn opens at once, as in a real talk: there is nothing to tap in between.
            if (e.turns.getOrNull(turn + 1)?.isNpc == false) turn += 1 else awaitingNext = true
        }
    }

    fun revealAll() {
        for (i in transcript.indices) {
            if (!transcript[i].revealed) transcript[i] = transcript[i].copy(revealed = true)
        }
    }

    fun advance() {
        awaitingNext = false
        if (turn + 1 >= e.turns.size) {
            revealAll()
            turn = e.turns.size
            if (verdicts.isEmpty()) {
                // Every turn was passed over: there is nothing to mark, so it is not called right.
                actions.continueWith(null)
            } else {
                actions.answer(Feedback(Grader.combine(verdicts.toList()), note = "Conversation finished."))
            }
        } else {
            turn += 1
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (e.scenario.isNotBlank()) {
            Text(e.scenario, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
        }
        transcript.forEachIndexed { index, line ->
            ChatBubble(line, hidden = listenFirst && !line.revealed, onReveal = { transcript[index] = line.copy(revealed = true) })
        }
        if (!answered && current != null) {
            if (current.isNpc) {
                if (awaitingNext) {
                    CheckButton(enabled = true, onClick = { advance() }, label = "Continua")
                }
            } else if (!awaitingNext) {
                Text("Your turn", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                current.hint?.let { Hint(it) }
                SpeakOrType(
                    answered = false,
                    speechEnabled = speechEnabled,
                    expected = current.text.takeIf { current.keywords.isEmpty() },
                    patience = if (current.keywords.isEmpty()) Patience.REPEATING else Patience.TALKING,
                    typingChosen = typingChosen,
                    onResponses = { alternatives ->
                        val exact = current.keywords.isEmpty()
                        val verdict = if (exact) {
                            Grader.gradeSpeakRepeat(alternatives, current.text).first
                        } else {
                            Grader.gradeKeywords(alternatives, current.keywords).first
                        }
                        verdicts.add(verdict)
                        val said = if (exact) SpokenWords.best(alternatives, current.text) else alternatives.firstOrNull().orEmpty()
                        val marks = if (exact) SpokenWords.mark(said, current.text) else null
                        // Once answered, the lines so far can be read as well.
                        revealAll()
                        transcript.add(RoleplayLine(false, said, "Model: ${current.text}", marks))
                        awaitingNext = true
                    },
                    onSkip = {
                        revealAll()
                        transcript.add(RoleplayLine(false, "…", "Model: ${current.text}"))
                        awaitingNext = true
                    },
                )
            } else {
                CheckButton(enabled = true, onClick = { advance() }, label = "Continua")
            }
        }
    }
}

@Composable
private fun ChatBubble(line: RoleplayLine, hidden: Boolean, onReveal: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (line.npc) Arrangement.Start else Arrangement.End,
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (line.npc) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
            ),
            modifier = Modifier.fillMaxWidth(0.85f),
        ) {
            Column(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 8.dp, end = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hidden) {
                        Text("Ascolta…", style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, modifier = Modifier.weight(1f))
                        TextButton(onClick = onReveal) { Text("Show text") }
                    } else {
                        LookupText(line.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    }
                    if (line.npc) SpeakerButton(line.said, second = line.man)
                }
                line.sub?.let { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val marks = line.marks
                        if (marks != null) {
                            MarkedSentence(
                                listOf(SpokenWord("Model:", true)) + marks,
                                Modifier.weight(1f),
                                MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            Text(sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                        SpeakerButton(sub.removePrefix("Model: "))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- free_write

@Composable
private fun FreeWriteView(e: FreeWrite, answered: Boolean, sayIt: Boolean, actions: ExerciseActions) {
    val drafts = LocalContext.current.let { context -> remember { Drafts(context) } }
    var text by remember(e) { mutableStateOf(drafts.read(e.id)) }
    var selfCheck by remember(e) { mutableStateOf(false) }
    var notSaved by remember(e) { mutableStateOf(false) }
    val checked = remember(e) { mutableStateListOf(*Array(e.checklist.size) { false }) }
    val scores = remember(e) { mutableStateMapOf<String, Int>() }
    val container = LocalAppContainer.current
    val exam = LocalExamConditions.current
    val words = AnswerNormalizer.wordCount(text)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(e.prompt, style = MaterialTheme.typography.titleLarge)
        AnswerField(
            value = text,
            onValueChange = {
                text = it
                drafts.keep(e.id, it)
            },
            enabled = !selfCheck && !answered,
            onDone = {},
            label = "Scrivi qui",
            singleLine = false,
            minLines = 6,
        )
        Text(
            if (e.minWords > 0) "$words / ${e.minWords} words" else "$words words",
            style = MaterialTheme.typography.bodySmall,
            color = if (words >= e.minWords) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!selfCheck) {
            CheckButton(enabled = text.isNotBlank(), onClick = { selfCheck = true }, label = "I'm done — check my writing")
        } else {
            WritingNotes(text)
            // What the notes show is best put right while the text is fresh. On a timed paper the text is handed in.
            if (!answered && !exam) {
                OutlinedButton(onClick = { selfCheck = false }, modifier = Modifier.fillMaxWidth()) { Text("Correct my text") }
            }
            if (e.modelAnswer.isNotBlank()) {
                SectionLabel("Model answer")
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        LookupText(e.modelAnswer, style = MaterialTheme.typography.bodyLarge)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { SpeakerButton(e.modelAnswer) }
                    }
                }
            }
            if (e.checklist.isNotEmpty()) {
                SectionLabel("Self-check: tick what your text does")
                e.checklist.forEachIndexed { i, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked[i], onCheckedChange = { checked[i] = it }, enabled = !answered)
                        Text(item, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            // Four short answers about a text (A.3) are not marked on the scales of a composition.
            val answersOnText = e.instruction.orEmpty().trimStart().startsWith("A.3")
            val points = if (answersOnText) null else WritingMarks.points(scores, e.instruction, words, e.minWords)
            if (!answersOnText) SectionLabel("Score it like the exam (optional)")
            if (!answersOnText) Text(
                if (points == null) "Non valutato. Score all four to see a mark out of ${WritingMarks.MAX}." else "Your mark: about ${points.roundToInt()}/${WritingMarks.MAX}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!answersOnText) CeliCriterion.entries.forEach { criterion ->
                val value = scores[criterion.key] ?: 0
                Column {
                    Text(
                        "${criterion.italian}: " + if (value == 0) "not scored" else "$value/${CeliCriterion.MAX_SCORE}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(criterion.question, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = value.toFloat(),
                        onValueChange = { v ->
                            val n = v.roundToInt()
                            if (n == 0) {
                                scores.remove(criterion.key)
                            } else {
                                scores[criterion.key] = n
                            }
                        },
                        valueRange = 0f..CeliCriterion.MAX_SCORE.toFloat(),
                        steps = CeliCriterion.MAX_SCORE - 1,
                        enabled = !answered,
                    )
                }
            }
            CheckButton(enabled = !answered, label = "Finish", onClick = {
                // The list is there to reread by, so an honest unticked box costs nothing outside A.3.
                val ticks = if (answersOnText) checked.count { it } else e.checklist.size
                val verdict = Grader.gradeFreeWrite(words, e.minWords, ticks, e.checklist.size)
                val now = System.currentTimeMillis()
                val saved = SavedWriting(
                    id = "$now-${e.id.orEmpty()}",
                    exerciseId = e.id,
                    prompt = e.prompt,
                    text = text.trim(),
                    modelAnswer = e.modelAnswer,
                    savedAtMillis = now,
                    scores = scores.toMap(),
                )
                // Outlives this screen, so the text is kept even if the lesson is closed straight away.
                container.appScope.launch {
                    // The draft goes only once the text is safely stored.
                    if (container.writing.save(saved)) drafts.keep(e.id, "") else notSaved = true
                }
                val short = if (words < e.minWords) "Aim for at least ${e.minWords} words next time. " else ""
                val note = short + "Your text is saved under Progress, I miei testi."
                val ticked = if (e.checklist.isEmpty()) 1.0 else checked.count { it }.toDouble() / e.checklist.size
                val share = when {
                    answersOnText -> if (words < e.minWords) ticked / 2 else ticked
                    points == null -> MockMarks.NOT_SCORED
                    else -> points / WritingMarks.MAX
                }
                actions.answer(Feedback(verdict, note = note, share = share))
            })
            if (notSaved) {
                Text(
                    "Your text could not be saved to I miei testi, because the phone may be full. It is kept as a draft and will be here when you open this lesson again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (answered && sayIt) SayWhatYouWroteCard(text.trim(), words)
        }
    }
}

/** Whether reading passages mark new words; the choice lasts while the app is open. */
private object MarkNewWords {
    var on = true
}
