package com.gleaped.italianlearning.ui.life

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.writing.Drafts
import com.gleaped.italianlearning.domain.life.Correspondent
import com.gleaped.italianlearning.domain.life.Letter
import com.gleaped.italianlearning.domain.life.LetterAsk
import com.gleaped.italianlearning.domain.life.Posta
import com.gleaped.italianlearning.domain.life.PostaBook
import com.gleaped.italianlearning.domain.life.Received
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.WritingNotes
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.lesson.CheckButton
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The letterbox with today's letter in it; null while it loads. */
data class PostaState(val book: PostaBook, val received: List<Received>) {
    /** Who has been waiting longest for an answer. */
    val waiting: Correspondent? get() = received.filter { it.open }.minByOrNull { it.day }?.let { book.writer(it.id) }

    fun of(person: Correspondent): List<Pair<Letter, Received>> =
        person.letters.mapNotNull { l -> received.firstOrNull { it.id == l.id }?.let { l to it } }
}

@Composable
fun rememberPosta(): PostaState? {
    val container = LocalAppContainer.current
    val level = rememberLearnerLevel()
    val received by container.posta.received.collectAsStateWithLifecycle()
    val book by produceState<PostaBook?>(null) { value = container.posta.book() }
    LaunchedEffect(level) { level?.let { container.posta.collect(it, LocalDate.now().toEpochDay()) } }
    val b = book ?: return null
    return received?.let { PostaState(b, it) }
}

/**
 * "La posta": the people who write, and the conversation with each. [startPerson] opens one at once. As a step of the
 * day ([onFinished]) it opens on whoever has been waiting longest, and goes on once they have their answer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostaScreen(onBack: () -> Unit, startPerson: String? = null, onSay: () -> Unit = {}, onFinished: (() -> Unit)? = null, finishLabel: String = "") {
    val container = LocalAppContainer.current
    val state = rememberPosta()
    var openId by rememberSaveable { mutableStateOf(startPerson) }
    var begun by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state != null) {
        if (onFinished != null && state != null && !begun) {
            begun = true
            openId = state.waiting?.id
        }
    }
    val person = state?.book?.people?.firstOrNull { it.id == openId }
    BackHandler(enabled = openId != null) { openId = null }
    DisposableEffect(openId) { onDispose { container.tts.stop() } }
    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(person?.name ?: "La posta") },
                navigationIcon = {
                    IconButton(onClick = { if (openId != null) openId = null else onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                person != null -> Exchange(person, state.of(person), onSay, onFinished, finishLabel)
                else -> Letterbox(state, onFinished, finishLabel) { openId = it }
            }
        }
    }
}

@Composable
private fun Letterbox(state: PostaState, onFinished: (() -> Unit)?, finishLabel: String, onOpen: (String) -> Unit) {
    val known = state.book.people.map { it to state.of(it) }.filter { it.second.isNotEmpty() }
        .sortedWith(compareByDescending<Pair<Correspondent, List<Pair<Letter, Received>>>> { it.second.last().second.open }.thenByDescending { it.second.last().second.day })
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("People write to you, one a day at most. Answer when you like: they wait.", style = MaterialTheme.typography.bodyLarge)
        if (known.isEmpty()) Text("Nobody has written yet. Look again tomorrow.", style = MaterialTheme.typography.bodyMedium)
        known.forEach { (p, letters) ->
            val (letter, last) = letters.last()
            Card(
                onClick = { onOpen(p.id) },
                colors = if (last.open) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.outlinedCardColors(),
                border = if (last.open) null else CardDefaults.outlinedCardBorder(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = if (last.open) FontWeight.Bold else null)
                    Text(if (last.open) letter.text else Posta.after(letter, last.reply), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (last.open) Text("Waiting for your answer", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (onFinished != null) CheckButton(enabled = true, onClick = onFinished, label = finishLabel)
    }
}

/** Everything written with one person, the oldest first, and the field for the answer that is due. */
@Composable
private fun Exchange(person: Correspondent, letters: List<Pair<Letter, Received>>, onSay: () -> Unit, onFinished: (() -> Unit)?, finishLabel: String) {
    val scroll = rememberScrollState()
    // A conversation opens at its end, like any chat.
    LaunchedEffect(person.id, scroll.maxValue > 0) { scroll.scrollTo(scroll.maxValue) }
    var justSent by rememberSaveable(person.id) { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(person.who, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        letters.forEach { (letter, r) ->
            Theirs(letter.text, person, english = letter.english)
            if (r.open) {
                Answer(letter, onSay) { justSent = letter.id }
            } else {
                Mine(r.reply)
                Theirs(Posta.after(letter, r.reply), person)
                if (justSent == letter.id) Afterwards(letter, r.reply) else Model(letter)
            }
        }
        if (onFinished != null && letters.none { it.second.open }) CheckButton(enabled = true, onClick = onFinished, label = finishLabel)
    }
}

@Composable
private fun Bubble(mine: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val colour: Color = if (mine) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Card(
            shape = RoundedCornerShape(16.dp, 16.dp, if (mine) 4.dp else 16.dp, if (mine) 16.dp else 4.dp),
            colors = CardDefaults.cardColors(containerColor = colour),
            modifier = Modifier.fillMaxWidth(BUBBLE_WIDTH),
        ) { Column(Modifier.padding(14.dp), content = content) }
    }
}

