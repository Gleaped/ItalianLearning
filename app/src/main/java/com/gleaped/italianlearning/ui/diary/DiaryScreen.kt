package com.gleaped.italianlearning.ui.diary

import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.rememberPracticeLevel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.domain.writing.Diary
import com.gleaped.italianlearning.domain.writing.SavedWriting
import com.gleaped.italianlearning.data.writing.Drafts
import androidx.compose.ui.platform.LocalContext
import com.gleaped.italianlearning.speech.SpeechCapture
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.WritingNotes
import com.gleaped.italianlearning.ui.lesson.AnswerField
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * "Diario": a question a day about the learner's own life, answered in a few sentences, with
 * the offline writing check afterwards and the past entries to reread.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiaryScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val container = LocalAppContainer.current
    val entries by container.writing.entries.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.writing.load() }
    // Kept as it is typed, so a back swipe or a call never costs today's entry.
    val context = LocalContext.current
    val drafts = remember { Drafts(context) }
    var today by rememberSaveable { mutableLongStateOf(openDay(drafts)) }
    val diary = entries.filter { Diary.isDiary(it) }
    val todayEntry = diary.firstOrNull { Diary.dayOf(it) == today }

    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val level = picked ?: rememberPracticeLevel(Diary.LEVELS)
    var shift by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val draftKey = Diary.idFor(today)
    var draft by rememberSaveable { mutableStateOf(drafts.read(draftKey)) }
    var notSaved by rememberSaveable { mutableStateOf(false) }
    // A page left open overnight turns to the new day; a text begun yesterday is finished as yesterday's.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val now = LocalDate.now().toEpochDay()
        if (now != today && draft.isBlank()) {
            today = now
            editing = false
            draft = drafts.read(Diary.idFor(now))
        }
    }
    val prompt = Diary.promptFor(today, level, shift)

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Diario") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val yesterdays = today < LocalDate.now().toEpochDay()
            if (yesterdays && (todayEntry == null || editing)) {
                Text(
                    "La pagina di ieri. You began this yesterday; today's question comes when it is saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val streak = Diary.streak(diary, today)
            Text(
                if (streak >= 2) "$streak giorni di fila. A few sentences a day about your own life." else "A few sentences a day about your own life.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (todayEntry == null || editing) {
                Text(
                    "Missing a word? Write it in English and go on. You get the Italian when you save.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (todayEntry != null && !editing) {
                Text(if (yesterdays) "Ieri" else "Oggi", style = MaterialTheme.typography.titleLarge)
                EntryCard(todayEntry, expanded = true)
                WritingNotes(todayEntry.latest)
                OutlinedButton(
                    onClick = {
                        draft = drafts.read(draftKey).ifBlank { todayEntry.latest }
                        editing = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (yesterdays) "Edit this entry" else "Edit today's entry") }
                // Yesterday's text is done: today has a question of its own.
                if (yesterdays) {
                    OutlinedButton(
                        onClick = {
                            val now = LocalDate.now().toEpochDay()
                            today = now
                            shift = 0
                            draft = drafts.read(Diary.idFor(now))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("La domanda di oggi") }
                }
                onFinished?.let { CheckButton(enabled = true, onClick = it, label = finishLabel) }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Diary.LEVELS.forEach { l ->
                        ChoiceChip(selected = level == l, onClick = { picked = l }, label = { Text(l) })
                    }
                }
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row {
                            LookupText(prompt.italian, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            SpeakerButton(prompt.italian)
                        }
                        Text(prompt.english, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic)
                        Text("Prova: ${prompt.focus}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                if (draft.isBlank()) {
                    TextButton(onClick = { shift++ }) { Text("Un'altra domanda") }
                }
                AnswerField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        drafts.keep(draftKey, it)
                    },
                    enabled = true,
                    onDone = {},
                    label = "Scrivi qui, o raccontalo",
                    singleLine = false,
                    minLines = 5,
                )
                val settings by container.settings.settings.collectAsStateWithLifecycle(null)
                var micFails by remember { mutableStateOf(false) }
                if (settings?.speechNow() == true && !micFails) {
                    SpeechCapture(
                        enabled = true,
                        onResult = { heard ->
                            heard.firstOrNull { it.isNotBlank() }?.let { said ->
                                draft = Diary.withSpoken(draft, said)
                                drafts.keep(draftKey, draft)
                                container.appScope.launch { container.talkLog.add(said) }
                            }
                        },
                        onUnavailable = { micFails = true },
                        patience = Patience.TALKING,
                        invitation = "Or tell it: one sentence at a time",
                    )
                }
                val sentences = Diary.sentenceCount(draft)
                Text(
                    if (sentences >= Diary.TARGET_SENTENCES) {
                        "$sentences sentences. Ben fatto!"
                    } else {
                        "$sentences of ${Diary.TARGET_SENTENCES} sentences"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        val text = draft.trim()
                        val firstToday = todayEntry == null
                        val now = System.currentTimeMillis()
                        // An edit keeps the rest of the entry, such as its marks.
                        val entry = todayEntry?.copy(text = text, revision = "", savedAtMillis = now) ?: SavedWriting(
                            id = Diary.idFor(today),
                            exerciseId = Diary.idFor(today),
                            prompt = prompt.italian,
                            text = text,
                            savedAtMillis = now,
                        )
                        container.appScope.launch {
                            val stored = container.writing.save(entry)
                            notSaved = !stored
                            // Until it is safely stored, the draft stays where it is.
                            if (stored) {
                                if (firstToday) runCatching { container.learning.recordExtraPractice(sentences) }
                                editing = false
                                draft = ""
                                drafts.keep(draftKey, "")
                            }
                        }
                    },
                    enabled = sentences >= 1,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save and check") }
                if (notSaved) {
                    Text(
                        "This could not be saved. Free some space on the phone and try again; the text stays here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            val past = diary.filter { Diary.dayOf(it) != today }.take(14)
            if (past.isNotEmpty()) {
                HorizontalDivider()
                Text("Giorni passati", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Rereading your own Italian a few days later is a quick way to spot what you would now say differently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                past.forEach { EntryCard(it, expanded = false) }
            }
        }
    }
}

/** Today, or yesterday while a text begun then still waits to be finished. */
private fun openDay(drafts: Drafts): Long {
    val now = LocalDate.now().toEpochDay()
    return if (drafts.read(Diary.idFor(now)).isBlank() && drafts.read(Diary.idFor(now - 1)).isNotBlank()) now - 1 else now
}

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)

@Composable
private fun EntryCard(entry: SavedWriting, expanded: Boolean) {
    var open by remember { mutableStateOf(expanded) }
    Card(onClick = { open = !open }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Diary.dayOf(entry)?.let { day ->
                Text(
                    LocalDate.ofEpochDay(day).format(dayFormat).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(entry.prompt, style = MaterialTheme.typography.titleSmall)
            if (open) {
                LookupText(entry.latest, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(entry.latest, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            }
        }
    }
}
