package com.gleaped.italianlearning.ui.practice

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.NumberDrill
import com.gleaped.italianlearning.domain.practice.NumberItem
import com.gleaped.italianlearning.domain.practice.NumberLevel
import com.gleaped.italianlearning.ui.components.LocalAppContainer

private enum class NumPhase { SETUP, ASKING, SUMMARY }

/**
 * "Numeri al volo": numbers, prices, times, dates, years and phone numbers read out in Italian
 * and typed as digits. Never runs out; the ones missed come round again at the end.
 */
@OptIn(ExperimentalMaterial3Api::class)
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

    fun play(item: NumberItem, slow: Boolean = false) = tts.speak(item.spoken, slow = slow, fast = fast && !slow)

    fun start() {
        items = NumberDrill.round(level)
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
    LaunchedEffect(true) {
        if (onFinished != null && !autoStarted && true && phase == NumPhase.SETUP) {
            autoStarted = true
            start()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Numeri al volo") },
                navigationIcon = {
                    IconButton(onClick = { tts.stop(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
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
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Start") }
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
                        Button(onClick = check, enabled = typed.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Check") }
                    } else {
                        Text(
                            if (r) "Preso!" else "Non proprio.",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (r) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                        Text(item.shown, style = MaterialTheme.typography.headlineMedium)
                        Text(item.spoken, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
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
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Continue") }
                    }
                }

                NumPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("$right of $answered caught first time.", style = MaterialTheme.typography.bodyLarge)
                    if (missed.isNotEmpty()) {
                        Text("The ones that got away:", style = MaterialTheme.typography.titleSmall)
                        missed.forEach { Text("${it.shown}  ·  ${it.spoken}", style = MaterialTheme.typography.bodyMedium) }
                    }
                    Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                    OutlinedButton(onClick = { phase = NumPhase.SETUP }, modifier = Modifier.fillMaxWidth()) { Text("Change the level") }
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
