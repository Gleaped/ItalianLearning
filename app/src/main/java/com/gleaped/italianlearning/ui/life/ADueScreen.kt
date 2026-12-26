package com.gleaped.italianlearning.ui.life

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.life.ADue
import com.gleaped.italianlearning.domain.life.DuoBook
import com.gleaped.italianlearning.domain.life.DuoCard
import com.gleaped.italianlearning.domain.life.DuoGame
import com.gleaped.italianlearning.domain.life.Gap
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.AnswerField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

/** "A due": the learner, an Italian and one phone. Cards to talk about, and at the end one sentence to keep. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ADueScreen(onBack: () -> Unit, startGame: String? = null) {
    val container = LocalAppContainer.current
    val book by produceState<DuoBook?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { ADue.parse(container.asset("life/adue.json")) }.getOrDefault(DuoBook("", emptyList()))
        }
    }
    val level = rememberLearnerLevel()
    var gameId by rememberSaveable { mutableStateOf(startGame) }
    // Cards played since the screen opened; what is asked at the end depends on there having been any.
    var played by rememberSaveable { mutableIntStateOf(0) }
    var closing by rememberSaveable { mutableStateOf(false) }
    val game = book?.games?.firstOrNull { it.id == gameId }
    val leave = {
        when {
            closing -> onBack()
            gameId != null -> gameId = null
            played > 0 -> closing = true
            else -> onBack()
        }
    }
    BackHandler(enabled = gameId != null || played > 0) { leave() }
    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(game?.title ?: "A due") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val b = book
            when {
                b == null || level == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                closing -> Keepsake(played, onBack)
                game != null -> Table(game, level) { played++ }
                else -> Games(b, onOpen = { gameId = it }, onFinish = if (played > 0) ({ closing = true }) else null)
            }
        }
    }
}

@Composable
private fun Games(book: DuoBook, onOpen: (String) -> Unit, onFinish: (() -> Unit)?) {
    var guest by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("For you and somebody who speaks Italian, with this phone between you.", style = MaterialTheme.typography.bodyLarge)
        if (guest) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Text(book.guest, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(20.dp))
            }
        } else {
            OutlinedButton(onClick = { guest = true }, modifier = Modifier.fillMaxWidth()) { Text("Show them what to do") }
        }
        book.games.forEach { g ->
            OutlinedCard(onClick = { onOpen(g.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium)
                    Text(g.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (onFinish != null) Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) { Text("Abbiamo finito") }
    }
}

/** One game: a card at a time, the two taking turns. */
@Composable
private fun Table(game: DuoGame, level: String, onPlayed: () -> Unit) {
    val seed by rememberSaveable(game.id) { mutableLongStateOf(System.nanoTime()) }
    val cards = remember(game.id, level, seed) { ADue.deal(game, level, Random(seed)) }
    var at by rememberSaveable(game.id) { mutableIntStateOf(0) }
    var open by rememberSaveable(game.id, at) { mutableStateOf(!game.hidden) }
    val card = cards.getOrNull(at % cards.size.coerceAtLeast(1)) ?: return
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(game.rules, style = MaterialTheme.typography.bodyLarge)
        if (at == 0) Text(game.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (game.hidden) {
            // Whose card it is has to be plain before it is turned over.
            Text(if (at % 2 == 0) "Tocca a chi impara" else "Tocca a chi parla italiano", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (open) Face(card) else {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = CARD_HEIGHT)) { Text("Gira la carta") }
        }
        Button(
            enabled = open,
            onClick = {
                at++
                onPlayed()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Avanti") }
        TextButton(onClick = { at += 2 }, modifier = Modifier.fillMaxWidth()) { Text("Un'altra carta") }
    }
}

private val CARD_HEIGHT = 180.dp

@Composable
private fun Face(card: DuoCard) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = CARD_HEIGHT).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LookupText(card.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            if (card.never.isNotEmpty()) {
                Text("Non dire:", style = MaterialTheme.typography.labelLarge)
                card.never.forEach { LookupText(it, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/** The end: one sentence the other person leaves, which comes back in Ripasso. */
@Composable
private fun Keepsake(played: Int, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    var italian by rememberSaveable { mutableStateOf("") }
    var english by rememberSaveable { mutableStateOf("") }
    fun finish(keep: Boolean) {
        val gap = Gap(System.currentTimeMillis(), english, italian, LocalDate.now().toEpochDay())
        container.appScope.launch {
            runCatching { container.learning.recordExtraPractice(played) }
            if (keep) container.gaps.put(gap)?.let { container.learning.addOwnSentence(it) }
        }
        onDone()
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Una frase da ricordare", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text("Lascia una frase a chi impara: una cosa che voleva dire, detta come la diresti tu.", style = MaterialTheme.typography.bodyLarge)
        AnswerField(value = italian, onValueChange = { italian = it }, enabled = true, onDone = {}, label = "In italiano", singleLine = false, minLines = 2)
        OutlinedTextField(value = english, onValueChange = { english = it }, label = { Text("What it means, in English") }, modifier = Modifier.fillMaxWidth())
        Text("It comes back in Ripasso, English first.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(enabled = italian.isNotBlank() && english.isNotBlank(), onClick = { finish(keep = true) }, modifier = Modifier.fillMaxWidth()) { Text("Keep it and finish") }
        TextButton(onClick = { finish(keep = false) }, modifier = Modifier.fillMaxWidth()) { Text("Finish without one") }
    }
}
