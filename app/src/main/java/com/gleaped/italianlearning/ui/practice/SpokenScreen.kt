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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.SpokenItalian
import com.gleaped.italianlearning.domain.practice.SpokenItem
import com.gleaped.italianlearning.domain.practice.SpokenKind
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.OptionButton
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SpokenPhase { SETUP, ASKING, SUMMARY }

/**
 * "Come dicono davvero": a sentence as friends say it is heard, or a message is read, and the learner says what the
 * odd part of it means. Then the note tells where it is at home and whether to copy it.
 */
@Composable
fun SpokenScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val context = LocalContext.current
    val tts = LocalAppContainer.current.tts
    val scope = rememberCoroutineScope()
    val level = rememberLearnerLevel()
    val memory = remember { DrillMemoryRepository.get(context) }
    val states by memory.all.collectAsState()
    val today = remember { LocalDate.now().toEpochDay() }
    var all by remember { mutableStateOf<List<SpokenItem>>(emptyList()) }
    var kind by remember { mutableStateOf<SpokenKind?>(null) }
    var phase by remember { mutableStateOf(SpokenPhase.SETUP) }
    var items by remember { mutableStateOf<List<SpokenItem>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<String?>(null) }
    var shown by remember { mutableStateOf(false) }
    var missed by remember { mutableStateOf<List<SpokenItem>>(emptyList()) }

    DisposableEffect(Unit) { onDispose { tts.stop() } }
    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) {
            runCatching {
                SpokenItalian.parse(context.assets.open("practice/parlato.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }

    fun show(at: Int) {
        index = at
        picked = null
        shown = false
        tts.stop()
        items[at].let { if (it.spoken) tts.speak(it.text) }
    }

    fun start() {
        items = SpokenItalian.round(all, kind, level ?: "B1", DrillMemory.of(MemoryDrill.SPOKEN, states), today)
        missed = emptyList()
        phase = SpokenPhase.ASKING
        show(0)
    }

    CountAnswers(if (phase == SpokenPhase.ASKING) index + (if (picked != null) 1 else 0) else 0)

    DrillScaffold("Come dicono davvero", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                SpokenPhase.SETUP -> {
                    Text("Mi sa che non lo dice il libro", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Friends cut words short, bring some from home and write others without vowels. Hear or read one, say what it means, and find out where it is at home.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Column {
                        FilterChip(selected = kind == null, onClick = { kind = null }, label = { Text("Di tutto un po'") })
                        SpokenKind.entries.forEach { k ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                        }
                    }
                    kind?.let { Text(it.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    DrillMemoryNote(MemoryDrill.SPOKEN, all.size)
                    CheckButton(enabled = all.isNotEmpty() && level != null, onClick = { start() }, label = "Inizia")
                }

                SpokenPhase.ASKING -> {
                    val item = items[index]
                    val answer = picked
                    val options = remember(item, index) { SpokenItalian.options(item) }
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${index + 1} of ${items.size}  ·  ${item.kind.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val visible = shown || answer != null || !item.spoken
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (visible) {
                            Sentence(item, Modifier.weight(1f))
                        } else {
                            Text("Ascolta…", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        }
                        if (item.spoken) SpeakerButton(item.text, label = "Listen again")
                    }
                    if (!visible) TextButton(onClick = { shown = true }) { Text("Show the words") }
                    Text("What does «${item.asked}» mean here?", style = MaterialTheme.typography.titleMedium)
                    options.forEach { option ->
                        OptionButton(option, selected = option == answer, answered = answer != null, isCorrect = option == item.meaning) {
                            if (picked == null) {
                                picked = option
                                val right = option == item.meaning
                                if (!right) missed = missed + item
                                scope.launch { memory.record(MemoryDrill.SPOKEN, item.id, right, today) }
                            }
                        }
                    }
                    if (answer != null) {
                        val right = answer == item.meaning
                        VerdictLine(if (right) "Esatto!" else "Qui vuol dire: ${item.meaning}.", good = right)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Text(item.note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                        CheckButton(
                            enabled = true,
                            onClick = {
                                tts.stop()
                                if (index + 1 < items.size) show(index + 1) else phase = SpokenPhase.SUMMARY
                            },
                            label = "Continua",
                        )
                    }
                }

                SpokenPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("You understood ${items.size - missed.size} of ${items.size}.", style = MaterialTheme.typography.bodyLarge)
                    DrillMemorySummary(missed.size)
                    missed.forEach { Text("${it.asked}: ${it.meaning}", style = MaterialTheme.typography.bodyMedium) }
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Choose the kind",
                        onChange = { phase = SpokenPhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

/** The whole sentence, with the part asked for in colour. */
@Composable
private fun Sentence(item: SpokenItem, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val text = remember(item, accent) {
        buildAnnotatedString {
            append(item.text)
            addStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold), item.part.first, item.part.last + 1)
        }
    }
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = modifier)
}
