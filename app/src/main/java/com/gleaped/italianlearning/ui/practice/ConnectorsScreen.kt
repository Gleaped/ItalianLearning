package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.components.rememberPracticeLevel
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.ConnectorDrill
import com.gleaped.italianlearning.domain.practice.ConnectorGap
import com.gleaped.italianlearning.domain.practice.ConnectorQuestion
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import androidx.compose.runtime.rememberCoroutineScope
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class ConPhase { SETUP, ASKING, SUMMARY }

/** What a gap-and-choice drill shows: its title, an introduction, its bank and its levels (code, title, examples). */
private class GapChoiceConfig(
    val title: String,
    val heading: String,
    val intro: String,
    val asset: String,
    val levels: List<Triple<String, String, String>>,
    val memory: MemoryDrill,
)

private val CONNECTORS = GapChoiceConfig(
    title = "Connettivi",
    heading = "The words that hold it together",
    intro = "Sebbene, purché, anzi, eppure, infatti: connectors are what make Italian sound joined-up, and the " +
        "CELI writing marks them. Pick the one that fits; each answer says what it means and which mood it takes.",
    asset = "practice/connectors.json",
    levels = listOf(
        Triple("B1", "Fino al B1", "perché, siccome, invece, infatti, mentre, appena"),
        Triple("B2", "Fino al B2", "sebbene, purché, affinché, tuttavia, nonostante, a meno che"),
        Triple("C1", "Tutti", "qualunque cosa, per quanto, a patto che, tant'è che"),
    ),
    memory = MemoryDrill.CONNECTORS,
)

private val COLLOCATIONS = GapChoiceConfig(
    title = "Collocazioni",
    heading = "Words that go together",
    intro = "Italian makes a walk (fare una passeggiata), gives a look (dare un'occhiata), takes a decision " +
        "(prendere una decisione) and has hunger (avere fame). Pick the verb that gives the meaning in English.",
    asset = "practice/collocations.json",
    levels = listOf(
        Triple("A2", "Fino all'A2", "fare colazione, prendere il treno, avere fretta"),
        Triple("B1", "Fino al B1", "fare a meno di, dare ragione, prendere in giro"),
        Triple("C1", "Tutte", "tenere conto, dare retta, mettere in dubbio, avere luogo"),
    ),
    memory = MemoryDrill.COLLOCATIONS,
)

/** "Connettivi": pick the word that holds the sentence together. */
@Composable
fun ConnectorsScreen(onBack: () -> Unit, onFinished: (() -> Unit)? = null, finishLabel: String = "Next") =
    GapChoiceScreen(CONNECTORS, onBack, onFinished, finishLabel)

/** "Collocazioni": pick the verb that goes with the words (fare, dare, prendere, avere…). */
@Composable
fun CollocationsScreen(onBack: () -> Unit, onFinished: (() -> Unit)? = null, finishLabel: String = "Next") =
    GapChoiceScreen(COLLOCATIONS, onBack, onFinished, finishLabel)

