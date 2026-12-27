package com.gleaped.italianlearning.ui.life

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.life.LifeLine
import com.gleaped.italianlearning.domain.life.Pensieri
import com.gleaped.italianlearning.domain.life.Thought
import com.gleaped.italianlearning.domain.life.ThoughtBook
import com.gleaped.italianlearning.domain.life.ThoughtPlace
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** "Tra te e te": thinking in Italian about what is in front of you, wherever you are. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PensieriScreen(onBack: () -> Unit, onSay: () -> Unit = {}, startPlace: String? = null) {
    val container = LocalAppContainer.current
    val book by produceState<ThoughtBook?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { Pensieri.parse(container.asset("life/pensieri.json")) }.getOrDefault(ThoughtBook(emptyList()))
        }
    }
    var placeId by rememberSaveable { mutableStateOf(startPlace) }
    val place = book?.places?.firstOrNull { it.id == placeId }
    val leave = { if (placeId != null) placeId = null else onBack() }
    BackHandler(enabled = placeId != null) { leave() }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(place?.title ?: "Tra te e te") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val b = book
            when {
                b == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                place != null -> Round(place, onSay, onDone = { placeId = null })
                else -> Places(b) { placeId = it }
            }
        }
    }
}

@Composable
private fun Places(book: ThoughtBook, onOpen: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Where are you now? Look around and think in Italian for two minutes. A whisper is enough, and nobody marks it.", style = MaterialTheme.typography.bodyLarge)
        book.places.forEach { p ->
            OutlinedCard(onClick = { onOpen(p.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(p.title, style = MaterialTheme.typography.titleMedium)
                    Text(p.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** A few questions, one at a time: think first, then see what somebody else might have thought. */
@Composable
private fun Round(place: ThoughtPlace, onSay: () -> Unit, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val seed by rememberSaveable(place.id) { mutableLongStateOf(System.nanoTime()) }
    val questions = remember(place.id, seed) { Pensieri.round(place, Random(seed)) }
    var at by rememberSaveable(place.id) { mutableIntStateOf(0) }
    val thought = questions.getOrNull(at)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (thought == null) {
            Text("Ecco fatto.", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text("Now carry on without the phone: the next thing you see, say it to yourself in Italian.", style = MaterialTheme.typography.bodyLarge)
            Text("Was something missing? Look it up while you still remember it.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onSay, modifier = Modifier.fillMaxWidth()) { Text("Come si dice…?") }
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Finish") }
        } else {
            Text("${at + 1} of ${questions.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Question(thought, key = "${place.id}-$at", onSay) {
                container.tts.stop()
                at++
                if (at == questions.size) container.appScope.launch { runCatching { container.learning.recordExtraPractice(questions.size) } }
            }
        }
    }
}

@Composable
private fun Question(thought: Thought, key: String, onSay: () -> Unit, onNext: () -> Unit) {
    var shown by rememberSaveable(key) { mutableStateOf(false) }
    var english by rememberSaveable(key) { mutableStateOf(false) }
    Line(thought.ask, english, large = true)
    if (!shown) {
        Text("Answer in your head or under your breath. Two or three sentences, with the words you have.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { shown = true }, modifier = Modifier.fillMaxWidth()) { Text("I've thought of something") }
    } else {
        Text("Un pensiero possibile", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        Line(thought.short, english)
        Line(thought.full, english)
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("Avanti") }
    }
    TextButton(onClick = { english = !english }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Hide the English" else "In English") }
    TextButton(onClick = onSay, modifier = Modifier.fillMaxWidth()) { Text("I didn't know how to say it") }
}

@Composable
private fun Line(line: LifeLine, english: Boolean, large: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            LookupText(line.it, style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
            if (english) Text(line.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SpeakerButton(line.it)
    }
}
