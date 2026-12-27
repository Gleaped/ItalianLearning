package com.gleaped.italianlearning.ui.life

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.writing.Drafts
import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import com.gleaped.italianlearning.domain.life.MyStory
import com.gleaped.italianlearning.domain.life.Stories
import com.gleaped.italianlearning.domain.life.StoryBook
import com.gleaped.italianlearning.domain.life.StoryHelp
import com.gleaped.italianlearning.domain.life.StoryPrompt
import com.gleaped.italianlearning.domain.life.Told
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.WritingNotes
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.TellStoryCard
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * "Le tue storie": the learner's own answers to what everybody is asked, written once, corrected, and
 * told aloud with less and less in front of them ([Stories]). [startStory] opens one at once. As a step of the day
 * ([onFinished]) it opens the story that is due, and goes on once that has been told.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoriesScreen(onBack: () -> Unit, startStory: String? = null, onSay: () -> Unit = {}, onFinished: (() -> Unit)? = null, finishLabel: String = "") {
    val container = LocalAppContainer.current
    val saved by container.stories.stories.collectAsStateWithLifecycle()
    val book by produceState<StoryBook?>(null) {
        container.stories.load()
        value = container.stories.book()
    }
    var openId by rememberSaveable { mutableStateOf(startStory) }
    var begun by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now().toEpochDay()
    LaunchedEffect(saved != null) {
        if (onFinished != null && !begun) {
            openId = Stories.due(saved ?: return@LaunchedEffect, today).firstOrNull()?.id
            begun = true
        }
    }
    val prompt = book?.prompts?.firstOrNull { it.id == openId }
    // The step is done when the story it opened has been told, or when none was due any more.
    val told = saved?.let { list -> if (openId == null) true else list.any { it.id == openId && it.dueDay > today } } == true
    val leave = { if (openId != null && startStory == null) openId = null else onBack() }
    BackHandler(enabled = openId != null && startStory == null) { leave() }
    DisposableEffect(openId) { onDispose { container.tts.stop() } }
    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(prompt?.title ?: "Le tue storie") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        val b = book
        val mine = saved
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    b == null || mine == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    prompt != null -> StoryPage(prompt, mine.firstOrNull { it.id == prompt.id }, onSay)
                    else -> StoryList(b, mine) { openId = it }
                }
            }
            if (onFinished != null && begun && told) Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { CheckButton(enabled = true, onClick = onFinished, label = finishLabel) }
        }
    }
}

