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
import com.gleaped.italianlearning.domain.conversation.Company
import com.gleaped.italianlearning.domain.conversation.CompanyEngine
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.conversation.Said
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

/** "In compagnia": two Italians talk to each other, now and then to the learner, and once the learner has to break in. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val level = rememberLearnerLevel()
    var scenes by remember { mutableStateOf<List<Company>>(emptyList()) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    var scene by remember { mutableStateOf<Company?>(null) }
    var underWay by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        memory.load()
        lines = container.conversations.partnerLines()
        scenes = withContext(Dispatchers.IO) {
            runCatching { CompanyEngine.parse(context.assets.open("practice/company.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) { onDispose { GuidedSessionHolder.talking.value = false } }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this conversation?",
        text = "They will go on without you, and the scene starts again next time.",
        onLeave = {
            container.tts.stop()
            onBack()
        },
    )

    fun start() {
        scene = CompanyEngine.pick(scenes.filter { it != scene }, level ?: "B1", DrillMemory.of(MemoryDrill.COMPANY, memory.all.value), LocalDate.now().toEpochDay())
    }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(scene?.let { "${it.woman} e ${it.man}" } ?: "In compagnia") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val now = scene
            if (now == null) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Non siete mai soli in due", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "One Italian slows down for you. Two Italians talk to each other. Follow them by ear, answer when one of them turns to you, " +
                            "and once in every scene break in by yourself: you know something they don't.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.COMPANY, scenes.size)
                    Button(onClick = { start() }, enabled = scenes.isNotEmpty() && level != null, modifier = Modifier.fillMaxWidth()) { Text("Inizia") }
                }
            } else {
                AmongThem(now, lines, onUnderWay = { underWay = it }, onAgain = { start() }, onSetup = { scene = null }, onBack, onFinished, finishLabel)
            }
        }
    }
}

@Composable
private fun AmongThem(
    company: Company,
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
    val engine = remember(company) { CompanyEngine(company, lines) }
    var round by remember(company) { mutableStateOf(engine.round) }
    var over by remember(company) { mutableStateOf(false) }
    var brokeIn by remember(company) { mutableStateOf(false) }
    val said = remember(company) { ArrayList<String>() }
    var grammar by remember(company) { mutableStateOf<List<WritingNote>>(emptyList()) }
    val talk = rememberTalk(company, partnerIsMan = false, over = over)
    val woman = remember(company) { Speaker(company.woman, false) }
    val man = remember(company) { Speaker(company.man, true) }

    fun say(turns: List<Said>, slow: Boolean = false) = talk.peopleSay(turns.map { (if (it.man) man else woman) to it.line }, slow)

    LaunchedEffect(company) { say(engine.opening) }

    fun finish() {
        over = true
        onUnderWay(false)
        val mine = said.toList()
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
        val slips = LearnerErrors.find(heard)
        val reply = engine.respond(alternatives)
        round = engine.round
        if (reply.brokeIn) brokeIn = true
        talk.learnerSays(heard, note = if (reply.brokeIn) "✓ You broke in" else null, slips = slips)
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
        reply.shown?.let { talk.help("Like this, for example:", it) }
        say(reply.lines, slow = reply.slow)
        if (reply.over) finish()
    }

    TalkView(
        talk = talk,
        partnerName = "",
        asking = !over,
        onSaid = { answer(it) },
        onSkip = {
            onUnderWay(true)
            val reply = engine.goOn()
            round = engine.round
            reply.shown?.let { talk.help("Like this, for example:", it) }
            say(reply.lines)
            if (reply.over) finish()
        },
        skipLabel = if (round?.cutIn != null) "Show me how" else "Let them talk on",
        // Only the ear, as at a table; a tap on a line shows it.
        showText = false,
        pinned = {
            val cut = round?.cutIn
            Card(
                colors = CardDefaults.cardColors(containerColor = if (cut != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(if (cut != null) "Break in when you can" else "Where you are", style = MaterialTheme.typography.labelMedium)
                    Text(cut?.hint ?: company.setting, style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        footer = {
            if (over) {
                Notes(company.notes, "Che cosa hanno detto?", "They will be back soon.", onDone = { right ->
                    container.appScope.launch { memory.record(MemoryDrill.COMPANY, company.id, right == company.notes.size && brokeIn, LocalDate.now().toEpochDay()) }
                }) {
                    if (!brokeIn) {
                        company.rounds.firstNotNullOfOrNull { it.cutIn }?.let { cut ->
                            Text("Next time, break in. For example:", style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LookupText(cut.model, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                SpeakerButton(cut.model)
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
                    WholeTalk(company)
                    RoundEnd(onAgain, "Read how it works", onSetup, onFinished, finishLabel, onBack)
                }
            }
        },
    )
}

/** What the two said, to read and hear again once the ear has done its work. */
@Composable
private fun WholeTalk(company: Company) {
    var open by remember(company) { mutableStateOf(false) }
    if (!open) {
        TextButton(onClick = { open = true }) { Text("Read what they said") }
        return
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            (company.rounds.flatMap { it.lines } + company.bye).forEach { turn ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(company.name(turn.man), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LookupText(turn.line, style = MaterialTheme.typography.bodyLarge)
                    }
                    SpeakerButton(turn.line, second = turn.man)
                }
            }
        }
    }
}
