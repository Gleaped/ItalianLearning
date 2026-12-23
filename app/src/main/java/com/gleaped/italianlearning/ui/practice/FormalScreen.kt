package com.gleaped.italianlearning.ui.practice

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.domain.feedback.SecondChance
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.FormalDrill
import com.gleaped.italianlearning.domain.practice.FormalMode
import com.gleaped.italianlearning.domain.practice.FormalPair
import com.gleaped.italianlearning.domain.practice.FormalQuestion
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.ui.lesson.SayInstead
import androidx.compose.runtime.rememberCoroutineScope
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.lesson.AnswerField

private enum class LeiPhase { SETUP, ASKING, SUMMARY }

/**
 * "Dare del Lei": informal Italian into the formal Lei and back. The ones missed come round
 * again at the end of the round.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormalScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the guided session: it starts at once and ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    var pairs by remember { mutableStateOf<List<FormalPair>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var phase by remember { mutableStateOf(LeiPhase.SETUP) }
    var mode by remember { mutableStateOf(FormalMode.TO_LEI) }
    var items by remember { mutableStateOf<List<FormalQuestion>>(emptyList()) }
    var firstRun by remember { mutableIntStateOf(0) }
    var index by remember { mutableIntStateOf(0) }
    // Prompt first: a wrong typed answer gets a hint and one more go before the answer shows.
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(index) { hint = null }
    var typed by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Boolean?>(null) }
    var missed by remember { mutableStateOf<List<FormalQuestion>>(emptyList()) }
    var right by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }
    val memory = remember { DrillMemoryRepository.get(context) }
    val today = remember { LocalDate.now().toEpochDay() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        memory.load()
        pairs = withContext(Dispatchers.IO) {
            runCatching {
                FormalDrill.parse(context.assets.open("practice/lei.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }

    fun start() {
        hint = null
        items = FormalDrill.round(pairs, mode, memory = DrillMemory.of(MemoryDrill.FORMAL, memory.all.value), today = today)
        note = null
        firstRun = items.size
        index = 0
        typed = ""
        result = null
        missed = emptyList()
        right = 0
        answered = 0
        phase = LeiPhase.ASKING
    }

    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(pairs.isNotEmpty()) {
        if (onFinished != null && !autoStarted && pairs.isNotEmpty() && phase == LeiPhase.SETUP) {
            autoStarted = true
            start()
        }
    }

    LaunchedEffect(phase) {
        if (phase == LeiPhase.SUMMARY && answered > 0) container.learning.recordExtraPractice(answered)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dare del Lei") },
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
                LeiPhase.SETUP -> {
                    Text("Tu or Lei", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "In shops, offices, with older people and in any formal letter, Italians use Lei. You get a sentence " +
                            "and say it the other way: Come stai? becomes Come sta?, Siediti! becomes Si sieda!",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FormalMode.entries.forEach { option ->
                        Card(onClick = { mode = option }, modifier = Modifier.fillMaxWidth().semantics { selected = mode == option }) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(option.label, style = MaterialTheme.typography.titleMedium)
                                    Text(option.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (mode == option) Text("✓", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    DrillMemoryNote(MemoryDrill.FORMAL, pairs.size)
                    Button(onClick = { start() }, enabled = pairs.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Start") }
                }

                LeiPhase.ASKING -> {
                    val item = items[index.coerceIn(0, items.size - 1)]
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (index >= firstRun) "Riproviamo" else "${index + 1} of $firstRun",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(if (item.toLei) "Say it with Lei" else "Say it with tu", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                    Text(item.prompt, style = MaterialTheme.typography.headlineSmall)
                    val check = {
                        if (result == null && typed.isNotBlank()) {
                            val (v, n) = FormalDrill.check(typed, item)
                            val ok = v != Verdict.WRONG
                            if (!ok && hint == null && index < firstRun) {
                                hint = SecondChance.hint(item.model)
                            } else {
                                val firstTry = hint == null
                                note = n
                                result = ok
                                if (index < firstRun) {
                                    answered++
                                    if (!ok) missed = missed + item else if (firstTry) right++
                                    // Right only on the second try still comes back soon.
                                    if (item.id.isNotEmpty()) scope.launch { memory.record(MemoryDrill.FORMAL, item.id, ok && firstTry, today) }
                                }
                            }
                        }
                    }
                    AnswerField(value = typed, onValueChange = { typed = it }, enabled = result == null, onDone = check, label = if (item.toLei) "Con il Lei…" else "Con il tu…")
                    hint?.takeIf { result == null }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                    SayInstead(answered = result != null, accepted = item.accepted, allowSlip = true) { heard ->
                        typed = heard
                        check()
                    }
                    val r = result
                    if (r == null) {
                        Button(onClick = check, enabled = typed.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Check") }
                    } else {
                        Text(
                            if (r) "Giusto!" else "Non proprio.",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (r) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.model, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            SpeakerButton(item.model)
                        }
                        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary) }
                        item.accepted.drop(1).forEach {
                            Text("Also right: $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Text(item.why, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                        Button(
                            onClick = {
                                typed = ""
                                result = null
                                note = null
                                when {
                                    index + 1 < items.size -> index++
                                    index + 1 == firstRun && missed.isNotEmpty() -> {
                                        items = items + missed
                                        index++
                                    }
                                    else -> phase = LeiPhase.SUMMARY
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Continue") }
                    }
                }

                LeiPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("$right of $answered right first time.", style = MaterialTheme.typography.bodyLarge)
                    DrillMemorySummary(missed.size)
                    if (missed.isNotEmpty()) {
                        Text("Worth another look:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { Text("${it.prompt} → ${it.model}", style = MaterialTheme.typography.bodyMedium) }
                    }
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                    OutlinedButton(onClick = { phase = LeiPhase.SETUP }, modifier = Modifier.fillMaxWidth()) { Text("Change the direction") }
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
