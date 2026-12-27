package com.gleaped.italianlearning.ui.conversation

import android.Manifest
import android.content.Context
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.conversation.CallEngine
import com.gleaped.italianlearning.domain.conversation.CallNote
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.conversation.PhoneCall
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.reminders.Notifications
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.rememberLeaveGuard
import com.gleaped.italianlearning.ui.practice.DrillMemoryNote
import com.gleaped.italianlearning.ui.practice.RoundEnd
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import java.time.LocalDate
import kotlinx.coroutines.launch

/** So many dictionary entries for "come si dice". */
private const val ENTRIES_SHOWN = 3

/** "Pronto?": the phone rings, and there is only a voice. [answered] is the call taken from a notification. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallScreen(
    onBack: () -> Unit,
    answered: String? = null,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var calls by remember { mutableStateOf<List<PhoneCall>>(emptyList()) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    var call by remember { mutableStateOf<PhoneCall?>(null) }
    var picked by remember { mutableStateOf(false) }
    var underWay by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Notifications.cancelCall(context)
        DrillMemoryRepository.get(context).load()
        lines = container.conversations.partnerLines()
        calls = container.phoneCalls.all()
        if (answered != null && call == null) {
            call = calls.firstOrNull { it.id == answered }
            picked = call != null
        }
    }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) { onDispose { GuidedSessionHolder.talking.value = false } }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Hang up?",
        text = "The call ends here and starts again another time.",
        onLeave = {
            container.tts.stop()
            onBack()
        },
    )

    fun ring() {
        scope.launch {
            call = container.phoneCalls.next(not = call)
            picked = false
        }
    }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(call?.takeIf { picked }?.caller ?: "Pronto?") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val now = call
            when {
                now == null -> Before(calls.size, ready = calls.isNotEmpty(), onRing = { ring() })
                !picked -> Ringing(now, onAnswer = { picked = true }, onDecline = { call = null })
                else -> OnThePhone(now, lines, onUnderWay = { underWay = it }, onAgain = { ring() }, onSetup = { call = null }, onBack, onFinished, finishLabel)
            }
        }
    }
}

@Composable
private fun Before(count: Int, ready: Boolean, onRing: () -> Unit) {
    val container = LocalAppContainer.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("E se squilla il telefono?", style = MaterialTheme.typography.titleLarge)
        Text(
            "Somebody rings and wants something. There is no text and no hint, only a voice, as on a real phone. Answer as you like. " +
                "If you miss something, say “Può ripetere?”. When the call is over, three questions show whether you got what it was about.",
            style = MaterialTheme.typography.bodyMedium,
        )
        DrillMemoryNote(MemoryDrill.CALLS, count)
        Button(onClick = onRing, enabled = ready, modifier = Modifier.fillMaxWidth()) { Text("Fai squillare") }
        SurpriseSwitch(onChange = { on ->
            container.appScope.launch {
                container.settings.setSurpriseCalls(on)
                container.reminderScheduler.scheduleCall()
            }
        })
    }
}

/** One call a day at a time nobody knows; it needs the notifications. */
@Composable
private fun SurpriseSwitch(onChange: (Boolean) -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    var refused by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        if (granted) onChange(true)
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Call me by surprise", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (refused) "Italiano may not show notifications yet. Allow them in your phone's settings, then switch this on."
                    else "Once a day, between ten and eight, at a time you don't know. It comes as a notification.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings?.surpriseCalls == true,
                onCheckedChange = { on ->
                    when {
                        !on || Notifications.canPost(context) -> {
                            refused = false
                            onChange(on)
                        }
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> refused = true
                    }
                },
            )
        }
    }
}

/** The phone's own ringtone, as loud as calls are on it. */
private fun ringtone(context: Context): Ringtone? =
    runCatching { RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)) }.getOrNull()

@Composable
private fun Ringing(call: PhoneCall, onAnswer: () -> Unit, onDecline: () -> Unit) {
    val context = LocalContext.current
    val tone = remember(call) { ringtone(context) }
    DisposableEffect(tone) {
        runCatching { tone?.play() }
        onDispose { runCatching { tone?.stop() } }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { runCatching { tone?.stop() } }
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Drin, drin!", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(call.caller, style = MaterialTheme.typography.headlineMedium)
        Text(call.who, style = MaterialTheme.typography.bodyLarge)
        Button(onClick = onAnswer, modifier = Modifier.fillMaxWidth()) { Text("Rispondi") }
        TextButton(onClick = onDecline) { Text("Not now") }
    }
}

