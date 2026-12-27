package com.gleaped.italianlearning.ui.reading

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.reading.OutsideRepository
import com.gleaped.italianlearning.domain.coverage.Coverage
import com.gleaped.italianlearning.domain.coverage.CoverageBand
import com.gleaped.italianlearning.domain.coverage.KnownWords
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.reading.OutsideText
import com.gleaped.italianlearning.domain.reading.OutsideTexts
import com.gleaped.italianlearning.domain.speech.TextLanguage
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LocalWordLookup
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.WordLookupRequest
import com.gleaped.italianlearning.ui.components.rememberKnownWords
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.ReadAlongPassage
import com.gleaped.italianlearning.ui.practice.DrillScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

/**
 * "Dal mondo": Italian from outside the app, pasted, opened from a file or shared from the browser or a chat. It says how
 * much of it the learner knows, offers the few words worth knowing first, and turns it into short pages to read and hear.
 */
@Composable
fun OutsideScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { OutsideRepository.get(context) }
    val texts by repo.texts.collectAsStateWithLifecycle()
    val shared by SharedIn.waiting.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val tts = LocalAppContainer.current.tts
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { repo.load() }
    DisposableEffect(Unit) { onDispose { tts.stop() } }

    /** Keeps [raw] as a text and opens it; an address is fetched first. */
    suspend fun bring(raw: String, subject: String?) {
        busy = true
        problem = null
        val given = withContext(Dispatchers.Default) { OutsideTexts.shared(raw, subject) }
        val address = given.address
        val read = if (given.text.isBlank() && address != null) repo.fetch(address) else given
        val text = read?.text.orEmpty()
        busy = false
        when {
            text.isBlank() -> problem = "No text could be read from that page. Open it, copy the part you want to read and paste it here."
            !TextLanguage.isItalian(text) -> problem = "This does not look like Italian. The app can only help with Italian texts."
            else -> {
                val name = given.title.ifBlank { read?.title.orEmpty() }.ifBlank { OutsideTexts.titleOf(text) }
                val item = OutsideText(UUID.randomUUID().toString(), name, text, address.orEmpty(), System.currentTimeMillis())
                if (repo.save(item)) {
                    draft = ""
                    open = item.id
                } else {
                    problem = "This could not be saved. Free some space on the phone and try again."
                }
            }
        }
        if (problem != null && given.text.isNotBlank()) draft = given.text
    }

    LaunchedEffect(shared) {
        val item = shared?.takeIf { !it.isWord && it.audio == null } ?: return@LaunchedEffect
        open = null
        SharedIn.done(item)
        // On the screen's own scope: taking the item ends this effect.
        scope.launch { bring(item.text, item.subject) }
    }

    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = CharArray(OutsideTexts.MAX_CHARS * 3)
                        val reader = input.bufferedReader()
                        var size = 0
                        while (size < buffer.size) {
                            val n = reader.read(buffer, size, buffer.size - size)
                            if (n < 0) break
                            size += n
                        }
                        String(buffer, 0, size)
                    }
                }.getOrNull()
            }
            if (read.isNullOrBlank() || '\u0000' in read) problem = "That file holds no plain text. Subtitles (.srt, .vtt) and .txt files work." else bring(read, null)
        }
    }

    val current = texts?.firstOrNull { it.id == open }
    BackHandler(enabled = current != null) {
        tts.stop()
        open = null
    }
    DrillScaffold(
        "Dal mondo",
        onBack = {
            tts.stop()
            if (current != null) open = null else onBack()
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(remember(open, current?.page) { ScrollState(0) }).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (current != null) {
                Reader(current, onPage = { page -> scope.launch { repo.setPage(current.id, page) } }, onClose = { open = null })
                return@Column
            }
            Text("Il tuo italiano, fuori da qui", style = MaterialTheme.typography.titleLarge)
            Text(
                "Paste any Italian you want to understand: an article, a message, a recipe, song lyrics, the subtitles of a film. Or the address of a page. " +
                    "In your browser, tap Share and choose Leggi in Italiano. For a sign, a letter or a menu, copy the words with your phone's camera and paste them.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it.take(OutsideTexts.MAX_CHARS)
                    problem = null
                },
                label = { Text("Text or address") },
                minLines = 3,
                maxLines = 8,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = { file.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream")) }, enabled = !busy) { Text("Open a file, such as subtitles") }
            texts?.takeIf { it.isNotEmpty() }?.let { all ->
                Text("Le tue letture", style = MaterialTheme.typography.titleMedium)
                all.forEach { t -> TextRow(t, onOpen = { open = t.id }, onRemove = { scope.launch { repo.remove(t.id) } }) }
            }
            CheckButton(enabled = draft.isNotBlank() && !busy, onClick = { scope.launch { bring(draft, null) } }, label = if (busy) "Un attimo…" else "Leggi")
        }
    }
}

