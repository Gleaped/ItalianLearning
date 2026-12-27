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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.conversation.InterpretScene
import com.gleaped.italianlearning.domain.conversation.InterpretStep
import com.gleaped.italianlearning.domain.conversation.Interpreting
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.conversation.LocalAside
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Fai da interprete": Sam speaks only English and somebody in Italy speaks only Italian; the learner speaks for both.
 * They hear Italian and pick what to tell Sam, then say in Italian whatever Sam wants said.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InterpretScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val level = rememberLearnerLevel()
    var scenes by remember { mutableStateOf<List<InterpretScene>>(emptyList()) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    var scene by remember { mutableStateOf<InterpretScene?>(null) }
    var underWay by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        memory.load()
        lines = container.conversations.partnerLines()
        scenes = withContext(Dispatchers.IO) {
            runCatching { Interpreting.parse(context.assets.open("practice/interpreter.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) { onDispose { GuidedSessionHolder.talking.value = false } }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this conversation?",
        text = "Sam will have to manage alone, and the scene starts again next time.",
        onLeave = {
            container.tts.stop()
            onBack()
        },
    )

    fun start() {
        scene = Interpreting.pick(scenes.filter { it != scene }, level ?: "B1", DrillMemory.of(MemoryDrill.INTERPRET, memory.all.value), LocalDate.now().toEpochDay())
    }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(scene?.title ?: "Fai da interprete") },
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
                    Text("Glielo dici tu?", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Your friend Sam is with you in Italy and speaks only English. You speak for both: listen to the Italian and tell Sam what it means, " +
                            "then say in Italian what Sam wants to say. Not word for word: what counts is that everything important comes across.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.INTERPRET, scenes.size)
                    Button(onClick = { start() }, enabled = scenes.isNotEmpty() && level != null, modifier = Modifier.fillMaxWidth()) { Text("Inizia") }
                }
            } else {
                Interpreted(now, lines, onUnderWay = { underWay = it }, onAgain = { start() }, onSetup = { scene = null }, onBack, onFinished, finishLabel)
            }
        }
    }
}

/** How one thing Sam said went across. */
private class Passed(val say: InterpretStep.Say, val alone: Boolean)

/** After so many tries that fell short, the app shows how it could be said and the talk goes on. */
private const val TRIES = 3

private const val READING_MS = 2_000L

