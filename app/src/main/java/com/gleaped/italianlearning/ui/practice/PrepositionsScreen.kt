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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.PrepGap
import com.gleaped.italianlearning.domain.practice.PrepMode
import com.gleaped.italianlearning.domain.practice.PrepQuestion
import com.gleaped.italianlearning.domain.practice.PrepositionDrill
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import androidx.compose.runtime.rememberCoroutineScope
import java.time.LocalDate
import kotlinx.coroutines.launch
import com.gleaped.italianlearning.ui.lesson.SayInstead
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class PrepPhase { SETUP, ASKING, SUMMARY }

/**
 * "Preposizioni": which preposition a sentence takes, and how it joins the article.
 * The ones missed come round again at the end of the round.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrepositionsScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the guided session: it starts at once and ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    var gaps by remember { mutableStateOf<List<PrepGap>>(emptyList()) }
    var phase by remember { mutableStateOf(PrepPhase.SETUP) }
    var mode by remember { mutableStateOf(PrepMode.MIX) }
    var items by remember { mutableStateOf<List<PrepQuestion>>(emptyList()) }
    var firstRun by remember { mutableIntStateOf(0) }
    var index by remember { mutableIntStateOf(0) }
    // Prompt first: a wrong typed answer gets a hint and one more go before the answer shows.
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(index) { hint = null }
    var typed by remember { mutableStateOf(listOf("", "")) }
    var marks by remember { mutableStateOf<List<Boolean>?>(null) }
    var missed by remember { mutableStateOf<List<PrepQuestion>>(emptyList()) }
    var right by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }
    val memory = remember { DrillMemoryRepository.get(context) }
    val today = remember { LocalDate.now().toEpochDay() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        memory.load()
        gaps = withContext(Dispatchers.IO) {
            runCatching {
                PrepositionDrill.parse(context.assets.open("practice/prepositions.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(phase) {
        if (phase == PrepPhase.SUMMARY && answered > 0) container.learning.recordExtraPractice(answered)
    }

    fun start() {
        hint = null
        items = PrepositionDrill.round(gaps, mode, memory = DrillMemory.of(MemoryDrill.PREPOSITIONS, memory.all.value), today = today)
        firstRun = items.size
        index = 0
        typed = listOf("", "")
        marks = null
        missed = emptyList()
        right = 0
        answered = 0
        phase = PrepPhase.ASKING
    }

    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(gaps.isNotEmpty()) {
        if (onFinished != null && !autoStarted && gaps.isNotEmpty() && phase == PrepPhase.SETUP) {
            autoStarted = true
            start()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Preposizioni") },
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
                PrepPhase.SETUP -> {
                    Text("The little words", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "A Milano but in Spagna, al mare but in montagna, cominciare a but finire di. You fill the gap, " +
                            "and every answer comes with the rule in one line.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    PrepMode.entries.forEach { option ->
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
                    DrillMemoryNote(MemoryDrill.PREPOSITIONS, gaps.size)
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Start") }
                }

                PrepPhase.ASKING -> {
                    val q = items[index.coerceIn(0, items.size - 1)]
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (index >= firstRun) "Riproviamo" else "${index + 1} of $firstRun",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(q.sentence.replace("___", "_____"), style = MaterialTheme.typography.headlineSmall)
                    val check = {
                        if (marks == null && typed.take(q.blanks.size).all { it.isNotBlank() }) {
                            val m = PrepositionDrill.check(typed, q)
                            val ok = m.all { it }
                            if (!ok && hint == null && index < firstRun) {
                                val gap = m.indexOfFirst { !it }
                                hint = (if (q.blanks.size > 1) "Gap ${gap + 1}: " else "") + SecondChance.hint(q.blanks[gap].first())
                            } else {
                                val firstTry = hint == null
                                marks = m
                                if (index < firstRun) {
                                    answered++
                                    if (!ok) missed = missed + q else if (firstTry) right++
                                    q.id?.let { id -> scope.launch { memory.record(MemoryDrill.PREPOSITIONS, id, ok && firstTry, today) } }
                                }
                            }
                        }
                    }
                    q.blanks.indices.forEach { i ->
                        AnswerField(
                            value = typed[i],
                            onValueChange = { v -> typed = typed.toMutableList().also { it[i] = v } },
                            enabled = marks == null,
                            onDone = check,
                            label = if (q.blanks.size == 1) "The missing word" else "Gap ${i + 1}",
                        )
                    }
                    hint?.takeIf { marks == null }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                    // A single gap can be answered aloud; the recogniser's sentence is searched for the word.
                    if (q.blanks.size == 1) {
                        SayInstead(answered = marks != null, accepted = q.blanks[0]) { heard ->
                            typed = listOf(heard, "")
                            check()
                        }
                    }
                    val m = marks
                    if (m == null) {
                        Button(
                            onClick = check,
                            enabled = typed.take(q.blanks.size).all { it.isNotBlank() },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Check") }
                    } else {
                        val ok = m.all { it }
                        Text(
                            if (ok) "Giusto!" else "Non proprio.",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(q.model, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            if (!q.sentence.contains(" + ")) SpeakerButton(q.model)
                        }
                        q.blanks.forEachIndexed { i, accepted ->
                            if (accepted.size > 1) {
                                Text(
                                    "Also right: " + accepted.drop(1).joinToString(", "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Text(q.why, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                        Button(
                            onClick = {
                                typed = listOf("", "")
                                marks = null
                                when {
                                    index + 1 < items.size -> index++
                                    index + 1 == firstRun && missed.isNotEmpty() -> {
                                        items = items + missed
                                        index++
                                    }
                                    else -> phase = PrepPhase.SUMMARY
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Continue") }
                    }
                }

                PrepPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("$right of $answered right first time.", style = MaterialTheme.typography.bodyLarge)
                    DrillMemorySummary(missed.count { it.id != null })
                    if (missed.isNotEmpty()) {
                        Text("Worth another look:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { q ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(q.model, style = MaterialTheme.typography.bodyLarge)
                                Text(q.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                    OutlinedButton(onClick = { phase = PrepPhase.SETUP }, modifier = Modifier.fillMaxWidth()) { Text("Change the kind") }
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
