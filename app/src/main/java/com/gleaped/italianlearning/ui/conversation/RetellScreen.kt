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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.conversation.Retelling
import com.gleaped.italianlearning.domain.conversation.VoiceMessage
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

/** So many dictionary entries for "come si dice". */
private const val ENTRIES_SHOWN = 3

/** "Passaparola": a voice message, and somebody else who wants to know what it said. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetellScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val level = rememberLearnerLevel()
    var messages by remember { mutableStateOf<List<VoiceMessage>>(emptyList()) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    var message by remember { mutableStateOf<VoiceMessage?>(null) }
    var heard by remember { mutableStateOf(false) }
    var underWay by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        memory.load()
        lines = container.conversations.partnerLines()
        messages = withContext(Dispatchers.IO) {
            runCatching { Retelling.parse(context.assets.open("practice/messages.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) {
        onDispose {
            GuidedSessionHolder.talking.value = false
            container.tts.stop()
        }
    }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this conversation?",
        text = "The message is not passed on yet, and starts again next time.",
        onLeave = {
            container.tts.stop()
            onBack()
        },
    )

    fun start() {
        heard = false
        message = Retelling.pick(messages.filter { it != message }, level ?: "B1", DrillMemory.of(MemoryDrill.MESSAGES, memory.all.value), LocalDate.now().toEpochDay())
    }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(message?.let { if (heard) it.listener else "Un messaggio" } ?: "Passaparola") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val now = message
            when {
                now == null -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Che cosa ha detto?", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Somebody leaves you a voice message, and somebody else wants to know what they said. Listen, then tell it in your own words, " +
                            "as much as you can in one go. Mind who is speaking: “ho perso il treno” becomes “ha perso il treno”.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.MESSAGES, messages.size)
                    Button(onClick = { start() }, enabled = messages.isNotEmpty() && level != null, modifier = Modifier.fillMaxWidth()) { Text("Inizia") }
                }
                !heard -> Listening(now, onTell = {
                    container.tts.stop()
                    heard = true
                })
                else -> TellingIt(now, lines, onUnderWay = { underWay = it }, onAgain = { start() }, onSetup = { message = null }, onBack, onFinished, finishLabel)
            }
        }
    }
}

@Composable
private fun Listening(message: VoiceMessage, onTell: () -> Unit) {
    val container = LocalAppContainer.current
    var played by remember(message) { mutableStateOf(false) }
    fun play(slow: Boolean = false) {
        played = true
        container.tts.speakSequence(message.sentences, slow = slow, second = message.senderIsMan)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(message.situation, style = MaterialTheme.typography.bodyLarge)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Messaggio vocale · ${message.sender}", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { play() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(if (played) "Ascolta di nuovo" else "Ascolta")
                }
                if (played) OutlinedButton(onClick = { play(slow = true) }, modifier = Modifier.fillMaxWidth()) { Text("Più lento") }
            }
        }
        Text(
            "Listen for ${message.told.size} things ${message.listener} will want to know. You can hear it again while you tell it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onTell, enabled = played, modifier = Modifier.fillMaxWidth()) { Text("Racconta a ${message.listener}") }
    }
}

@Composable
private fun TellingIt(
    message: VoiceMessage,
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
    val engine = remember(message) { Retelling(message, lines) }
    var over by remember(message) { mutableStateOf(false) }
    val said = remember(message) { ArrayList<String>() }
    var grammar by remember(message) { mutableStateOf<List<WritingNote>>(emptyList()) }
    val talk = rememberTalk(message, partnerIsMan = !message.senderIsMan, over = over)

    LaunchedEffect(message) { talk.partnerSays(listOf(engine.opening)) }

    fun finish() {
        over = true
        onUnderWay(false)
        val mine = said.toList()
        val good = engine.alone * 4 >= message.told.size * 3
        container.appScope.launch { memory.record(MemoryDrill.MESSAGES, message.id, good, LocalDate.now().toEpochDay()) }
        scope.launch {
            container.learning.recordExtraPractice(mine.size)
            grammar = container.dictionary.checkSpoken(mine, message.turned.map { it.first })
            container.mistakes.addOwn(grammar)
        }
    }

    fun answer(alternatives: List<String>) {
        if (over) return
        val heard = alternatives.firstOrNull { it.isNotBlank() } ?: return
        onUnderWay(true)
        GuidedSessionHolder.touch()
        val reply = engine.respond(alternatives)
        val slips = reply.slips + LearnerErrors.find(heard)
        talk.learnerSays(heard, slips = slips)
        if (!reply.aside) {
            said += heard
            if (slips.isEmpty()) GuidedSessionHolder.note { it.withSaid(heard, aloud = true) }
        }
        reply.word?.let { word ->
            scope.launch {
                val found = if (reply.meaning) listOfNotNull(container.dictionary.entryFor(word)) else container.dictionary.fromEnglish(word).take(ENTRIES_SHOWN)
                talk.help(
                    if (found.isEmpty()) "“$word” is not in the dictionary. Try another word."
                    else found.joinToString("\n") { "${it.lemma}: ${it.glossEn.substringBefore(" ; ")}" },
                )
            }
        }
        talk.partnerSays(reply.lines, slow = reply.slow)
        if (reply.over) finish()
    }

    TalkView(
        talk = talk,
        partnerName = message.listener,
        asking = !over,
        onSaid = { answer(it) },
        onSkip = {
            onUnderWay(true)
            val reply = engine.help()
            reply.shown?.let { talk.help("${message.sender.replaceFirstChar { c -> c.uppercase() }} said:", it) }
            if (reply.lines.isNotEmpty()) talk.partnerSays(reply.lines)
            if (reply.over) finish()
        },
        skipLabel = "Help me",
        showText = false,
        pinned = {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("What did ${message.sender} say? Tell ${message.listener}.", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                    IconButton(onClick = {
                        talk.pause()
                        container.tts.speakSequence(message.sentences, second = message.senderIsMan)
                    }) { Icon(Icons.Filled.PlayArrow, contentDescription = "Hear the message again") }
                }
            }
        },
        footer = {
            if (over) {
                Text("Messaggio consegnato!", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text("You passed on ${engine.alone} of ${message.told.size} things without help.", style = MaterialTheme.typography.bodyLarge)
                Text("One way to tell it", style = MaterialTheme.typography.titleSmall)
                Sentences(message.model, null)
                Text("What ${message.sender} said", style = MaterialTheme.typography.titleSmall)
                Sentences(message.sentences, message.senderIsMan)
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

@Composable
private fun Sentences(sentences: List<String>, second: Boolean?) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
            sentences.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    SpeakerButton(line, second = second)
                }
            }
        }
    }
}