@Composable
private fun Interpreted(
    scene: InterpretScene,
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
    var at by remember(scene) { mutableIntStateOf(0) }
    val step = scene.steps[at]
    val task = step as? InterpretStep.Say
    val judge = remember(scene, at) { task?.let { Interpreting(it) } }
    var tries by remember(scene, at) { mutableIntStateOf(0) }
    var helped by remember(scene, at) { mutableStateOf(false) }
    var misheard by remember(scene) { mutableIntStateOf(0) }
    var passed by remember(scene) { mutableStateOf<List<Passed>>(emptyList()) }
    var over by remember(scene) { mutableStateOf(false) }
    val said = remember(scene) { ArrayList<String>() }
    var grammar by remember(scene) { mutableStateOf<List<WritingNote>>(emptyList()) }
    val talk = rememberTalk(scene, scene.partnerIsMan, over || task == null)

    fun finish() {
        over = true
        onUnderWay(false)
        val mine = said.toList()
        val good = passed.count { it.alone } * 4 >= scene.turns * 3 && misheard <= 1
        container.appScope.launch { memory.record(MemoryDrill.INTERPRET, scene.id, good, LocalDate.now().toEpochDay()) }
        scope.launch {
            container.learning.recordExtraPractice(mine.size)
            grammar = container.dictionary.checkSpoken(mine, emptyList())
            container.mistakes.addOwn(grammar)
        }
    }

    fun open(index: Int) {
        at = index
        when (val s = scene.steps[index]) {
            is InterpretStep.Heard -> talk.partnerSays(listOf(s.italian))
            is InterpretStep.Goodbye -> {
                talk.partnerSays(listOf(s.italian))
                finish()
            }
            is InterpretStep.Say -> Unit
        }
    }

    LaunchedEffect(scene) { open(0) }
    // What Sam says is read, not heard: a moment for that, and then hands-free listens.
    LaunchedEffect(scene, at) {
        if (task != null) {
            delay(READING_MS)
            if (tries == 0) talk.listen()
        }
    }

    fun settle(alone: Boolean) {
        val s = task ?: return
        passed = passed + Passed(s, alone)
        open(at + 1)
    }

    fun answer(alternatives: List<String>) {
        val s = task ?: return
        val heard = alternatives.firstOrNull { it.isNotBlank() } ?: return
        onUnderWay(true)
        GuidedSessionHolder.touch()
        val carried = judge!!.carried(alternatives)
        val slips = LearnerErrors.find(heard)
        talk.learnerSays(heard, slips = slips)
        when (carried.aside) {
            LocalAside.REPEAT -> {
                scene.steps.take(at).filterIsInstance<InterpretStep.Heard>().lastOrNull()?.let { talk.partnerSays(listOf(it.italian), slow = true) }
                return
            }
            LocalAside.WAIT -> {
                talk.partnerSays(listOf(lines.wait.random()))
                return
            }
            LocalAside.ENGLISH -> {
                talk.partnerSays(listOf(Interpreting.PARDON))
                return
            }
            null -> Unit
        }
        said += heard
        if (carried.all) {
            GuidedSessionHolder.note { it.withSaid(heard, aloud = true) }
            settle(alone = !helped)
            return
        }
        tries++
        if (tries >= TRIES) {
            talk.help("Like this, for example:", s.models.random())
            settle(alone = false)
            return
        }
        talk.help("Not across yet: ${carried.missing.joinToString(", ") { it.label }}.")
        talk.partnerSays(listOf(if (carried.missing.size < s.points.size) Interpreting.GO_ON else Interpreting.PARDON))
    }

    if (over) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Che cosa farebbe Sam senza di te?", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            val alone = passed.count { it.alone }
            Text(
                "You got $alone of ${scene.turns} things across in your own words" +
                    (if (misheard == 0) ", and told Sam everything right." else ". $misheard of the Italian lines meant something else at first."),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("How it could be said", style = MaterialTheme.typography.titleSmall)
            passed.forEach { SaidCard(it.say) }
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
        partnerName = scene.partner,
        asking = task != null,
        onSaid = { answer(it) },
        onSkip = {
            task?.let { talk.help("Like this, for example:", it.models.random()) }
            settle(alone = false)
        },
        skipLabel = "Show me and go on",
        // To be understood by ear; a tap on the line shows it.
        showText = false,
        pinned = {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    if (task != null) {
                        Text("Sam · tell ${scene.partner} in Italian", style = MaterialTheme.typography.labelMedium)
                        Text("“${task.english}”", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Text(scene.partner, style = MaterialTheme.typography.labelMedium)
                        Text(if (at == 0) scene.situation else "Listen, then tell Sam.", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        footer = {
            (step as? InterpretStep.Heard)?.let { heard ->
                Meanings(heard) { right ->
                    onUnderWay(true)
                    if (!right) {
                        misheard++
                        talk.help("Sam looks puzzled: that was not it. Listen once more.")
                        talk.partnerSays(listOf(heard.italian), slow = true)
                    } else {
                        talk.help("To Sam: ${heard.meaning}")
                        open(at + 1)
                    }
                }
            }
        },
        between = {
            task?.let {
                TextButton(onClick = {
                    helped = true
                    talk.help("What has to come across: ${it.points.joinToString(", ") { p -> p.label }}.", it.models.first())
                }) { Text("Help me") }
            }
        },
    )
}

/** What to tell Sam: three ways to understand the line, one of them right. A wrong one leaves the list. */
@Composable
private fun Meanings(heard: InterpretStep.Heard, onPick: (Boolean) -> Unit) {
    val options = remember(heard) { (heard.wrong + heard.meaning).shuffled() }
    var gone by remember(heard) { mutableStateOf(emptySet<String>()) }
    Text("What do you tell Sam?", style = MaterialTheme.typography.titleSmall)
    options.filter { it !in gone }.forEach { option ->
        OutlinedButton(
            onClick = {
                val right = option == heard.meaning
                if (!right) gone = gone + option
                onPick(right)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(option, modifier = Modifier.fillMaxWidth()) }
    }
}

/** What Sam said, and good ways to say it. */
@Composable
private fun SaidCard(say: InterpretStep.Say) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
            Text(say.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            say.models.forEach { model ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(model, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    SpeakerButton(model)
                }
            }
        }
    }
}