@Composable
private fun TextRow(text: OutsideText, onOpen: () -> Unit, onRemove: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    val pages = remember(text.text) { OutsideTexts.pages(text.text).size }
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                Text(
                    if (text.page >= pages) "Letto" else if (text.page == 0) "$pages ${if (pages == 1) "page" else "pages"}" else "Page ${text.page + 1} of $pages",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { asking = true }) { Text("Remove") }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Remove this text?") },
            text = { Text(text.title) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onRemove()
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Keep") } },
        )
    }
}

/** What the app can say about a text once its words have been looked up. */
internal data class Reckoning(val known: KnownWords, val coverage: Coverage, val worth: List<String>)

@Composable
internal fun rememberReckoning(text: String): Reckoning? {
    val dictionary = LocalAppContainer.current.dictionary
    val base = rememberKnownWords()
    val reckoning by produceState<Reckoning?>(null, base, text) {
        val mine = base ?: return@produceState
        value = withContext(Dispatchers.Default) {
            // The library's own words are ranked already; those of this text are looked up now.
            val ranks = dictionary.ranks(TextCoverage.tokens(text).toSet())
            val known = OutsideTexts.knownIn(text, mine.copy(ranks = ranks))
            Reckoning(known, TextCoverage.coverage(text, known), OutsideTexts.worthKnowing(text, known))
        }
    }
    return reckoning
}

@Composable
private fun Reader(text: OutsideText, onPage: (Int) -> Unit, onClose: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val pages = remember(text.text) { OutsideTexts.pages(text.text) }
    val page = text.page.coerceAtMost(pages.lastIndex)
    val words = pages[page]
    var readAlong by remember(page) { mutableStateOf(false) }
    var markNew by remember { mutableStateOf(true) }
    val reckoning = rememberReckoning(text.text)
    Text(text.title, style = MaterialTheme.typography.headlineSmall)
    if (pages.size > 1) {
        ProgressBar(progress = { page.toFloat() / pages.size }, modifier = Modifier.fillMaxWidth())
        Text("Page ${page + 1} of ${pages.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val r = reckoning
    if (r != null && page == 0) {
        Text(
            "You know about ${r.coverage.percent}% of the words. " + when (r.coverage.band) {
                CoverageBand.COMFORTABLE, CoverageBand.RIGHT -> "Read it straight through."
                CoverageBand.STRETCH -> "A stretch: go for the gist, and look up only what you need."
                CoverageBand.HARD -> "Hard for now: look at the words below first, and be happy with the main idea."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        val lookup = LocalWordLookup.current
        if (r.worth.isNotEmpty() && lookup != null && r.coverage.band != CoverageBand.COMFORTABLE) {
            Text("Words worth knowing first", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.worth.forEach { word ->
                    SuggestionChip(onClick = { lookup(WordLookupRequest(word, OutsideTexts.sentenceWith(word, text.text))) }, label = { Text(word) })
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceChip(selected = readAlong, onClick = { container.tts.stop(); readAlong = !readAlong }, label = { Text("Leggi e ascolta") })
        if (!readAlong) ChoiceChip(selected = markNew, onClick = { markNew = !markNew }, label = { Text("Mark new words") })
    }
    LookupHint()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            if (readAlong) ReadAlongPassage(words) else PlainText(words, r?.known?.takeIf { markNew })
        }
    }
    if (page > 0) OutlinedButton(onClick = { container.tts.stop(); onPage(page - 1) }, modifier = Modifier.fillMaxWidth()) { Text("Indietro") }
    val last = page == pages.lastIndex
    CheckButton(
        enabled = true,
        onClick = {
            container.tts.stop()
            val today = LocalDate.now().toEpochDay()
            // A page read again after the end does not count twice.
            if (text.page == page) container.appScope.launch {
                container.settings.addOutsideWords(TextCoverage.tokens(words).size, today)
                container.learning.recordExtraPractice(1)
            }
            scope.launch { onPage(page + 1) }
            if (last) onClose()
        },
        label = if (last) "Finito" else "Avanti",
    )
}

/** The page as it is, with the words the learner has not met in colour. */
@Composable
internal fun PlainText(text: String, known: KnownWords?) {
    val new = SpanStyle(background = MaterialTheme.colorScheme.tertiaryContainer, color = MaterialTheme.colorScheme.onTertiaryContainer)
    val shown = remember(text, known, new) {
        buildAnnotatedString {
            append(text)
            known?.let { k -> TextCoverage.unknownRanges(text, k).forEach { addStyle(new, it.first, it.last + 1) } }
        }
    }
    LookupText(shown)
}
