package com.gleaped.italianlearning.ui.practice

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.grading.AnswerDiff
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.TenseSet
import com.gleaped.italianlearning.domain.practice.VerbDrill
import com.gleaped.italianlearning.domain.practice.VerbQuestion
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.lesson.SayInstead
import kotlinx.coroutines.launch

private enum class Phase { SETUP, LOADING, ASKING, SUMMARY }

/**
 * "Coniuga": an endless verb drill built from the dictionary's forms tables. Ten forms a round
 * from the commonest verbs; the ones missed are asked once more at the end.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerbDrillScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the guided session: it starts at once and ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
    /** A verb opened from its dictionary entry: the round asks its forms and no others. */
    lemmaId: Long? = null,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(Phase.SETUP) }
    var set by remember { mutableStateOf(TenseSet.EVERYDAY) }
    var verbs by remember { mutableStateOf<List<com.gleaped.italianlearning.domain.dictionary.LemmaRow>>(emptyList()) }
    var questions by remember { mutableStateOf<List<VerbQuestion>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var verdict by remember { mutableStateOf<Verdict?>(null) }
    var missed by remember { mutableStateOf<List<VerbQuestion>>(emptyList()) }
    var retried by remember { mutableStateOf(false) }
    var correct by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }
    /** What the wrong form was, and why another was needed. */
    var reason by remember { mutableStateOf<String?>(null) }
    var noDictionary by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val remembered by memory.all.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now().toEpochDay() }
    LaunchedEffect(Unit) { memory.load() }

    fun startRound() {
        phase = Phase.LOADING
        scope.launch {
            val round = if (lemmaId != null) {
                container.dictionary.entry(lemmaId)?.let { VerbDrill.roundOn(it, set.titles) }.orEmpty()
            } else {
                if (verbs.isEmpty()) verbs = container.dictionary.verbs(VerbDrill.MAX_RANK, VerbDrill.POOL)
                VerbDrill.round(verbs, set, memory = DrillMemory.of(MemoryDrill.VERBS, memory.load()), today = today)
            }
            if (round.isEmpty()) {
                noDictionary = true
                phase = Phase.SETUP
            } else {
                noDictionary = false
                questions = round
                index = 0
                typed = ""
                verdict = null
                reason = null
                missed = emptyList()
                retried = false
                correct = 0
                answered = 0
                phase = Phase.ASKING
            }
        }
    }

    LaunchedEffect(phase) {
        if (phase == Phase.SUMMARY && answered > 0) container.learning.recordExtraPractice(answered)
    }

    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(true) {
        if (onFinished != null && !autoStarted && true && phase == Phase.SETUP) {
            autoStarted = true
            startRound()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Coniuga") },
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
                Phase.SETUP -> {
                    Text(if (lemmaId != null) "Ten forms of this verb" else "Ten forms, any verb", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (lemmaId != null) "You get a tense and a person, and type the form. A missing accent counts as almost." else "You get an infinitive, a tense and a person, and type the form. The verbs are the commonest in Italian, " +
                            "so the drill never runs out. A missing accent counts as almost.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (noDictionary) {
                        Text(
                            "The offline dictionary is not available, so there are no verbs to practise.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    TenseSet.entries.forEach { option ->
                        Card(onClick = { set = option }, modifier = Modifier.fillMaxWidth().semantics { selected = set == option }) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(option.label, style = MaterialTheme.typography.titleMedium)
                                    Text(option.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (set == option) Text("✓", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    val tracked = DrillMemory.of(MemoryDrill.VERBS, remembered)
                    Text(
                        if (tracked.isEmpty()) {
                            "Any form you miss is remembered and comes back the next day, then at longer and longer gaps."
                        } else {
                            val due = DrillMemory.dueCount(tracked, today)
                            "${tracked.size} forms you once missed are being brought back" +
                                (if (due > 0) "; $due due today, they come first." else ".")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { startRound() }, modifier = Modifier.fillMaxWidth()) { Text("Start") }
                }

                Phase.LOADING -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

                Phase.ASKING -> {
                    val q = questions[index.coerceIn(0, questions.size - 1)]
                    ProgressBar(progress = { index.toFloat() / questions.size }, modifier = Modifier.fillMaxWidth())
                    Text(if (retried && index >= questions.size - missed.size) "Riproviamo" else "${index + 1} of ${questions.size}",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(q.infinitive, style = MaterialTheme.typography.headlineMedium)
                    Text(q.meaning, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${q.tense}  ·  ${q.person}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                    val check = {
                        if (verdict == null && typed.isNotBlank()) {
                            val v = VerbDrill.grade(typed, q)
                            verdict = v
                            answered++
                            if (v == Verdict.WRONG) {
                                // The pronoun is not part of what was asked.
                                val written = Grader.stripLeadingPronoun(typed)
                                val target = Grader.closest(written, q.accepted.filter { '/' !in it }.ifEmpty { listOf(q.form) })
                                scope.launch {
                                    val why = container.dictionary.explain(AnswerDiff.of(written, target)).firstOrNull()?.why
                                    if (questions.getOrNull(index) == q && verdict != null) reason = why
                                }
                            }
                            if (v == Verdict.CORRECT) correct++
                            if (v == Verdict.WRONG && !retried) missed = missed + q
                            // Only forms once missed are remembered: a miss starts one, later answers move it on.
                            val key = VerbDrill.key(q)
                            val known = DrillMemory.key(MemoryDrill.VERBS, key) in remembered
                            if (!retried || index < questions.size - missed.size) {
                                if (v == Verdict.WRONG || known) scope.launch { memory.record(MemoryDrill.VERBS, key, v != Verdict.WRONG, today) }
                            }
                        }
                    }
                    AnswerField(
                        value = typed,
                        onValueChange = { typed = it },
                        enabled = verdict == null,
                        onDone = check,
                        label = "${q.person} …",
                    )
                    val v = verdict
                    if (v == null) {
                        Button(onClick = check, enabled = typed.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Check") }
                        // Conjugating aloud ("io vado") is the form the oral exam needs.
                        SayInstead(answered = false, accepted = q.accepted) { heard ->
                            typed = heard
                            check()
                        }
                    } else {
                        Text(
                            when (v) {
                                Verdict.CORRECT -> "Giusto!"
                                Verdict.ALMOST -> "Quasi: check the accent."
                                Verdict.WRONG -> "Non proprio."
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (v == Verdict.WRONG) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${q.person} ${q.form}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            SpeakerButton(q.form.substringBefore('/').trim())
                        }
                        reason?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                        Button(
                            onClick = {
                                typed = ""
                                verdict = null
                                reason = null
                                if (index + 1 < questions.size) {
                                    index++
                                } else if (!retried && missed.isNotEmpty()) {
                                    // The ones missed come round once more.
                                    retried = true
                                    questions = questions + missed
                                    index++
                                } else {
                                    phase = Phase.SUMMARY
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Continue") }
                    }
                }

                Phase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("$correct of $answered right first time.", style = MaterialTheme.typography.bodyLarge)
                    if (missed.isNotEmpty()) DrillMemorySummary(missed.size)
                    if (missed.isNotEmpty()) {
                        Text("Worth another look:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { Text("${it.infinitive}: ${it.tense}, ${it.person} ${it.form}", style = MaterialTheme.typography.bodyMedium) }
                    }
                    Button(onClick = { startRound() }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                    OutlinedButton(onClick = { phase = Phase.SETUP }, modifier = Modifier.fillMaxWidth()) { Text("Change the tenses") }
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
