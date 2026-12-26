package com.gleaped.italianlearning.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.words.OwnSentence
import com.gleaped.italianlearning.domain.words.WordToUse
import com.gleaped.italianlearning.domain.writing.NoteKind
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.SpeakOrType
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import kotlinx.coroutines.launch

private enum class OwnPhase { SETUP, SAYING, SUMMARY }

/** What came of one sentence. */
private data class OwnResult(val text: String, val fit: OwnSentence.Fit, val notes: List<WritingNote>, val first: Boolean)

/** At most this many slips are named: the sentence is what counts here. */
private const val NOTES_SHOWN = 2

/**
 * "Una frase tua": four words the learner knows but has never used, and one true sentence of their own with each.
 * This is where a word goes from being understood to being the learner's.
 */
@Composable
fun OwnSentenceScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val uses by container.words.uses.collectAsStateWithLifecycle()
    val level = rememberLearnerLevel()
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(OwnPhase.SETUP) }
    var pool by remember { mutableStateOf<List<WordToUse>?>(null) }
    var items by remember { mutableStateOf<List<WordToUse>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<OwnResult?>(null) }
    var kept by remember { mutableStateOf(false) }
    val typing = remember(settings != null) { mutableStateOf(settings?.speechNow() == false) }
    var made by remember { mutableStateOf<List<Pair<WordToUse, String>>>(emptyList()) }

    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    LaunchedEffect(level, phase) { if (level != null && phase == OwnPhase.SETUP) pool = container.words.toUse(level) }
    CountAnswers(made.size)

    fun show(at: Int) {
        index = at
        attempt = 0
        result = null
        kept = false
    }

    fun start() {
        items = pool.orEmpty().take(OwnSentence.SIZE)
        made = emptyList()
        phase = OwnPhase.SAYING
        show(0)
    }

    fun next() {
        if (index + 1 < items.size) show(index + 1) else phase = OwnPhase.SUMMARY
    }

    fun answer(word: WordToUse, answers: List<String>) {
        val spoken = !typing.value && settings?.speechNow() != false
        checking = true
        scope.launch {
            val (text, fit) = container.words.check(answers, word)
            val notes = when {
                fit != OwnSentence.Fit.GOOD -> emptyList()
                spoken -> container.dictionary.checkSpoken(listOf(text), emptyList())
                else -> container.dictionary.checkWriting(text).notes.filter { it.kind == NoteKind.PATTERN || it.kind == NoteKind.SPELLING }
            }.take(NOTES_SHOWN)
            val first = fit == OwnSentence.Fit.GOOD && made.none { it.first == word }
            result = OwnResult(text, fit, notes, first)
            checking = false
            if (fit == OwnSentence.Fit.GOOD) {
                made = made.filter { it.first != word } + (word to text)
                GuidedSessionHolder.touch()
                if (notes.isEmpty()) GuidedSessionHolder.note { it.withSaid(text, aloud = spoken) }
                // Leaving the screen now must not lose the word.
                container.appScope.launch {
                    container.mistakes.addOwn(notes)
                    container.phrases.record(text)
                    container.words.record(text)
                    if (first) container.words.tried(word, used = true)
                }
            }
        }
    }

    DrillScaffold("Una frase tua", onBack = onBack) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                OwnPhase.SETUP -> {
                    Text("Dalla testa alla bocca", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Words you know but have not used yet. Say or write one true sentence about your own life with each: " +
                            "a word you have used for something real is a word that stays.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val ready = pool
                    if (ready != null && ready.isEmpty()) {
                        Text(
                            "Nothing to try out yet. Words come here once you have known them in Ripasso for a week.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        CheckButton(enabled = true, onClick = onFinished ?: onBack, label = if (onFinished != null) finishLabel else "Done")
                    } else {
                        if (uses.isNotEmpty()) {
                            Text(
                                "So far ${uses.size} different words have come out in your own Italian.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        CheckButton(enabled = ready != null && settings != null, onClick = { start() }, label = "Inizia")
                    }
                }

                OwnPhase.SAYING -> {
                    val word = items[index]
                    val r = result
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Text("${index + 1} of ${items.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LookupText(word.front, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                                SpeakerButton(SpeakableText.forCard(word.front))
                            }
                            Text(word.back, style = MaterialTheme.typography.bodyLarge)
                            word.example?.let { LookupText(it, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)) }
                        }
                    }
                    if (r == null) {
                        Text("Una frase vera su di te", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Something true about you, in any form of the word. For example: ${OwnSentence.starter(level.orEmpty(), index)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        key(index, attempt) {
                            SpeakOrType(
                                answered = checking,
                                speechEnabled = settings?.speechNow() ?: true,
                                onResponses = { heard -> if (heard.any { it.isNotBlank() }) answer(word, heard) },
                                onSkip = { next() },
                                patience = Patience.THINKING,
                                typingChosen = typing,
                            )
                        }
                    } else {
                        if (r.text.isNotBlank()) LookupText("“${r.text}”", style = MaterialTheme.typography.titleLarge)
                        when (r.fit) {
                            OwnSentence.Fit.GOOD -> {
                                VerdictLine(if (r.notes.isEmpty()) "Ora è tua!" else "Si capisce. Un dettaglio:", good = true)
                                r.notes.forEach { note ->
                                    Text((note.quote?.let { "“$it”: " } ?: "") + note.message, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            OwnSentence.Fit.NO_WORD -> Text("Put “${SpeakableText.forCard(word.front)}” itself in the sentence, in any form.", style = MaterialTheme.typography.bodyLarge)
                            OwnSentence.Fit.TOO_SHORT -> Text("Make it a whole sentence: who, what, when?", style = MaterialTheme.typography.bodyLarge)
                            OwnSentence.Fit.SAME -> Text("That is the sentence of the card. Change it until it is about you.", style = MaterialTheme.typography.bodyLarge)
                        }
                        val good = r.fit == OwnSentence.Fit.GOOD
                        if (good) {
                            if (kept) {
                                Text("From now on this is the sentence on the word's card.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            } else {
                                TextButton(onClick = {
                                    kept = true
                                    container.appScope.launch { container.learning.setOwnExample(word.cardId, r.text) }
                                }) { Text("Keep it on the word's card") }
                            }
                        }
                        if (!good || r.notes.isNotEmpty()) {
                            TextButton(onClick = { attempt++; result = null; kept = false }) { Text(if (good) "Say it once more" else "Try again") }
                        }
                        CheckButton(enabled = true, onClick = { next() }, label = "Continua")
                    }
                }

                OwnPhase.SUMMARY -> {
                    Text(if (made.isEmpty()) "Alla prossima" else "Queste ora sono tue", style = MaterialTheme.typography.titleLarge)
                    made.forEach { (word, text) ->
                        Column {
                            Text(word.front, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text("“$text”", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Text(
                        if (made.isEmpty()) "These words will wait for you." else "They come back in a few days for another sentence, until you have used them on three different days.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    RoundEnd(
                        onAgain = {
                            scope.launch {
                                pool = level?.let { container.words.toUse(it) }.orEmpty()
                                if (pool.isNullOrEmpty()) phase = OwnPhase.SETUP else start()
                            }
                        },
                        changeLabel = "How it works",
                        onChange = { phase = OwnPhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}
