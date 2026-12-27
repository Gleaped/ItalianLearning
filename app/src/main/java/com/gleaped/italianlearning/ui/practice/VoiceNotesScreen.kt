package com.gleaped.italianlearning.ui.practice

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.TableTalks
import com.gleaped.italianlearning.domain.practice.VoiceNote
import com.gleaped.italianlearning.domain.practice.VoiceNotes
import com.gleaped.italianlearning.speech.LiveStudio
import com.gleaped.italianlearning.speech.LiveTake
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.reading.NewWordsOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

/** "Vocali": one message at a time. Heard at the speed of one's choice, three questions, then the words and two replies. */
@Composable
fun VoiceNotesScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: one message, then a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val tts = container.tts
    val scope = rememberCoroutineScope()
    val level = rememberLearnerLevel()
    val memory = remember { DrillMemoryRepository.get(context) }
    val states by memory.all.collectAsStateWithLifecycle()
    val studio = remember { LiveStudio(context, tts) }
    val today = remember { LocalDate.now().toEpochDay() }
    var all by remember { mutableStateOf<List<VoiceNote>>(emptyList()) }
    var note by remember { mutableStateOf<VoiceNote?>(null) }
    var speed by remember { mutableStateOf(1f) }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            studio.clear()
        }
    }
    fun next() {
        note = VoiceNotes.next(all, level ?: "B1", DrillMemory.of(MemoryDrill.NOTES, memory.all.value), today)
    }
    LaunchedEffect(level) {
        if (level == null || note != null) return@LaunchedEffect
        memory.load()
        all = withContext(Dispatchers.IO) {
            runCatching {
                VoiceNotes.parse(context.assets.open("practice/vocali.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
        next()
    }

    DrillScaffold(
        "Vocali",
        onBack = {
            tts.stop()
            onBack()
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(remember(note) { ScrollState(0) }).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val current = note ?: return@Column
            Message(
                note = current,
                studio = studio,
                speed = speed,
                onSpeed = { speed = it },
                onAnswered = { right ->
                    scope.launch {
                        memory.record(MemoryDrill.NOTES, current.id, right, today)
                        container.settings.addRadioWords(current.lines.sumOf { it.split(' ').size }, today)
                        container.learning.recordExtraPractice(current.questions.size)
                    }
                },
                onNext = {
                    tts.stop()
                    if (onFinished != null) onFinished() else next()
                },
                nextLabel = if (onFinished != null) finishLabel else "Prossimo vocale",
                heard = DrillMemory.of(MemoryDrill.NOTES, states).size,
                of = all.size,
            )
        }
    }
}

@Composable
private fun Message(
    note: VoiceNote,
    studio: LiveStudio,
    speed: Float,
    onSpeed: (Float) -> Unit,
    onAnswered: (Boolean) -> Unit,
    onNext: () -> Unit,
    nextLabel: String,
    heard: Int,
    of: Int,
) {
    val tts = LocalAppContainer.current.tts
    var take by remember(note) { mutableStateOf<LiveTake?>(null) }
    var voiceless by remember(note) { mutableStateOf(false) }
    var started by remember(note) { mutableStateOf(false) }
    var picked by remember(note) { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var replies by remember(note) { mutableStateOf(false) }
    val options = remember(note) { note.questions.map { TableTalks.options(it, Random(System.nanoTime())) } }

    LaunchedEffect(note) {
        val made = studio.take(note.piece, VoiceNotes.STAGE)
        take = made
        voiceless = made == null
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(note.sender, style = MaterialTheme.typography.titleLarge)
            Text(note.scene, style = MaterialTheme.typography.bodyMedium)
            Text("${note.level} · $heard of $of heard", style = MaterialTheme.typography.labelMedium)
        }
    }
    if (voiceless) {
        Text(
            "This needs an Italian voice. Download the recorded voices in Impostazioni, Voci e audio, or install Italian for the phone's own voice in Android settings.",
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    val ready = take
    fun play(at: Float) {
        ready?.let { tts.playFiles(listOf(it.scene), at) }
    }
    FilledTonalButton(
        onClick = {
            started = true
            play(speed)
        },
        enabled = ready != null,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) { Text(if (ready == null) "Un attimo…" else if (started) "Ascolta di nuovo" else "Ascolta il vocale") }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VoiceNotes.SPEEDS.forEach { s ->
            ChoiceChip(
                selected = speed == s,
                onClick = {
                    onSpeed(s)
                    if (started) play(s)
                },
                label = { Text(if (s % 1f == 0f) "${s.toInt()}×" else "$s×") },
            )
        }
    }
    if (!started || ready == null) return

    TableQuestions(note.questions, options, picked) { now ->
        picked = now
        if (now.size == note.questions.size) onAnswered(note.questions.withIndex().all { (i, q) -> now[i] == q.right })
    }
    if (picked.size < note.questions.size) return

    val right = note.questions.withIndex().count { (i, q) -> picked[i] == q.right }
    VerdictLine(if (right == note.questions.size) "Hai capito tutto!" else "$right su ${note.questions.size}", good = right * 2 > note.questions.size)
    LookupHint()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            note.lines.forEach { LookupText(it) }
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        LookupText(note.note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
    }
    NewWordsOf(remember(note) { note.lines.joinToString("\n") })
    Text("Rispondi", style = MaterialTheme.typography.titleLarge)
    Text("Say your answer aloud, as if you were recording it, before you look.", style = MaterialTheme.typography.bodyMedium)
    if (replies) {
        note.replies.forEach { reply ->
            OutlinedButton(onClick = { tts.speak(reply) }, modifier = Modifier.fillMaxWidth()) { Text(reply) }
        }
    } else {
        TextButton(onClick = { replies = true }) { Text("Two replies that would do") }
    }
    CheckButton(enabled = true, onClick = onNext, label = nextLabel)
}