/** A gap to fill by choosing one of four. The ones missed come round again at the end of the round. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GapChoiceScreen(
    config: GapChoiceConfig,
    onBack: () -> Unit,
    /** Set when the screen is a step of the guided session: it starts at once and ends with a button to the next step. */
    onFinished: (() -> Unit)?,
    finishLabel: String,
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    var gaps by remember { mutableStateOf<List<ConnectorGap>>(emptyList()) }
    var phase by remember { mutableStateOf(ConPhase.SETUP) }
    var chosen by remember { mutableStateOf<String?>(null) }
    val suited = rememberPracticeLevel(config.levels.map { it.first })
    val level = chosen ?: suited
    var items by remember { mutableStateOf<List<ConnectorQuestion>>(emptyList()) }
    var firstRun by remember { mutableIntStateOf(0) }
    var index by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<String?>(null) }
    var missed by remember { mutableStateOf<List<ConnectorQuestion>>(emptyList()) }
    var right by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }
    val memory = remember { DrillMemoryRepository.get(context) }
    val today = remember { LocalDate.now().toEpochDay() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        memory.load()
        gaps = withContext(Dispatchers.IO) {
            runCatching {
                ConnectorDrill.parse(context.assets.open(config.asset).bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(phase) {
        if (phase == ConPhase.SUMMARY && answered > 0) container.learning.recordExtraPractice(answered)
    }

    fun start() {
        items = ConnectorDrill.round(gaps, level, memory = DrillMemory.of(config.memory, memory.all.value), today = today)
        firstRun = items.size
        index = 0
        picked = null
        missed = emptyList()
        right = 0
        answered = 0
        phase = ConPhase.ASKING
    }

    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(gaps.isNotEmpty()) {
        if (onFinished != null && !autoStarted && gaps.isNotEmpty() && phase == ConPhase.SETUP) {
            autoStarted = true
            start()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(config.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                ConPhase.SETUP -> {
                    Text(config.heading, style = MaterialTheme.typography.titleLarge)
                    Text(config.intro, style = MaterialTheme.typography.bodyMedium)
                    config.levels.forEach { (code, title, detail) ->
                        Card(onClick = { chosen = code }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium)
                                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (level == code) Text("✓", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    DrillMemoryNote(config.memory, gaps.size)
                    Button(onClick = { start() }, enabled = gaps.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Start") }
                }

                ConPhase.ASKING -> {
                    val q = items[index.coerceIn(0, items.size - 1)]
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (index >= firstRun) "Riproviamo" else "${index + 1} of $firstRun",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(q.gap.s.replace("___", "_____"), style = MaterialTheme.typography.headlineSmall)
                    if (q.gap.en.isNotBlank()) {
                        Text(q.gap.en, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    q.options.forEach { option ->
                        val scheme = MaterialTheme.colorScheme
                        val isRight = option == q.gap.answer
                        val border = when {
                            picked == null -> BorderStroke(1.dp, scheme.outlineVariant)
                            isRight -> BorderStroke(2.dp, scheme.primary)
                            option == picked -> BorderStroke(2.dp, scheme.error)
                            else -> BorderStroke(1.dp, scheme.outlineVariant)
                        }
                        OutlinedCard(
                            onClick = {
                                if (picked == null) {
                                    picked = option
                                    if (index < firstRun) {
                                        answered++
                                        if (isRight) right++ else missed = missed + q
                                        scope.launch { memory.record(config.memory, q.gap.id, isRight, today) }
                                    }
                                }
                            },
                            border = border,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(ConnectorQuestion.label(option), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                if (picked != null && isRight) Text("✓", style = MaterialTheme.typography.titleLarge, color = scheme.primary)
                                if (picked == option && !isRight) Text("✗", style = MaterialTheme.typography.titleLarge, color = scheme.error)
                            }
                        }
                    }
                    if (picked != null) {
                        val ok = picked == q.gap.answer
                        Text(
                            if (ok) "Giusto!" else "Non proprio.",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(q.model, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            SpeakerButton(q.model)
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Text(q.gap.why, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                        Button(
                            onClick = {
                                picked = null
                                when {
                                    index + 1 < items.size -> index++
                                    index + 1 == firstRun && missed.isNotEmpty() -> {
                                        items = items + missed.map { ConnectorDrill.question(it.gap) }
                                        index++
                                    }
                                    else -> phase = ConPhase.SUMMARY
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Continue") }
                    }
                }

                ConPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("$right of $answered right first time.", style = MaterialTheme.typography.bodyLarge)
                    DrillMemorySummary(missed.size)
                    if (missed.isNotEmpty()) {
                        Text("Worth another look:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { q ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(q.model, style = MaterialTheme.typography.bodyLarge)
                                Text(q.gap.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                    OutlinedButton(onClick = { phase = ConPhase.SETUP }, modifier = Modifier.fillMaxWidth()) { Text("Change the level") }
                    if (onFinished != null) {
                        Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) { Text(finishLabel) }
                    } else {
                        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                    }
                }
            }
        }
    }
}
