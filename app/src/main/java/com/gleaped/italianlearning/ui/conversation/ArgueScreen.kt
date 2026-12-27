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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.conversation.ArgueMove
import com.gleaped.italianlearning.domain.conversation.ArguingEngine
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.conversation.Opinion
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
import com.gleaped.italianlearning.ui.practice.RoundEnd
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Non sono d'accordo": somebody holds an opinion and will not let go; the learner holds the other one, with a reason,
 * an example, a "sì, però" and a proposal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArgueScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val level = rememberLearnerLevel()
    var all by remember { mutableStateOf<List<Opinion>>(emptyList()) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    var chosen by remember { mutableStateOf<Opinion?>(null) }
    var talking by remember { mutableStateOf(false) }
    var underWay by remember { mutableStateOf(false) }

    fun pick() {
        chosen = ArguingEngine.pick(all.filter { it != chosen }, level ?: "B1", DrillMemory.of(MemoryDrill.OPINIONS, memory.all.value), LocalDate.now().toEpochDay())
    }

    LaunchedEffect(Unit) {
        memory.load()
        lines = container.conversations.partnerLines()
        all = withContext(Dispatchers.IO) {
            runCatching { ArguingEngine.parse(context.assets.open("practice/opinions.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(all, level) { if (all.isNotEmpty() && level != null && chosen == null) pick() }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) { onDispose { GuidedSessionHolder.talking.value = false } }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this discussion?",
        text = "It starts again next time.",
        onLeave = {
            container.tts.stop()
            onBack()
        },
    )

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Non sono d'accordo") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val now = chosen
            if (now == null || !talking) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Tu che cosa ne pensi?", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Somebody says what they think, and today you think the opposite, even if you secretly agree. " +
                            "Give a reason, an example, grant them a point with “sì, però”, and say what you would do instead. Then they give way.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (now != null) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("${now.partner} says", style = MaterialTheme.typography.labelMedium)
                                Text(now.thesis, style = MaterialTheme.typography.titleLarge)
                                Text(now.english, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        TextButton(onClick = { pick() }) { Text("Another opinion") }
                    }
                    DrillMemoryNote(MemoryDrill.OPINIONS, all.size)
                    Button(onClick = { talking = true }, enabled = now != null, modifier = Modifier.fillMaxWidth()) { Text("Inizia") }
                }
            } else {
                Discussion(
                    now, lines,
                    onUnderWay = { underWay = it },
                    onAgain = {
                        pick()
                        talking = false
                    },
                    onSetup = { talking = false },
                    onBack, onFinished, finishLabel,
                )
            }
        }
    }
}

@Composable
private fun Discussion(
    opinion: Opinion,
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
    val engine = remember(opinion) { ArguingEngine(opinion, lines) }
    var made by remember(opinion) { mutableStateOf<Set<ArgueMove>>(emptySet()) }
    var over by remember(opinion) { mutableStateOf(false) }
    val said = remember(opinion) { ArrayList<String>() }
    var grammar by remember(opinion) { mutableStateOf<List<WritingNote>>(emptyList()) }
    val talk = rememberTalk(opinion, opinion.partnerIsMan, over)

    LaunchedEffect(opinion) { talk.partnerSays(listOf(opinion.opening)) }

    fun finish() {
        over = true
        onUnderWay(false)
        val mine = said.toList()
        container.appScope.launch { memory.record(MemoryDrill.OPINIONS, opinion.id, made.size == ArgueMove.entries.size, LocalDate.now().toEpochDay()) }
        scope.launch {
            container.learning.recordExtraPractice(mine.size)
            grammar = container.dictionary.checkSpoken(mine, emptyList())
            container.mistakes.addOwn(grammar)
        }
    }

    fun answer(alternatives: List<String>) {
        if (over) return
        val heard = alternatives.firstOrNull { it.isNotBlank() } ?: return
        onUnderWay(true)
        GuidedSessionHolder.touch()
        said += heard
        val reply = engine.respond(alternatives)
        made = engine.made.toSet()
        talk.learnerSays(heard, note = reply.made.takeIf { it.isNotEmpty() }?.joinToString(" · ") { "✓ ${it.label}" }, slips = LearnerErrors.find(heard))
        talk.partnerSays(reply.lines, slow = reply.slow)
        if (reply.made.isNotEmpty()) GuidedSessionHolder.note { it.withSaid(heard, aloud = true) }
        if (reply.over) finish()
    }

    TalkView(
        talk = talk,
        partnerName = opinion.partner,
        asking = !over,
        onSaid = { answer(it) },
        onSkip = {
            ArgueMove.entries.firstOrNull { it !in made }?.let { talk.help("${it.english}. Start with:", it.phrases.joinToString("  ")) }
        },
        skipLabel = "How do I start?",
        pinned = {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${opinion.partner}: ${opinion.thesis}", style = MaterialTheme.typography.titleMedium)
                    ArgueMove.entries.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth()) {
                            pair.forEach { move ->
                                Text(
                                    (if (move in made) "✓ " else "○ ") + move.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        },
        footer = {
            if (over) {
                val words = said.sumOf { s -> s.split(' ').count { it.isNotBlank() } }
                Text(
                    if (made.size == ArgueMove.entries.size) "Bella discussione!" else "Ci sei quasi.",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text("You held your own for ${said.size} turns and $words words.", style = MaterialTheme.typography.bodyLarge)
                ArgueMove.entries.filter { it !in made }.forEach { move ->
                    Text("Next time: ${move.english.replaceFirstChar { it.lowercase() }}. ${move.phrases.joinToString("  ")}", style = MaterialTheme.typography.bodyMedium)
                }
                Text("Two good arguments", style = MaterialTheme.typography.titleSmall)
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
                        opinion.models.forEach { model ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LookupText(model, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                SpeakerButton(model)
                            }
                        }
                    }
                }
                if (grammar.isNotEmpty()) {
                    Text("Worth fixing", style = MaterialTheme.typography.titleSmall)
                    grammar.forEach { note ->
                        Text("“${note.quote}”", style = MaterialTheme.typography.bodyLarge)
                        Text(note.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RoundEnd(onAgain, "Read how it works", onSetup, onFinished, finishLabel, onBack)
            }
        },
    )
}
