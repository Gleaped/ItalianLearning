package com.gleaped.italianlearning.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.practice.EarLine
import com.gleaped.italianlearning.domain.practice.EarResult
import com.gleaped.italianlearning.domain.practice.EarTest
import com.gleaped.italianlearning.domain.practice.EarWord
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.lesson.CheckButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class EarPhase { SETUP, ASKING, RESULT }

/**
 * "Prova d'orecchio": six sentences by real people, heard twice at most, written down. It ends with the share of the
 * words caught, beside the results of the months before.
 */
@Composable
fun EarTestScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val tts = container.tts
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now().toEpochDay() }
    val log by container.settings.earTests.collectAsStateWithLifecycle(emptyList())
    var lines by remember { mutableStateOf<List<EarLine>>(emptyList()) }
    var phase by remember { mutableStateOf(EarPhase.SETUP) }
    var round by remember { mutableStateOf<List<EarLine>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var sound by remember { mutableStateOf<File?>(null) }
    var hearings by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var marked by remember { mutableStateOf<List<List<EarWord>>>(emptyList()) }
    var result by remember { mutableStateOf<EarResult?>(null) }

    DisposableEffect(Unit) { onDispose { tts.stop() } }
    LaunchedEffect(Unit) {
        lines = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("practice/orecchio.txt").bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrNull()?.let(EarTest::parse).orEmpty()
        }
    }

    val answered = marked.size > index

    fun hear(speed: Float) {
        val file = sound ?: return
        if (!answered) hearings++
        tts.playFiles(listOf(file), speed)
    }

    fun start() {
        round = EarTest.pick(lines, log)
        marked = emptyList()
        result = null
        index = 0
        hearings = 0
        typed = ""
        sound = null
        phase = EarPhase.ASKING
    }

    fun check() {
        if (answered) return
        tts.stop()
        marked = marked + listOf(EarTest.mark(typed, round[index].text))
    }

    fun onward() {
        tts.stop()
        if (index + 1 < round.size) {
            sound = null
            hearings = 0
            typed = ""
            index++
        } else {
            val done = EarResult(today, EarTest.percent(marked), round.map { it.clip })
            result = done
            phase = EarPhase.RESULT
            scope.launch { container.settings.addEarTest(done) }
        }
    }

    CountAnswers(if (phase == EarPhase.ASKING) marked.size else 0)

    LaunchedEffect(phase, index, round) {
        val line = round.getOrNull(index)
        if (phase != EarPhase.ASKING || line == null) return@LaunchedEffect
        sound = realVoice(line.clip, context)
        hear(EarTest.SPEEDS[index])
    }

    DrillScaffold("Prova d'orecchio", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                EarPhase.SETUP -> {
                    Text("Quanto capisci davvero?", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Six sentences said by real Italians, each a little quicker than the last. You hear each one twice at most and write what you catch, " +
                            "even if it is only a word or two. You will not meet these sentences anywhere else in the app, so once a month the result shows how your ear has grown.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    EarHistory(log)
                    EarTest.nextDay(log, today)?.let { day ->
                        Text("The next one says most from ${date(day)} on.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RealVoicesCredit()
                    CheckButton(enabled = lines.isNotEmpty(), onClick = { start() }, label = "Inizia")
                }

                EarPhase.ASKING -> {
                    val line = round[index]
                    val speed = EarTest.SPEEDS[index]
                    ProgressBar(progress = { index.toFloat() / round.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${index + 1} of ${round.size}" + if (speed > 1f) ", ${((speed - 1) * 100 + 0.5f).toInt()}% quicker" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!answered) {
                        val left = EarTest.HEARINGS - hearings
                        FilledTonalButton(
                            onClick = { hear(speed) },
                            enabled = sound != null && left > 0,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        ) { Text(if (left > 0) "Ascolta ancora una volta" else "Già sentita due volte") }
                        AnswerField(value = typed, onValueChange = { typed = it }, enabled = true, onDone = { check() }, label = "What you catch")
                        CheckButton(enabled = hearings > 0, onClick = { check() }, label = if (typed.isBlank()) "Niente, vai avanti" else "Controlla")
                    } else {
                        val words = marked[index]
                        Text("${words.count { it.caught }} of ${words.size} words", style = MaterialTheme.typography.titleLarge)
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Marked(words, line.text)
                                if (typed.isNotBlank()) {
                                    Text("You wrote: $typed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { hear(SLOWLY) }, modifier = Modifier.weight(1f)) { Text("Piano") }
                            OutlinedButton(onClick = { hear(speed) }, modifier = Modifier.weight(1f)) { Text("Come prima") }
                        }
                        CheckButton(enabled = true, onClick = { onward() }, label = "Continua")
                    }
                }

                EarPhase.RESULT -> result?.let { r ->
                    val (title, meaning) = EarTest.meaning(r.percent)
                    Text("${r.percent}%", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(meaning, style = MaterialTheme.typography.bodyLarge)
                    EarTest.mostlySmall(marked)?.let { small ->
                        Text(
                            if (small) "Most of the words you lost are the little ones, like di, che and ne. Parole piccole trains exactly those."
                            else "Most of the words you lost carry the meaning. New words in Ripasso and hours with Italiano vero help most.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    EarHistory(if (log.lastOrNull() == r) log else log + r)
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Read how it works",
                        onChange = { phase = EarPhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

/** The results so far as bars, the latest last. */
@Composable
internal fun EarHistory(log: List<EarResult>) {
    if (log.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        log.takeLast(SHOWN).forEach { r ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { },
            ) {
                Text(date(r.epochDay), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.3f))
                ProgressBar(progress = { r.percent / 100f }, modifier = Modifier.weight(0.5f))
                Text("${r.percent}%", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(0.2f))
            }
        }
    }
}

/** The sentence, with the words that were lost underlined and in colour. */
@Composable
private fun Marked(words: List<EarWord>, said: String) {
    val lost = SpanStyle(color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)
    val text = remember(words, lost) {
        buildAnnotatedString {
            words.forEachIndexed { i, w ->
                if (i > 0) append(" ")
                if (w.caught) append(w.text) else withStyle(lost) { append(w.text) }
            }
        }
    }
    val missing = words.filter { !it.caught }.joinToString(", ") { it.text }
    Column(Modifier.semantics { contentDescription = if (missing.isEmpty()) said else "$said. Lost: $missing" }) {
        LookupText(text, style = MaterialTheme.typography.titleLarge)
    }
}

/** Whose voices they are, as their licence asks. */
@Composable
internal fun RealVoicesCredit() {
    Text(
        "The real people read aloud for FLEURS (Google, licence CC BY 4.0, huggingface.co/datasets/google/fleurs). Pauses are cut and the loudness is evened out.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun date(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DAY)

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN)
private const val SHOWN = 12
private const val SLOWLY = 0.7f
