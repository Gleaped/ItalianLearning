package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.domain.feedback.SecondChance
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.data.traps.TrapRepository
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.Trap
import com.gleaped.italianlearning.domain.practice.TrapKind
import com.gleaped.italianlearning.domain.practice.TrapMode
import com.gleaped.italianlearning.domain.practice.TrapQuestion
import com.gleaped.italianlearning.domain.practice.TrapState
import com.gleaped.italianlearning.domain.practice.Traps
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.lesson.SayInstead
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class TrapPhase { LOADING, SETUP, ASKING, SUMMARY }

/**
 * "Trappole": the mistakes English speakers make in Italian (false friends, English-shaped
 * sayings, prepositions, auxiliaries), met on purpose so they stop catching you.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrapsScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the guided session: it starts at once and ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val repo = remember { TrapRepository.get(context) }
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now().toEpochDay() }
    var phase by remember { mutableStateOf(TrapPhase.LOADING) }
    var bank by remember { mutableStateOf<List<Trap>>(emptyList()) }
    var states by remember { mutableStateOf<Map<String, TrapState>>(emptyMap()) }
    var kind by remember { mutableStateOf<TrapKind?>(null) }
    var questions by remember { mutableStateOf<List<TrapQuestion>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    // Prompt first: a wrong typed answer gets a hint and one more go before the answer shows.
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(index) { hint = null }
    var picked by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf("") }
    var verdict by remember { mutableStateOf<Verdict?>(null) }
    var judging by remember { mutableStateOf(false) }
    var missed by remember { mutableStateOf<List<TrapQuestion>>(emptyList()) }
    var firstRun by remember { mutableIntStateOf(0) }
    var avoided by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        bank = repo.bank()
        states = repo.states()
        phase = TrapPhase.SETUP
    }
    LaunchedEffect(phase) {
        if (phase == TrapPhase.SUMMARY && answered > 0) container.learning.recordExtraPractice(answered)
    }

    fun start() {
        hint = null
        questions = Traps.round(bank, states, today, kind)
        firstRun = questions.size
        index = 0
        picked = null
        typed = ""
        verdict = null
        judging = false
        missed = emptyList()
        avoided = 0
        answered = 0
        phase = if (questions.isEmpty()) TrapPhase.SETUP else TrapPhase.ASKING
    }

    fun settle(q: TrapQuestion, ok: Boolean, firstTry: Boolean = true) {
        verdict = if (ok) Verdict.CORRECT else Verdict.WRONG
        judging = false
        val retry = index >= firstRun
        if (!retry) {
            answered++
            if (!ok) missed = missed + q else if (firstTry) avoided++
            scope.launch {
                // Right only on the second try still comes back soon.
                repo.record(q.trap.id, ok && firstTry, today)
                states = repo.states()
            }
        }
    }

    fun next() {
        picked = null
        typed = ""
        verdict = null
        judging = false
        when {
            index + 1 < questions.size -> index++
            index + 1 == firstRun && missed.isNotEmpty() -> {
                // The ones fallen into come round once more, as a choice.
                questions = questions + missed.map { Traps.question(it.trap, null) }
                index++
            }
            else -> phase = TrapPhase.SUMMARY
        }
    }

    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(bank.isNotEmpty()) {
        if (onFinished != null && !autoStarted && bank.isNotEmpty() && phase == TrapPhase.SETUP) {
            autoStarted = true
            start()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trappole") },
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
                TrapPhase.LOADING -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

                TrapPhase.SETUP -> {
                    Text("The traps English sets", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Attualmente isn't “actually”, you don't “take” a photo, and you've lived here da tre anni. " +
                            "These are the mistakes English speakers make in Italian, met on purpose. New ones are a choice " +
                            "between two sentences; once you've avoided one twice you write it yourself.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val disarmed = Traps.disarmed(states)
                    val due = Traps.dueCount(bank, states, today)
                    Text(
                        "$disarmed of ${bank.size} disarmed" + if (due > 0) " · $due due again today" else "",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (bank.isNotEmpty()) {
                        LinearProgressIndicator(progress = { disarmed.toFloat() / bank.size }, modifier = Modifier.fillMaxWidth())
                    }
                    KindCard("All the traps", "A mix of every kind", kind == null, bank, states) { kind = null }
                    TrapKind.entries.forEach { k ->
                        KindCard(k.label, k.description, kind == k, bank.filter { it.trapKind == k }, states) { kind = k }
                    }
                    Button(onClick = { start() }, enabled = bank.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Start") }
                }

                TrapPhase.ASKING -> {
                    val q = questions[index.coerceIn(0, questions.size - 1)]
                    val retry = index >= firstRun
                    LinearProgressIndicator(progress = { index.toFloat() / questions.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        (if (retry) "Riproviamo" else "${index + 1} of $firstRun") + "  ·  " + q.trap.trapKind.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(q.trap.en, style = MaterialTheme.typography.headlineSmall)
                    when (q.mode) {
                        TrapMode.CHOOSE -> {
                            Text("Which is natural Italian?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            q.options.forEach { option ->
                                OptionCard(
                                    text = option,
                                    state = when {
                                        picked == null -> OptionState.OPEN
                                        option == q.trap.right -> OptionState.RIGHT
                                        option == picked -> OptionState.FELL
                                        else -> OptionState.OTHER
                                    },
                                ) {
                                    if (picked == null) {
                                        picked = option
                                        settle(q, option == q.trap.right)
                                    }
                                }
                            }
                        }
                        TrapMode.WRITE -> {
                            Text("Say it in Italian, without falling in.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val check = {
                                if (verdict == null && !judging && typed.isNotBlank()) {
                                    when (val v = Traps.gradeWritten(typed, q.trap)) {
                                        null -> judging = true
                                        Verdict.WRONG -> if (hint == null && index < firstRun) hint = SecondChance.hint(q.trap.right) else settle(q, false)
                                        else -> settle(q, true, firstTry = hint == null)
                                    }
                                }
                            }
                            AnswerField(
                                value = typed,
                                onValueChange = { typed = it },
                                enabled = verdict == null && !judging,
                                onDone = check,
                                label = "In italiano…",
                            )
                            hint?.takeIf { verdict == null && !judging }?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                            }
                            SayInstead(answered = verdict != null || judging, accepted = listOf(q.trap.right), allowSlip = true) { heard ->
                                typed = heard
                                check()
                            }
                            if (verdict == null && !judging) {
                                Button(onClick = check, enabled = typed.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Check") }
                            }
                            if (judging) {
                                Text("Yours is different from the model. Did you avoid the trap?", style = MaterialTheme.typography.bodyMedium)
                                ModelLine(q.trap)
                                Text("The trap: ${q.trap.wrong.first()}", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.error)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(onClick = { settle(q, true) }, modifier = Modifier.weight(1f)) { Text("Mine avoids it") }
                                    OutlinedButton(onClick = { settle(q, false) }, modifier = Modifier.weight(1f)) { Text("I fell in") }
                                }
                            }
                        }
                    }
                    val v = verdict
                    if (v != null) {
                        Text(
                            if (v == Verdict.WRONG) "Caught you." else "Trap avoided.",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (v == Verdict.WRONG) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                        if (q.mode == TrapMode.WRITE) ModelLine(q.trap)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Text(q.trap.why, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                        Button(onClick = { next() }, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
                    }
                }

                TrapPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("$avoided of $answered traps avoided first time.", style = MaterialTheme.typography.bodyLarge)
                    Text("${Traps.disarmed(states)} of ${bank.size} disarmed in all.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    if (missed.isNotEmpty()) {
                        Text("They'll be back tomorrow:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { q ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(q.trap.right, style = MaterialTheme.typography.bodyLarge)
                                Text(q.trap.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                    OutlinedButton(onClick = { phase = TrapPhase.SETUP }, modifier = Modifier.fillMaxWidth()) { Text("Choose the kind") }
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

private enum class OptionState { OPEN, RIGHT, FELL, OTHER }

@Composable
private fun OptionCard(text: String, state: OptionState, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val border = when (state) {
        OptionState.RIGHT -> BorderStroke(2.dp, scheme.primary)
        OptionState.FELL -> BorderStroke(2.dp, scheme.error)
        else -> BorderStroke(1.dp, scheme.outlineVariant)
    }
    OutlinedCard(onClick = onClick, border = border, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (state == OptionState.OTHER) scheme.onSurfaceVariant else scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            when (state) {
                OptionState.RIGHT -> {
                    SpeakerButton(text)
                    Text("✓", style = MaterialTheme.typography.titleLarge, color = scheme.primary)
                }
                OptionState.FELL -> Text("✗", style = MaterialTheme.typography.titleLarge, color = scheme.error)
                else -> Unit
            }
        }
    }
}

@Composable
private fun ModelLine(trap: Trap) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(trap.right, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        SpeakerButton(trap.right)
    }
}

@Composable
private fun KindCard(
    title: String,
    detail: String,
    selected: Boolean,
    traps: List<Trap>,
    states: Map<String, TrapState>,
    onClick: () -> Unit,
) {
    val done = traps.count { (states[it.id]?.box ?: 0) >= Traps.DISARMED }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text("$detail · $done/${traps.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Text("✓", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
