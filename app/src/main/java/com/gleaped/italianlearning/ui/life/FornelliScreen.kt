package com.gleaped.italianlearning.ui.life

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.life.CookBook
import com.gleaped.italianlearning.domain.life.Fornelli
import com.gleaped.italianlearning.domain.life.LifeLine
import com.gleaped.italianlearning.domain.life.Recipe
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** "Ai fornelli": a real dish, cooked while somebody says in Italian what to do next. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FornelliScreen(onBack: () -> Unit, startRecipe: String? = null, startStep: Int = SHOPPING) {
    val container = LocalAppContainer.current
    val book by produceState<CookBook?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { Fornelli.parse(container.asset("life/fornelli.json")) }.getOrDefault(CookBook(emptyList()))
        }
    }
    var recipeId by rememberSaveable { mutableStateOf(startRecipe) }
    // SHOPPING first, then the steps from 0, and after the last one the table.
    var at by rememberSaveable { mutableIntStateOf(startStep) }
    val recipe = book?.recipes?.firstOrNull { it.id == recipeId }
    // One timer for the whole dish: the sauce goes on cooking while the next steps are read. It ends on the
    // phone's own clock since it was switched on; 0 while none is running.
    var timerStep by rememberSaveable { mutableIntStateOf(NONE) }
    var end by rememberSaveable { mutableLongStateOf(0L) }
    var left by rememberSaveable { mutableLongStateOf(0L) }
    fun startTimer(step: Int, minutes: Int) {
        timerStep = step
        left = minutes * MINUTE_MS
        end = SystemClock.elapsedRealtime() + left
    }
    fun stopTimer() {
        timerStep = NONE
        end = 0L
    }
    LaunchedEffect(end, recipe != null) {
        if (end == 0L || recipe == null) return@LaunchedEffect
        while (true) {
            left = (end - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            if (left == 0L) break
            delay(TICK_MS)
        }
        end = 0L
        container.tts.speak(Fornelli.TIME_IS_UP, second = recipe.man)
    }
    val open: (String?) -> Unit = { id ->
        stopTimer()
        at = SHOPPING
        recipeId = id
    }
    val leave: () -> Unit = {
        container.tts.stop()
        when {
            recipeId == null -> onBack()
            at > SHOPPING -> at -= 1
            else -> open(null)
        }
    }
    BackHandler(enabled = recipeId != null) { leave() }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    KeepScreenOn(active = recipe != null)
    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(recipe?.title ?: "Ai fornelli") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val b = book
            when {
                b == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                recipe == null -> Dishes(b) { open(it) }
                at == SHOPPING -> Shopping(recipe) { at = 0 }
                at < recipe.steps.size -> Cooking(recipe, at, timer = { TimerRow(recipe, at, timerStep, left, onStart = ::startTimer, onStop = ::stopTimer) }, onPrevious = leave) {
                    container.tts.stop()
                    at++
                    if (at == recipe.steps.size) container.appScope.launch { runCatching { container.learning.recordExtraPractice(recipe.steps.size) } }
                }
                else -> AtTable(recipe) { container.tts.stop(); open(null) }
            }
        }
    }
}

private const val SHOPPING = -1