@Composable
private fun OnThePhone(
    call: PhoneCall,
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
    val engine = remember(call) { CallEngine(call, lines) }
    var over by remember(call) { mutableStateOf(false) }
    var hungUp by remember(call) { mutableStateOf(false) }
    val said = remember(call) { ArrayList<String>() }
    var grammar by remember(call) { mutableStateOf<List<WritingNote>>(emptyList()) }
    val talk = rememberTalk(call, call.callerIsMan, over)

    LaunchedEffect(call) { talk.partnerSays(listOf(engine.opening)) }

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

    fun remember(good: Boolean) {
        container.appScope.launch { memory.record(MemoryDrill.CALLS, call.id, good, LocalDate.now().toEpochDay()) }
    }

    fun answer(alternatives: List<String>) {
        if (over) return
        val heard = alternatives.firstOrNull { it.isNotBlank() } ?: return
        onUnderWay(true)
        GuidedSessionHolder.touch()
        val slips = LearnerErrors.find(heard)
        val reply = engine.respond(alternatives)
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

    if (hungUp) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (call.scam) "Ben fatto!" else "Hai riattaccato.", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                if (call.scam) "That was no bank. A bank never asks for a code on the phone, and hanging up is the right answer in every language."
                else "You will never know what ${call.caller} wanted. They will try again another day.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Transcript(call)
            RoundEnd(onAgain, "Read how it works", onSetup, onFinished, finishLabel, onBack)
        }
        return
    }

    TalkView(
        talk = talk,
        partnerName = call.caller,
        asking = !over,
        onSaid = { answer(it) },
        onSkip = {
            onUnderWay(true)
            val reply = engine.goOn()
            talk.partnerSays(reply.lines)
            if (reply.over) finish()
        },
        skipLabel = "Let them talk on",
        // Only the ear, as on a phone; a tap on a line shows it.
        showText = false,
        pinned = {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(if (over) "Call ended" else "On the phone", style = MaterialTheme.typography.labelMedium)
                        Text(call.who.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                    }
                    if (!over) {
                        TextButton(onClick = {
                            talk.pause()
                            over = true
                            hungUp = true
                            onUnderWay(false)
                            remember(good = call.scam)
                        }) { Text("Riattacca") }
                    }
                }
            }
        },
        footer = {
            if (over) {
                Notes(call.notes, "Che cosa voleva?", "This call will ring again soon.", onDone = { right -> remember(good = right == call.notes.size) }) {
                    if (grammar.isNotEmpty()) {
                        Text("Worth fixing", style = MaterialTheme.typography.titleSmall)
                        grammar.forEach { note ->
                            Text("“${note.quote}”", style = MaterialTheme.typography.bodyLarge)
                            Text(note.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Transcript(call)
                    RoundEnd(onAgain, "Read how it works", onSetup, onFinished, finishLabel, onBack)
                }
            }
        },
    )
}

/** What was it about? One question after the other, then [after]. */
@Composable
internal fun Notes(notes: List<CallNote>, title: String, soon: String, onDone: (Int) -> Unit, after: @Composable () -> Unit) {
    var given by remember(notes) { mutableStateOf<List<Boolean>>(emptyList()) }
    Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
    given.forEachIndexed { i, right ->
        val note = notes[i]
        Text(note.question, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text((if (right) "✓ " else "No. It was: ") + note.right, style = MaterialTheme.typography.bodyLarge)
    }
    val open = notes.getOrNull(given.size)
    if (open != null) {
        NoteQuestion(open) { right ->
            given = given + right
            if (given.size == notes.size) onDone(given.count { it })
        }
    } else {
        val right = given.count { it }
        Text(
            if (right == notes.size) "You got everything that mattered, by ear alone." else "$right of ${notes.size}. $soon",
            style = MaterialTheme.typography.bodyLarge,
        )
        after()
    }
}

@Composable
private fun NoteQuestion(note: CallNote, onAnswer: (Boolean) -> Unit) {
    val options = remember(note) { (note.wrong + note.right).shuffled() }
    Text(note.question, style = MaterialTheme.typography.titleMedium)
    options.forEach { option ->
        OutlinedButton(onClick = { onAnswer(option == note.right) }, modifier = Modifier.fillMaxWidth()) { Text(option, modifier = Modifier.fillMaxWidth()) }
    }
}

/** What the caller said, to read and hear again once the ear has done its work. */
@Composable
private fun Transcript(call: PhoneCall) {
    var open by remember(call) { mutableStateOf(false) }
    if (!open) {
        TextButton(onClick = { open = true }) { Text("Read what ${call.caller} said") }
        return
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
            (call.turns.map { it.line } + call.bye).forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    SpeakerButton(line, second = call.callerIsMan)
                }
            }
        }
    }
}
