package com.gleaped.italianlearning.ui.conversation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.conversation.AskReply
import com.gleaped.italianlearning.domain.conversation.AskingEngine
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.conversation.Person
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.components.rememberLeaveGuard
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Fai tu le domande": somebody new, six things to find out, and nobody who asks for you. The learner puts the
 * questions together and leads the talk.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskingScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val met by memory.all.collectAsStateWithLifecycle()
    val level = rememberLearnerLevel()
    var people by remember { mutableStateOf<List<Person>?>(null) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    var underWay by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now().toEpochDay() }
    LaunchedEffect(Unit) {
        memory.load()
        lines = container.conversations.partnerLines()
        people = withContext(Dispatchers.IO) {
            runCatching { AskingEngine.parse(context.assets.open("practice/people.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) { onDispose { GuidedSessionHolder.talking.value = false } }
    val list = people
    val chosen = list?.firstOrNull { it.id == chosenId }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this conversation?",
        text = "It isn't finished, so it won't be kept. You can start it again whenever you like.",
        onLeave = {
            container.tts.stop()
            underWay = false
            if (chosen != null) chosenId = null else onBack()
        },
    )
    BackHandler(enabled = !underWay && chosen != null) { leave() }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(chosen?.name ?: "Fai tu le domande") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                list == null || level == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                chosen != null -> Meeting(chosen, lines, onUnderWay = { underWay = it }, onExit = { chosenId = null }, onFinished, finishLabel)
                else -> People(list, level, DrillMemory.of(MemoryDrill.PEOPLE, met).keys, AskingEngine.next(list, level, DrillMemory.of(MemoryDrill.PEOPLE, met), today)) { chosenId = it.id }
            }
        }
    }
}