@Composable
private fun Dishes(book: CookBook, onOpen: (String) -> Unit) {
    val level = rememberLearnerLevel()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Cook something real, with somebody telling you in Italian what to do next.", style = MaterialTheme.typography.bodyLarge)
        (if (level == null) book.recipes else Fornelli.ordered(book) { StartLevel.distance(it, level) }).forEach { r ->
            OutlinedCard(onClick = { onOpen(r.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                    Text("${r.english} · ${r.level} · ${r.minutes} min", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** What to buy or take out of the cupboard, ticked off one by one. */
@Composable
private fun Shopping(recipe: Recipe, onStart: () -> Unit) {
    var have by rememberSaveable(recipe.id) { mutableStateOf(emptyList<Int>()) }
    var english by rememberSaveable(recipe.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Said(recipe.hello, recipe, english)
        Text(recipe.cook, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("Che cosa ci serve", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
        Text("For ${recipe.people}. Say each thing aloud as you find it.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            recipe.shopping.forEachIndexed { i, item ->
                val ticked = i in have
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = ticked, role = Role.Checkbox) { have = if (it) have + i else have - i },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = ticked, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.it, style = MaterialTheme.typography.bodyLarge)
                        if (english) Text(item.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SpeakerButton(item.it, second = recipe.man, label = "Listen: ${item.it}")
                }
            }
        }
        TextButton(onClick = { english = !english }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Hide the English" else "In English") }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Cominciamo") }
    }
}

/** One step, large enough to read from the stove, said as soon as it opens. */
@Composable
private fun Cooking(recipe: Recipe, at: Int, timer: @Composable () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit) {
    val container = LocalAppContainer.current
    val step = recipe.steps[at]
    var english by rememberSaveable(recipe.id, at) { mutableStateOf(false) }
    // Said once when the step opens, not again when the phone is turned.
    var said by rememberSaveable(recipe.id, at) { mutableStateOf(false) }
    LaunchedEffect(recipe.id, at) {
        if (!said) {
            said = true
            container.tts.speak(step.it, second = recipe.man)
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LinearProgressIndicator(progress = { (at + 1f) / recipe.steps.size }, modifier = Modifier.fillMaxWidth())
        Text("${at + 1} of ${recipe.steps.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        LookupText(step.it, style = MaterialTheme.typography.headlineSmall)
        if (english) Text(step.en, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        timer()
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) { Text("Fatto, avanti", style = MaterialTheme.typography.titleMedium) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { container.tts.speak(step.it, second = recipe.man) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Ripeti") }
            OutlinedButton(onClick = { container.tts.speak(step.it, slow = true, second = recipe.man) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Piano") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onPrevious, modifier = Modifier.weight(1f)) { Text("Indietro") }
            TextButton(onClick = { english = !english }, modifier = Modifier.weight(1f)) { Text(if (english) "Hide the English" else "In English") }
        }
    }
}

/** The minutes this step takes, started by a tap, and those of an earlier step that are still running. */
@Composable
private fun TimerRow(recipe: Recipe, at: Int, running: Int, left: Long, onStart: (Int, Int) -> Unit, onStop: () -> Unit) {
    if (running != NONE) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (left > 0) Fornelli.clock(left) else "Il tempo è passato.", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            TextButton(onClick = onStop) { Text(if (left > 0) "Stop" else "OK") }
        }
        if (running != at) Text("Started at step ${running + 1}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val minutes = recipe.steps[at].timer
    if (minutes != null && running != at) OutlinedButton(onClick = { onStart(at, minutes) }, modifier = Modifier.fillMaxWidth()) { Text("Start the timer: $minutes min") }
}

private const val NONE = -1
private const val MINUTE_MS = 60_000L
private const val TICK_MS = 250L

@Composable
private fun AtTable(recipe: Recipe, onDone: () -> Unit) {
    var english by rememberSaveable(recipe.id) { mutableStateOf(false) }
    var shown by rememberSaveable(recipe.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Buon appetito!", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Said(recipe.table, recipe, english)
        Text("Now tell somebody how you made it: what you did first, what went wrong, how it tastes. In Italian, even if it's only the cat.", style = MaterialTheme.typography.bodyLarge)
        if (shown) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    LookupText(recipe.tell.it, style = MaterialTheme.typography.titleMedium)
                    if (english) Text(recipe.tell.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SpeakerButton(recipe.tell.it)
            }
        } else {
            OutlinedButton(onClick = { shown = true }, modifier = Modifier.fillMaxWidth()) { Text("How somebody else might tell it") }
        }
        TextButton(onClick = { english = !english }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Hide the English" else "In English") }
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Finish") }
    }
}

/** A line of the cook's. */
@Composable
private fun Said(line: LifeLine, recipe: Recipe, english: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            LookupText(line.it, style = MaterialTheme.typography.titleMedium)
            if (english) Text(line.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SpeakerButton(line.it, second = recipe.man)
    }
}