@Composable
private fun StoryList(book: StoryBook, mine: List<MyStory>, onOpen: (String) -> Unit) {
    val today = LocalDate.now().toEpochDay()
    val learner = rememberLearnerLevel()
    var showAll by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "People will ask you the same few things all your life. Write your answer once, then tell it until it comes without the page.",
            style = MaterialTheme.typography.bodyLarge,
        )
        val due = Stories.due(mine, today)
        if (due.isNotEmpty()) {
            Heading("Da raccontare oggi")
            due.forEach { StoryRow(it, highlighted = true) { onOpen(it.id) } }
        }
        val later = mine.filter { it !in due }.sortedBy { it.dueDay }
        if (later.isNotEmpty()) {
            Heading("Le storie che hai già")
            later.forEach { StoryRow(it, highlighted = false) { onOpen(it.id) } }
        }
        if (learner != null) {
            val open = Stories.open(book, mine) { StartLevel.distance(it, learner) }
            if (open.isNotEmpty()) {
                Heading(if (mine.isEmpty()) "Comincia da qui" else "Ancora da scrivere")
                (if (showAll) open else open.take(OPEN_SHOWN)).forEach { p ->
                    OutlinedCard(onClick = { onOpen(p.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(p.title, style = MaterialTheme.typography.titleMedium)
                            Text("${p.english} · ${p.level}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (open.size > OPEN_SHOWN && !showAll) TextButton(onClick = { showAll = true }) { Text("Show all ${open.size}") }
            }
        }
    }
}

private const val OPEN_SHOWN = 4

@Composable
private fun Heading(text: String) =
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })

@Composable
private fun StoryRow(story: MyStory, highlighted: Boolean, onOpen: () -> Unit) {
    val colours = if (highlighted) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.outlinedCardColors()
    Card(onClick = onOpen, colors = colours, border = if (highlighted) null else CardDefaults.outlinedCardBorder(), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(story.title, style = MaterialTheme.typography.titleMedium)
            Text(standing(story), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun standing(story: MyStory): String = when {
    story.stage >= Stories.OWNED -> "È tua. Told ${story.tellings} times"
    story.tellings == 0 -> "Written, not told yet"
    else -> "Next time: ${Stories.help(story.stage).italian.lowercase()}"
}

/** One story: first written and checked, then told. */
@Composable
private fun StoryPage(prompt: StoryPrompt, story: MyStory?, onSay: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val drafts = remember { Drafts(context) }
    val draftKey = "story-${prompt.id}"
    var editing by rememberSaveable(prompt.id) { mutableStateOf(false) }
    var draft by rememberSaveable(prompt.id) { mutableStateOf(drafts.read(draftKey)) }
    var justSaved by rememberSaveable(prompt.id) { mutableStateOf(false) }
    var failed by rememberSaveable(prompt.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row {
                    LookupText(prompt.question, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    SpeakerButton(prompt.question)
                }
                Text(prompt.english, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
            }
        }
        if (story == null || editing) {
            Text("Puoi parlare di:", style = MaterialTheme.typography.titleMedium)
            Column {
                prompt.points.forEach { p ->
                    LookupText("· ${p.it}", style = MaterialTheme.typography.bodyLarge)
                    Text(p.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
                }
            }
            Example(prompt)
            AnswerField(
                value = draft,
                onValueChange = {
                    draft = it
                    drafts.keep(draftKey, it)
                },
                enabled = true, onDone = {}, label = "La tua storia", singleLine = false, minLines = 6,
            )
            TextButton(onClick = onSay) { Text("Come si dice…?") }
            val words = AnswerNormalizer.wordCount(draft)
            Text(
                if (words < Stories.MIN_WORDS) "$words of at least ${Stories.MIN_WORDS} words" else "$words words. A minute aloud is about 110.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                enabled = words >= Stories.MIN_WORDS,
                onClick = {
                    val today = LocalDate.now().toEpochDay()
                    val next = story?.let { Stories.edited(it, draft, today) } ?: MyStory(prompt.id, prompt.title, draft.trim(), dueDay = today)
                    container.appScope.launch {
                        val stored = container.stories.put(next)
                        failed = !stored
                        if (stored) {
                            if (story == null) runCatching { container.learning.recordExtraPractice(1) }
                            drafts.keep(draftKey, "")
                            editing = false
                            justSaved = true
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save and check") }
            if (failed) Text("This could not be saved. Free some space on the phone and try again; the text stays here.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            return@Column
        }

        fun edit() {
            draft = drafts.read(draftKey).ifBlank { story.text }
            editing = true
            justSaved = false
        }
        if (justSaved) {
            LookupText(story.text, style = MaterialTheme.typography.bodyLarge)
            // Corrected before it is learned by heart, not after.
            WritingNotes(story.text)
            Button(onClick = { justSaved = false }, modifier = Modifier.fillMaxWidth()) { Text("It's ready: tell it") }
            OutlinedButton(onClick = { edit() }, modifier = Modifier.fillMaxWidth()) { Text("Correct it first") }
        } else {
            Telling(story)
            TextButton(onClick = { edit() }) { Text("Change the text") }
            Example(prompt)
        }
    }
}

/** Telling it: as much help as this stage allows, a recording to listen back to, and how it went. */
@Composable
private fun Telling(story: MyStory) {
    val container = LocalAppContainer.current
    val today = LocalDate.now().toEpochDay()
    val help = Stories.help(story.stage)
    var told by remember(story.id, story.tellings) { mutableStateOf(false) }
    if (story.dueDay > today) {
        Text(
            if (story.stage >= Stories.OWNED) "È tua: this one comes by itself." else "Told. It comes back in ${days(story.dueDay - today)}.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Text(help.italian, style = MaterialTheme.typography.titleLarge)
    Text(help.english, style = MaterialTheme.typography.bodyMedium)
    Stories.cues(story.text, help).let { cues ->
        if (help == StoryHelp.TEXT) {
            LookupText(story.text, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeakerButton(story.text)
                Text("Hear it first", style = MaterialTheme.typography.bodyMedium)
            }
        } else if (cues.isNotEmpty()) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cues.forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
    TellStoryCard(story.text, AnswerNormalizer.wordCount(story.text), key = "${story.id}-${story.tellings}") { told = true }
    Text("Com'è andata?", style = MaterialTheme.typography.titleMedium)
    if (!told) Text("Told it to somebody, or to the wall? That counts too.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Told.entries.forEach { how ->
        OutlinedButton(
            onClick = {
                container.appScope.launch {
                    val next = Stories.told(story, how, today)
                    if (container.stories.put(next)) runCatching { container.learning.recordExtraPractice(1) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("${how.italian} · ${how.english}") }
    }
}

private fun days(n: Long): String = if (n == 1L) "one day" else "$n days"

/** Somebody else's answer, folded away until it is wanted. */
@Composable
private fun Example(prompt: StoryPrompt) {
    var open by rememberSaveable(prompt.id) { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(if (open) "Hide the example" else "See how somebody else tells it") }
    if (!open) return
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            LookupText(prompt.example, style = MaterialTheme.typography.bodyLarge)
            SpeakerButton(prompt.example)
        }
    }
}
