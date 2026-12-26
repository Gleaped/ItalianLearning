package com.gleaped.italianlearning.ui.conversation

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.conversation.DescribeReply
import com.gleaped.italianlearning.domain.conversation.DescribeWord
import com.gleaped.italianlearning.domain.conversation.DescribingEngine
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.components.rememberLeaveGuard
import com.gleaped.italianlearning.ui.practice.DrillMemoryNote
import com.gleaped.italianlearning.ui.practice.DrillMemorySummary
import com.gleaped.italianlearning.ui.practice.RoundEnd
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Dillo con altre parole": the learner sees a word in English and describes it in Italian until the other person
 * finds the Italian for it. What to do in a real talk when a word is missing, instead of stopping.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DescribeScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val level = rememberLearnerLevel()
    var words by remember { mutableStateOf<List<DescribeWord>>(emptyList()) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    var round by remember { mutableStateOf<List<DescribeWord>?>(null) }
    var underWay by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        memory.load()
        lines = container.conversations.partnerLines()
        words = withContext(Dispatchers.IO) {
            runCatching { DescribingEngine.parse(context.assets.open("practice/describe.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) { onDispose { GuidedSessionHolder.talking.value = false } }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this round?",
        text = "The words you have done are kept.",
        onLeave = {
            container.tts.stop()
            onBack()
        },
    )

    fun start() {
        round = DescribingEngine.round(words, level ?: "B1", DrillMemory.of(MemoryDrill.DESCRIBE, memory.all.value), LocalDate.now().toEpochDay())
    }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Dillo con altre parole") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val now = round
            if (now == null) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Come si chiama quella cosa che…?", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "In a real conversation a word will be missing sooner or later. Italians do what you are about to do: they describe it. " +
                            "You see a word in English. Describe it in Italian, as simply as you like, until the other person guesses it.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.DESCRIBE, words.size)
                    Button(onClick = { start() }, enabled = words.isNotEmpty() && level != null, modifier = Modifier.fillMaxWidth()) {
                        Text("Inizia · ${DescribingEngine.ROUND} parole")
                    }
                }
            } else {
                Guessing(now, lines, onUnderWay = { underWay = it }, onAgain = { start() }, onSetup = { round = null }, onBack, onFinished, finishLabel)
            }
        }
    }
}

/** How one word went. */
private class Told(val word: DescribeWord, val alone: Boolean)

@Composable
private fun Guessing(
    words: List<DescribeWord>,
    lines: PartnerLines,
    onUnderWay: (Boolean) -> Unit,
    onAgain: () -> Unit,
    onSetup: () -> Unit,
    onBack: () -> Unit,
    onFinished: (() -> Unit)?,
    finishLabel: String,
) {
    val container = LocalAppContainer.current
    val memory = DrillMemoryRepository.get(LocalContext.current)
    val scope = rememberCoroutineScope()
    var index by remember(words) { mutableIntStateOf(0) }
    val word = words[index]
    val engine = remember(words, index) { DescribingEngine(word, lines) }
    var hints by remember(words, index) { mutableIntStateOf(0) }
    var solved by remember(words, index) { mutableStateOf<DescribeReply.Kind?>(null) }
    var told by remember(words) { mutableStateOf<List<Told>>(emptyList()) }
    var over by remember(words) { mutableStateOf(false) }
    val said = remember(words) { ArrayList<String>() }
    var grammar by remember(words) { mutableStateOf<List<WritingNote>>(emptyList()) }
    val partner = if (word.toMan) "Marco" else "Chiara"
    val talk = rememberTalk(words, word.toMan, over || solved != null)

    LaunchedEffect(words) { talk.partnerSays(listOf(DescribingEngine.OPEN)) }

    fun settle(how: DescribeReply.Kind) {
        solved = how
        // The model read aloud is no description of one's own; the beginning of one is.
        val alone = how != DescribeReply.Kind.GAVE_UP && hints < MODEL_HINT
        told = told + Told(word, alone)
        container.appScope.launch { memory.record(MemoryDrill.DESCRIBE, word.word, alone, LocalDate.now().toEpochDay()) }
    }

    fun answer(alternatives: List<String>) {
        if (solved != null) return
        val heard = alternatives.firstOrNull { it.isNotBlank() } ?: return
        onUnderWay(true)
        GuidedSessionHolder.touch()
        said += heard
        val r = engine.respond(alternatives)
        talk.learnerSays(heard, slips = LearnerErrors.find(heard))
        talk.partnerSays(r.lines, slow = r.slow)
        when (r.kind) {
            DescribeReply.Kind.GUESSED -> {
                GuidedSessionHolder.note { it.withSaid(heard, aloud = true) }
                settle(r.kind)
            }
            DescribeReply.Kind.KNEW, DescribeReply.Kind.GAVE_UP -> settle(r.kind)
            else -> Unit
        }
    }

    fun help() {
        hints++
        if (hints < MODEL_HINT) talk.help(word.kind.tip, "Start with: ${word.kind.frame}") else talk.help("Say it like this, or in your own way:", word.model)
    }

    fun next() {
        if (index + 1 < words.size) {
            index++
            talk.partnerSays(listOf(DescribingEngine.NEXT))
        } else {
            over = true
            onUnderWay(false)
            val mine = said.toList()
            scope.launch {
                container.learning.recordExtraPractice(mine.size)
                grammar = container.dictionary.checkSpoken(mine, emptyList())
                container.mistakes.addOwn(grammar)
            }
        }
    }

    if (over) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Ci siamo capiti!", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            val alone = told.count { it.alone }
            Text("$partner guessed $alone of ${words.size} words from your own description.", style = MaterialTheme.typography.bodyLarge)
            DrillMemorySummary(words.size - alone)
            told.forEach { WordCard(it.word) }
            if (grammar.isNotEmpty()) {
                Text("Worth fixing", style = MaterialTheme.typography.titleSmall)
                grammar.forEach { note ->
                    Text("“${note.quote}”", style = MaterialTheme.typography.bodyLarge)
                    Text(note.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            RoundEnd(onAgain, "Read how it works", onSetup, onFinished, finishLabel, onBack)
        }
        return
    }

    TalkView(
        talk = talk,
        partnerName = partner,
        asking = solved == null,
        onSaid = { answer(it) },
        onSkip = { settle(DescribeReply.Kind.GAVE_UP) },
        pinned = {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("${index + 1} of ${words.size} · Make $partner guess", style = MaterialTheme.typography.labelMedium)
                    Text(word.english, style = MaterialTheme.typography.headlineSmall)
                }
            }
        },
        footer = {
            if (solved != null) {
                WordCard(word)
                Button(onClick = { next() }, modifier = Modifier.fillMaxWidth()) { Text(if (index + 1 < words.size) "Next word" else "See how it went") }
            }
        },
        between = { TextButton(onClick = { help() }) { Text("Help me") } },
    )
}

/** From this hint on the whole description is on the screen. */
private const val MODEL_HINT = 2

/** The word at last, with one good way to describe it. */
@Composable
private fun WordCard(word: DescribeWord) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 12.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(word.word, style = MaterialTheme.typography.titleLarge)
                    Text(word.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SpeakerButton(word.word)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LookupText(word.model, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                SpeakerButton(word.model)
            }
        }
    }
}
