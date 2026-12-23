package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.lesson.CheckButton
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.NumberDrill
import com.gleaped.italianlearning.domain.practice.NumberItem
import com.gleaped.italianlearning.domain.practice.NumberLevel
import com.gleaped.italianlearning.domain.practice.RecordedNumber
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class NumPhase { SETUP, ASKING, SUMMARY }

/**
 * "Numeri al volo": numbers, prices, times, dates, years and phone numbers read out in Italian
 * and typed as digits. Never runs out; the ones missed come round again at the end.
 */
@Composable
fun NumbersScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the guided session: it starts at once and ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val container = LocalAppContainer.current
    val tts = container.tts
    var phase by remember { mutableStateOf(NumPhase.SETUP) }
    var level by remember { mutableStateOf(NumberLevel.EASY) }
    var fast by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<NumberItem>>(emptyList()) }
    var firstRun by remember { mutableIntStateOf(0) }
    var index by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Boolean?>(null) }
    var missed by remember { mutableStateOf<List<NumberItem>>(emptyList()) }
    var right by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }

    // With the recorded voices on the phone, the round is made of numbers they have.
    val context = LocalContext.current
    var recorded by remember { mutableStateOf<List<RecordedNumber>>(emptyList()) }
    var ready by remember { mutableStateOf(!tts.hasRecordings) }
    LaunchedEffect(Unit) {
        if (!ready) {
            recorded = withContext(Dispatchers.IO) {
                runCatching {
                    NumberDrill.parseRecorded(context.assets.open("practice/numbers.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
                        .filter { tts.packFiles(it.item.spoken) != null }
                }.getOrDefault(emptyList())
            }
            ready = true
        }
    }

    fun play(item: NumberItem, slow: Boolean = false) = tts.speak(item.spoken, slow = slow, fast = fast && !slow)

    fun start() {
        items = NumberDrill.round(level, recorded = recorded)
        firstRun = items.size
        index = 0
        typed = ""
        result = null
        missed = emptyList()
        right = 0
        answered = 0
        phase = NumPhase.ASKING
    }

    LaunchedEffect(phase) {
        if (phase == NumPhase.SUMMARY && answered > 0) container.learning.recordExtraPractice(answered)
    }

    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (onFinished != null && !autoStarted && ready && phase == NumPhase.SETUP) {
            autoStarted = true
            start()
        }
    }

    DrillScaffold("Numeri al volo", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                NumPhase.SETUP -> {
                    Text("Catch the numbers", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Prices, times, dates and phone numbers go by fast in real Italian, and they're the details that matter. " +
                            "You hear one, you type it in digits. It never runs out.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    NumberLevel.entries.forEach { option ->
                        Card(onClick = { level = option; fast = option == NumberLevel.HARD }, modifier = Modifier.fillMaxWidth().semantics { selected = level == option }) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(option.label, style = MaterialTheme.typography.titleMedium)
                                    Text(option.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (level == option) Text("✓", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Full speed", style = MaterialTheme.typography.titleSmall)
                            Text("As fast as a shop assistant or a station announcement", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = fast, onCheckedChange = { fast = it })
                    }
                    CheckButton(enabled = ready, onClick = { start() }, label = "Start")
                }

                NumPhase.ASKING -> {
                    val item = items[index.coerceIn(0, items.size - 1)]
                    val focus = remember(index) { FocusRequester() }
                    LaunchedEffect(index) {
                        play(item)
                        runCatching { focus.requestFocus() }
                    }
                    ProgressBar(progress = { index.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        (if (index >= firstRun) "Riproviamo" else "${index + 1} of $firstRun") + "  ·  " + item.kind.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledTonalButton(onClick = { play(item) }, modifier = Modifier.weight(1f)) { Text("▶  Again") }
                        OutlinedButton(onClick = { play(item, slow = true) }, modifier = Modifier.weight(1f)) { Text("Slower") }
                    }
                    val check = {
                        if (result == null && typed.isNotBlank()) {
                            val ok = NumberDrill.check(typed, item)
                            result = ok
                            if (index < firstRun) {
                                answered++
                                if (ok) right++ else missed = missed + item
                            }
                        }
                    }
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        enabled = result == null,
                        singleLine = true,
                        label = { Text(item.kind.hint) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { check() }),
                        textStyle = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                    val r = result
                    if (r == null) {
                        CheckButton(enabled = typed.isNotBlank(), onClick = check)
                    } else {
                        Text(
                            if (r) "Preso!" else "Non proprio.",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (r) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                        Text(item.shown, style = MaterialTheme.typography.headlineMedium)
                        Text(item.spoken, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CheckButton(
                            enabled = true,
                            onClick = {
                                typed = ""
                                result = null
                                when {
                                    index + 1 < items.size -> index++
                                    index + 1 == firstRun && missed.isNotEmpty() -> {
                                        items = items + missed
                                        index++
                                    }
                                    else -> phase = NumPhase.SUMMARY
                                }
                            },
                            label = "Continue",
                        )
                    }
                }

                NumPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("$right of $answered caught first time.", style = MaterialTheme.typography.bodyLarge)
                    if (missed.isNotEmpty()) {
                        Text("The ones that got away:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { Text("${it.shown}  ·  ${it.spoken}", style = MaterialTheme.typography.bodyMedium) }
                    }
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Change the level",
                        onChange = { phase = NumPhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}