private const val BUBBLE_WIDTH = 0.9f

@Composable
private fun Theirs(text: String, person: Correspondent, english: String? = null) = Bubble(mine = false) {
    var shown by rememberSaveable(text) { mutableStateOf(false) }
    LookupText(text, style = MaterialTheme.typography.bodyLarge)
    Row(verticalAlignment = Alignment.CenterVertically) {
        SpeakerButton(text, second = person.man)
        if (english != null) TextButton(onClick = { shown = !shown }) { Text(if (shown) "Hide the English" else "In English") }
    }
    if (shown && english != null) Text(english, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
}

@Composable
private fun Mine(text: String) = Bubble(mine = true) { LookupText(text, style = MaterialTheme.typography.bodyLarge) }

@Composable
private fun Asks(title: String, asks: List<LetterAsk>) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        asks.forEach { a ->
            LookupText("· ${a.it}", style = MaterialTheme.typography.bodyMedium)
            Text(a.en, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

@Composable
private fun Answer(letter: Letter, onSay: () -> Unit, onSent: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val drafts = remember { Drafts(context) }
    val key = "posta-${letter.id}"
    var draft by rememberSaveable(letter.id) { mutableStateOf(drafts.read(key)) }
    // Set by the first tap on Send when something seems to be missing; the second tap sends all the same.
    var missing by rememberSaveable(letter.id) { mutableStateOf(false) }
    var failed by rememberSaveable(letter.id) { mutableStateOf(false) }
    Asks("Rispondi:", letter.asks)
    AnswerField(
        value = draft,
        onValueChange = {
            draft = it
            missing = false
            drafts.keep(key, it)
        },
        enabled = true, onDone = {}, label = "La tua risposta", singleLine = false, minLines = 3,
    )
    // What is typed is kept as a draft, so looking something up loses nothing.
    TextButton(onClick = onSay) { Text("Come si dice…?") }
    val left = if (missing) Posta.unanswered(letter, draft) else emptyList()
    if (left.isNotEmpty()) Asks("Did you answer this too?", left)
    Button(
        enabled = Posta.longEnough(draft),
        onClick = {
            if (!missing && Posta.unanswered(letter, draft).isNotEmpty()) {
                missing = true
                return@Button
            }
            val reply = draft
            container.appScope.launch {
                val stored = container.posta.answer(letter.id, reply, LocalDate.now().toEpochDay())
                failed = !stored
                if (stored) {
                    drafts.keep(key, "")
                    onSent()
                    runCatching { container.learning.recordExtraPractice(1) }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (left.isEmpty()) "Send" else "Send it as it is") }
    if (failed) Text("This could not be saved. Free some space on the phone and try again; the text stays here.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

/** Once it is sent: what could be better in it, and how somebody else would have put it. */
@Composable
private fun Afterwards(letter: Letter, reply: String) {
    Text("Rileggi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    WritingNotes(reply)
    Model(letter)
}

@Composable
private fun Model(letter: Letter) {
    var open by rememberSaveable(letter.id) { mutableStateOf(false) }
    OutlinedButton(onClick = { open = !open }, modifier = Modifier.fillMaxWidth()) { Text(if (open) "Hide it" else "Another way to answer") }
    if (open) {
        LookupText(letter.model, style = MaterialTheme.typography.bodyLarge)
        SpeakerButton(letter.model)
    }
}
