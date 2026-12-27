package com.gleaped.italianlearning.ui.life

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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.life.FoundSentence
import com.gleaped.italianlearning.domain.life.Gap
import com.gleaped.italianlearning.ui.components.ItalianText
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.WritingNotes
import com.gleaped.italianlearning.ui.lesson.AnswerField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private sealed interface Search {
    data object Idle : Search
    data object Busy : Search
    data object Broken : Search
    data class Done(val query: String, val found: List<FoundSentence>) : Search
}

/**
 * "Come si dice…?": a whole English sentence in, the nearest ones with their Italian out, and the
 * learner's own list of things they could not say. What is kept comes back in Ripasso, English first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SayScreen(onBack: () -> Unit, startQuery: String = "") {
    val container = LocalAppContainer.current
    val gaps by container.gaps.gaps.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.gaps.load() }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    var query by rememberSaveable { mutableStateOf(startQuery) }
    // The entry of the list that is being worked on, when one was tapped.
    var gapId by rememberSaveable { mutableStateOf<Long?>(null) }
    val focus = LocalFocusManager.current
    val search by produceState<Search>(Search.Idle, query) {
        val q = query.trim()
        if (q.length < 2) {
            value = Search.Idle
            return@produceState
        }
        if (value !is Search.Done) value = Search.Busy
        delay(TYPING_MS)
        val bank = container.gaps.bank()
        value = if (bank == null) Search.Broken else withContext(Dispatchers.Default) { Search.Done(q, bank.find(q)) }
    }

    fun keep(italian: String) {
        val gap = Gap(gapId ?: System.currentTimeMillis(), query, italian, LocalDate.now().toEpochDay())
        container.appScope.launch {
            val stored = container.gaps.put(gap) ?: return@launch
            if (!stored.open) container.learning.addOwnSentence(stored)
        }
        focus.clearFocus()
        container.tts.stop()
        query = ""
        gapId = null
    }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Come si dice…?") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Something you wanted to say and couldn't? Write it in English, as a whole sentence.", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    // Emptied by hand, the next sentence is a new one, not another try at the one that was tapped.
                    if (it.isBlank()) gapId = null
                },
                placeholder = { Text("I'm running late") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; gapId = null }) { Icon(Icons.Filled.Clear, contentDescription = "Clear") }
                    }
                },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
            when (val s = search) {
                Search.Idle -> Unit
                Search.Busy -> Text("Un momento…", style = MaterialTheme.typography.bodyMedium)
                Search.Broken -> Text("The sentences could not be opened. You can still write your own below.", style = MaterialTheme.typography.bodyMedium)
                is Search.Done -> Results(s, onKeep = ::keep)
            }
            if (query.isNotBlank()) OwnWords(query, onKeep = ::keep, onLater = { keep("") })

            val open = gaps.filter { it.open }
            val solved = gaps.filter { !it.open }
            if (query.isBlank() && open.isNotEmpty()) {
                Heading("Da trovare", "Things you still can't say")
                open.forEach { g ->
                    OutlinedCard(onClick = { query = g.english; gapId = g.id }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(g.english, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(vertical = 14.dp))
                            Remove(g)
                        }
                    }
                }
            }
            if (query.isBlank() && solved.isNotEmpty()) {
                Heading("Adesso lo sai dire", "They come back in Ripasso, English first")
                solved.forEachIndexed { i, g ->
                    if (i > 0) HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            ItalianText(g.italian)
                            Text(g.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Remove(g)
                    }
                }
            }
        }
    }
}

private const val TYPING_MS = 350L

@Composable
private fun Heading(title: String, english: String) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Remove(gap: Gap) {
    val container = LocalAppContainer.current
    IconButton(
        onClick = {
            container.appScope.launch { if (container.gaps.remove(gap.id)) container.learning.removeOwnSentence(gap) }
        },
    ) { Icon(Icons.Filled.Clear, contentDescription = "Remove ${gap.english}") }
}

@Composable
private fun Results(done: Search.Done, onKeep: (String) -> Unit) {
    if (done.found.isEmpty()) {
        Text("Nothing close enough. Try fewer or simpler words, or keep it for later.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    var all by remember(done.query) { mutableStateOf(false) }
    Heading("Si dice così", "The nearest sentences: change what is different")
    (if (all) done.found else done.found.take(RESULTS_SHOWN)).forEach { f ->
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
                Text(f.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                f.italian.forEach { ItalianText(it, style = MaterialTheme.typography.titleMedium) }
                TextButton(onClick = { onKeep(f.italian.first()) }) { Text("This is what I meant") }
            }
        }
    }
    if (done.found.size > RESULTS_SHOWN && !all) TextButton(onClick = { all = true }) { Text("Show more") }
    Text("Sentences from Tatoeba.org (CC BY) and from the course.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val RESULTS_SHOWN = 4

/** The learner's own Italian for it, checked before it is kept, or the English alone for another moment. */
@Composable
private fun OwnWords(query: String, onKeep: (String) -> Unit, onLater: () -> Unit) {
    var writing by rememberSaveable { mutableStateOf(false) }
    var own by rememberSaveable { mutableStateOf("") }
    var checked by rememberSaveable { mutableStateOf<String?>(null) }
    if (!writing) {
        OutlinedButton(onClick = { writing = true }, modifier = Modifier.fillMaxWidth()) { Text("Write it myself") }
        TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth()) { Text("Keep it for later") }
        return
    }
    AnswerField(value = own, onValueChange = { own = it; checked = null }, enabled = true, onDone = { checked = own }, label = "In italiano", singleLine = true)
    checked?.takeIf { it.isNotBlank() }?.let { WritingNotes(it) }
    if (checked == null) {
        Button(enabled = own.isNotBlank(), onClick = { checked = own }, modifier = Modifier.fillMaxWidth()) { Text("Check") }
    } else {
        Button(enabled = own.isNotBlank(), onClick = { onKeep(own) }, modifier = Modifier.fillMaxWidth()) { Text("Keep this sentence") }
    }
    // Kept for a screen reader: which sentence this is the Italian of.
    Text("For: $query", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