@Composable
private fun People(people: List<Person>, level: String, met: Set<String>, next: Person?, onChoose: (Person) -> Unit) {
    var others by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "In the scenes the other person asks and you answer. Here you lead: ask your own questions and find out six things about somebody.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (next != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(next.name, style = MaterialTheme.typography.titleLarge)
                    Text(next.setting, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { onChoose(next) }, modifier = Modifier.fillMaxWidth()) { Text("Inizia · 4 min") }
                }
            }
        }
        if (!others) {
            TextButton(onClick = { others = true }) { Text("Somebody else") }
        } else {
            people.filter { it.id != next?.id }.sortedBy { kotlin.math.abs(LEVELS.indexOf(it.level) - LEVELS.indexOf(level)) }.forEach { p ->
                OutlinedCard(onClick = { onChoose(p) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(if (p.id in met) "${p.level} · met" else p.level, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(p.setting, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

private val LEVELS = listOf("A1", "A2", "B1", "B2", "C1")
private const val ANSWERS_SHOWN = 3

@Composable
private fun Meeting(
    person: Person,
    lines: PartnerLines,
    onUnderWay: (Boolean) -> Unit,
    onExit: () -> Unit,
    onFinished: (() -> Unit)?,
    finishLabel: String,
) {
    val container = LocalAppContainer.current
    val memory = DrillMemoryRepository.get(LocalContext.current)
    val scope = rememberCoroutineScope()
    var round by remember { mutableIntStateOf(0) }
    val engine = remember(person, round) {
        AskingEngine(person, lines = lines, metBefore = DrillMemory.key(MemoryDrill.PEOPLE, person.id) in memory.all.value)
    }
    var over by remember(engine) { mutableStateOf(false) }
    val talk = rememberTalk(engine, person.isMan, over)
    // What each thing turned out to be; filled as the questions land.
    val answers = remember(engine) { mutableStateMapOf<Int, String>() }
    val shown = remember(engine) { mutableStateListOf<Int>() }
    val said = remember(engine) { ArrayList<String>() }
    var grammar by remember(engine) { mutableStateOf<List<WritingNote>>(emptyList()) }
    var addressed by remember(engine) { mutableStateOf(false) }

    LaunchedEffect(engine) { talk.partnerSays(listOf(engine.open())) }

    fun finish() {
        over = true
        onUnderWay(false)
        val mine = said.toList()
        val alone = engine.found.values.count { !it }
        container.appScope.launch {
            memory.record(MemoryDrill.PEOPLE, person.id, alone >= ENOUGH, LocalDate.now().toEpochDay())
            container.learning.recordExtraPractice(mine.size)
            val slips = container.dictionary.checkSpoken(mine, engine.corrections.map { it.said })
            grammar = slips
            container.mistakes.addOwn(slips)
        }
    }

    fun ask(alternatives: List<String>) {
        if (over) return
        val words = alternatives.firstOrNull { it.isNotBlank() } ?: return
        onUnderWay(true)
        GuidedSessionHolder.touch()
        val r = engine.respond(alternatives)
        said += words
        // Tu to somebody who is Lei is told once, where it happens.
        val address = if (r.wrongAddress && !addressed) (if (person.lei) "With ${person.name} it's Lei, not tu." else "With ${person.name} it's tu, not Lei.") else null
        if (address != null) addressed = true
        talk.learnerSays(words, r.corrections.firstOrNull()?.let { "Si dice: “${it.better}”" } ?: address)
        if (r.kind == AskReply.Kind.ANSWER && r.corrections.isEmpty()) GuidedSessionHolder.note { it.withSaid(words, aloud = true) }
        r.found?.let { answers[it] = r.lines.first() }
        r.asked?.let { asked ->
            scope.launch {
                val found = if (r.kind == AskReply.Kind.MEANING) listOfNotNull(container.dictionary.entryFor(asked)) else container.dictionary.fromEnglish(asked).take(ANSWERS_SHOWN)
                talk.help(
                    if (found.isEmpty()) "“$asked” is not in the dictionary. Try another word."
                    else found.joinToString("\n") { "${it.lemma}: ${it.glossEn.substringBefore(" ; ")}" },
                )
            }
        }
        talk.partnerSays(r.lines, slow = r.slow)
        if (r.ended) finish()
    }

    /** Shows a question that would find out the next thing still missing. */
    fun help() {
        val i = person.facts.indices.firstOrNull { it !in answers && it !in shown } ?: person.facts.indices.firstOrNull { it !in answers } ?: return
        if (i !in shown) shown += i
        engine.show(i)
        talk.help("Find out ${person.facts[i].find}.", "Try: ${person.facts[i].ask}")
    }

    fun goodbye() {
        val bye = engine.end()
        talk.partnerSays(bye.lines)
        finish()
    }

    TalkView(
        talk = talk,
        partnerName = person.name,
        asking = !over,
        onSaid = { ask(it) },
        onSkip = { help() },
        header = {
            Text(person.setting, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
            ToFind(person, answers, shown) { i ->
                if (!over) {
                    if (i !in shown) shown += i
                    engine.show(i)
                }
            }
        },
        footer = {
            if (!over && engine.answered > 0) {
                OutlinedButton(onClick = { goodbye() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (answers.size == person.facts.size) "You know it all: say goodbye" else "Say goodbye")
                }
            }
            if (over) Learned(person, engine, answers, grammar, onAgain = { round++ }, onExit = onExit, onFinished = onFinished, finishLabel = finishLabel)
        },
        between = { TextButton(onClick = { help() }) { Text("Help me ask") } },
    )
}

/** Found without seeing the question first, from which the talk counts as gone well. */
private const val ENOUGH = 4

/** The six things to find out, each ticked with its answer; a tap on an open one shows a question for it. */
@Composable
private fun ToFind(person: Person, answers: Map<Int, String>, shown: List<Int>, onShow: (Int) -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                "Find out · ${answers.size} of ${person.facts.size}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            person.facts.forEachIndexed { i, f ->
                val answer = answers[i]
                Column(
                    Modifier.fillMaxWidth()
                        .then(if (answer == null) Modifier.clickable(onClickLabel = "Show a question") { onShow(i) } else Modifier)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        (if (answer != null) "✓ " else "") + f.find,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (answer != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    if (answer == null && i in shown) Text(f.ask, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun Learned(
    person: Person,
    engine: AskingEngine,
    answers: Map<Int, String>,
    grammar: List<WritingNote>,
    onAgain: () -> Unit,
    onExit: () -> Unit,
    onFinished: (() -> Unit)?,
    finishLabel: String,
) {
    val alone = engine.found.values.count { !it }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (answers.size == person.facts.size) "Sai tutto!" else "Ne sai di più!",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                "You found out ${answers.size} of ${person.facts.size} things" + if (alone > 0) ", $alone with questions all your own." else ".",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (engine.corrections.isNotEmpty() || grammar.isNotEmpty()) {
                Text("Worth fixing", style = MaterialTheme.typography.titleSmall)
                engine.corrections.forEach { c ->
                    Text("“${c.said}” → “${c.better}”", style = MaterialTheme.typography.bodyLarge)
                    Text(c.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                grammar.forEach { note ->
                    Text("“${note.quote}”", style = MaterialTheme.typography.bodyLarge)
                    Text(note.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val toAsk = person.facts.filterIndexed { i, _ -> engine.found[i] != false }
            if (toAsk.isNotEmpty()) {
                Text("To ask next time", style = MaterialTheme.typography.titleSmall)
                toAsk.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LookupText(f.ask, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        SpeakerButton(f.ask)
                    }
                }
            }
            if (onFinished != null) {
                Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) { Text(finishLabel) }
                TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Meet somebody else") }
            } else {
                Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Meet somebody else") }
                TextButton(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Talk to them again") }
            }
        }
    }
}
