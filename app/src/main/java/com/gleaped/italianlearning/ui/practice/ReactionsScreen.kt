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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.NewsLine
import com.gleaped.italianlearning.domain.practice.ReactionFit
import com.gleaped.italianlearning.domain.practice.ReactionResult
import com.gleaped.italianlearning.domain.practice.Reactions
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.SpeakOrType
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ReactPhase { SETUP, LISTENING, SUMMARY }

/** The microphone opens this long after the last word, so it does not hear the echo. */
private const val MIC_DELAY_MS = 250L

/**
 * "Reagisci al volo": a voice tells you something, the microphone opens and you react. Then the line shows in
 * writing, with two reactions that fit. A line missed comes back another day.
 */
@Composable
fun ReactionsScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val tts = container.tts
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val level = rememberLearnerLevel()
    val memory = remember { DrillMemoryRepository.get(context) }
    val today = remember { LocalDate.now().toEpochDay() }
    val scope = rememberCoroutineScope()
    var all by remember { mutableStateOf<List<NewsLine>>(emptyList()) }
    var phase by remember { mutableStateOf(ReactPhase.SETUP) }
    var items by remember { mutableStateOf<List<NewsLine>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<ReactionResult?>(null) }
    // Whether the reaction counts; for one the app does not know, only once the learner has said so.
    var fits by remember { mutableStateOf<Boolean?>(null) }
    var choices by remember { mutableStateOf<List<String>?>(null) }
    var shown by remember { mutableStateOf(false) }
    var missed by remember { mutableStateOf<List<NewsLine>>(emptyList()) }
    var listenNow by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) { onDispose { tts.stop() } }
    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) {
            runCatching {
                Reactions.parse(context.assets.open("practice/reactions.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }

    /** Says the line, then opens the microphone unless the learner has already reacted or moved on. */
    fun tell(news: NewsLine) {
        val at = index
        tts.speakSequence(listOf(news.line), second = null) {
            scope.launch {
                delay(MIC_DELAY_MS)
                if (phase == ReactPhase.LISTENING && index == at && result == null && choices == null) listenNow++
            }
        }
    }

    fun show(at: Int) {
        index = at
        said = null
        result = null
        fits = null
        choices = null
        shown = false
        // Back to nothing: a microphone new on the screen would take the last number for a new one.
        listenNow = 0
        tell(items[at])
    }

    fun start() {
        items = Reactions.round(all, memory = DrillMemory.of(MemoryDrill.REACTIONS, memory.all.value), today = today, level = level ?: "C1")
        missed = emptyList()
        phase = ReactPhase.LISTENING
        show(0)
    }

    fun settle(news: NewsLine, good: Boolean) {
        fits = good
        if (!good) missed = missed + news
        scope.launch { memory.record(MemoryDrill.REACTIONS, news.id, good, today) }
    }

    fun react(news: NewsLine, heard: List<String>) {
        if (result != null) return
        tts.stop()
        val (words, r) = Reactions.check(heard.filter { it.isNotBlank() }, news)
        said = words.takeIf { it.isNotBlank() }
        result = r
        when (r.fit) {
            ReactionFit.FITS, ReactionFit.OPEN -> settle(news, true)
            ReactionFit.CLASHES -> settle(news, false)
            ReactionFit.UNSURE -> if (said == null) settle(news, false)
        }
    }

    LaunchedEffect(phase) {
        if (phase == ReactPhase.SUMMARY && items.isNotEmpty()) container.learning.recordExtraPractice(items.size)
    }

    DrillScaffold("Reagisci al volo", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                ReactPhase.SETUP -> {
                    Text("Che bello! Mi dispiace! Figurati!", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Somebody tells you something. The microphone opens as soon as they finish: react at once, in a word or two, " +
                            "the way you would to a friend. Good news, bad luck, an apology, a present: each has its own reactions.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.REACTIONS, all.size)
                    CheckButton(enabled = all.isNotEmpty() && settings != null && level != null, onClick = { start() }, label = "Inizia")
                }

                ReactPhase.LISTENING -> {
                    val news = items[index]
                    val r = result
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${index + 1} of ${items.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (shown || r != null) {
                            Column(Modifier.weight(1f)) {
                                Text(news.line, style = MaterialTheme.typography.headlineSmall)
                                if (r != null) Text(news.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text("Ascolta e reagisci", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        }
                        SpeakerButton(news.line, label = "Listen again")
                    }
                    val offered = choices
                    if (offered != null) {
                        offered.forEach { option ->
                            OutlinedButton(onClick = { react(news, listOf(option)) }, enabled = r == null, modifier = Modifier.fillMaxWidth()) { Text(option) }
                        }
                    } else {
                        SpeakOrType(
                            answered = r != null,
                            speechEnabled = settings?.speechNow() ?: true,
                            onResponses = { react(news, it) },
                            onSkip = { react(news, emptyList()) },
                            clearAfterAnswer = true,
                            listenNow = listenNow,
                            patience = Patience.REPEATING,
                            between = {
                                if (!shown) TextButton(onClick = { shown = true }) { Text("Show the words") }
                                TextButton(onClick = { tts.stop(); choices = Reactions.choices(news, all) }) { Text("Give me three to choose from") }
                            },
                        )
                    }
                    if (r != null) {
                        said?.let { Text("You: $it", style = MaterialTheme.typography.bodyLarge) }
                        when {
                            r.fit == ReactionFit.FITS -> VerdictLine("Perfetto!", good = true)
                            r.fit == ReactionFit.OPEN -> {
                                VerdictLine("Va bene!", good = true)
                                Text("Surprise works with nearly any news. Now add what you feel about it.", style = MaterialTheme.typography.bodyMedium)
                            }
                            r.fit == ReactionFit.CLASHES -> {
                                VerdictLine("Qui suona strano.", good = false)
                                r.meant?.let { Text("People say that ${it.use}.", style = MaterialTheme.typography.bodyMedium) }
                            }
                            said == null -> VerdictLine("Si può dire così:", good = true)
                            else -> Text("The app doesn't know this one. Does it do the same as these?", style = MaterialTheme.typography.bodyLarge)
                        }
                        news.models.forEach { model ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(model, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                SpeakerButton(model, label = "Listen: $model")
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Text(news.kind.job, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                        if (fits == null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = { settle(news, true) }, modifier = Modifier.weight(1f)) { Text("Yes") }
                                OutlinedButton(onClick = { settle(news, false) }, modifier = Modifier.weight(1f)) { Text("Not really") }
                            }
                        } else {
                            CheckButton(
                                enabled = true,
                                onClick = { if (index + 1 < items.size) show(index + 1) else phase = ReactPhase.SUMMARY },
                                label = "Continua",
                            )
                        }
                    }
                }

                ReactPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("${items.size - missed.size} of ${items.size} reactions fitted.", style = MaterialTheme.typography.bodyLarge)
                    DrillMemorySummary(missed.size)
                    if (missed.isNotEmpty()) {
                        Text("Worth another look:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { Text("${it.line} → ${it.models.first()}", style = MaterialTheme.typography.bodyMedium) }
                    }
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Read how it works",
                        onChange = { phase = ReactPhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}
