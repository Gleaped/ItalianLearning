package com.gleaped.italianlearning.ui.reading

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.reading.NewsRepository
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.practice.Followed
import com.gleaped.italianlearning.domain.practice.RealSession
import com.gleaped.italianlearning.domain.reading.Bulletin
import com.gleaped.italianlearning.domain.reading.Headline
import com.gleaped.italianlearning.domain.reading.News
import com.gleaped.italianlearning.domain.reading.Newscast
import com.gleaped.italianlearning.domain.reading.OutsideTexts
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.ClipControls
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberClip
import com.gleaped.italianlearning.ui.components.rememberKnownWords
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.TellNewsCard
import com.gleaped.italianlearning.ui.practice.DrillScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * "Notizie": the radio's bulletin in plain Italian, heard first and read afterwards, and the headlines of the papers with
 * how much of each the learner knows. Nothing is fetched before this screen is opened.
 */
@Composable
fun NewsScreen(
    onBack: () -> Unit,
    /** Opens an article in Dal mondo. */
    onArticle: (Headline) -> Unit,
    /** Set when the screen is a step of the day's session: a bulletin then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val context = LocalContext.current
    val repo = remember { NewsRepository.get(context) }
    val scope = rememberCoroutineScope()
    val bulletins by repo.bulletins.collectAsStateWithLifecycle()
    var headlines by remember { mutableStateOf<List<Headline>?>(null) }
    var newscast by remember { mutableStateOf<Newscast?>(null) }
    var fetching by remember { mutableStateOf(true) }
    var reached by remember { mutableStateOf(true) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    suspend fun fetch() {
        fetching = true
        reached = repo.refresh()
        newscast = repo.newscast()
        headlines = repo.headlines()
        fetching = false
    }
    LaunchedEffect(Unit) {
        repo.load()
        fetch()
    }

    val current = bulletins?.firstOrNull { it.id == open }
    val cast = newscast?.takeIf { it.id == open }
    val inside = current != null || cast != null
    BackHandler(enabled = inside) { open = null }
    DrillScaffold("Notizie", onBack = { if (inside) open = null else onBack() }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(remember(open) { ScrollState(0) }).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (current != null) {
                BulletinPage(current, bulletins.orEmpty(), if (onFinished != null) finishLabel else "Finito") { if (onFinished != null) onFinished() else open = null }
                return@Column
            }
            if (cast != null) {
                NewscastPage(cast, if (onFinished != null) finishLabel else "Finito") { if (onFinished != null) onFinished() else open = null }
                return@Column
            }
            Text("Che cosa succede nel mondo", style = MaterialTheme.typography.titleLarge)
            Text(
                "The radio of Italian-speaking Switzerland reads the news in plain Italian from Monday to Friday, two or three minutes, and puts the words beside it. Hear it first, then read.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (fetching) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!fetching && !reached) {
                Text(
                    if (bulletins.isNullOrEmpty()) "The news could not be fetched. This needs an internet connection." else "No new bulletins could be fetched. These are the last ones.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { scope.launch { fetch() } }) { Text("Try again") }
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(News.LIST))) } }) { Text("Open the radio's page") }
                }
            }
            bulletins?.take(SHOWN)?.forEach { b -> BulletinCard(b) { open = b.id } }
            newscast?.let { n ->
                OutlinedCard(onClick = { open = n.id }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Il notiziario" + hourOf(n), style = MaterialTheme.typography.titleMedium)
                        Text(
                            "The same radio's real news at full speed, two or three minutes, new every hour",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            headlines?.takeIf { it.isNotEmpty() }?.let { Papers(it, onArticle) }
            // Without a connection the day's plan must go on all the same.
            if (onFinished != null && !fetching && bulletins.isNullOrEmpty() && newscast == null) CheckButton(enabled = true, onClick = onFinished, label = finishLabel)
        }
    }
}

@Composable
private fun BulletinCard(bulletin: Bulletin, onOpen: () -> Unit) {
    val reckoning = rememberReckoning(remember(bulletin) { bulletin.stories.joinToString("\n") { "${it.title}.\n${it.text}" } })
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(dayName(bulletin), style = MaterialTheme.typography.titleMedium)
            // What they are about is for the ear to find out.
            Text(
                "${bulletin.stories.size} ${if (bulletin.stories.size == 1) "story" else "stories"}" +
                    (reckoning?.let { ", you know about ${it.coverage.percent}% of the words" } ?: "") + if (bulletin.heard) ". Sentito" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** First the recording alone, with headlines to tick; then its words, with the recording still at hand. */
@Composable
private fun BulletinPage(bulletin: Bulletin, all: List<Bulletin>, endLabel: String, onEnd: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val repo = remember { NewsRepository.get(context) }
    val clip = rememberClip()
    var silent by remember(bulletin.id) { mutableStateOf(false) }
    val sound by produceState<File?>(null, bulletin.id) {
        value = repo.sound(bulletin.id, bulletin.audio)
        silent = value?.let { clip.open(it) } != true
    }
    val choices = remember(bulletin.id) { News.choices(bulletin, all) }
    var ticked by remember(bulletin.id) { mutableStateOf(emptySet<String>()) }
    var reading by rememberSaveable(bulletin.id) { mutableStateOf(false) }
    val right = choices.count { it.said == (it.title in ticked) }

    Text(dayName(bulletin), style = MaterialTheme.typography.titleLarge)
    when {
        silent -> Text("The recording could not be fetched, but you can read the news.", style = MaterialTheme.typography.bodyMedium)
        sound == null -> {
            Text("Fetching the recording…", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        else -> ClipControls(clip)
    }

    if (!reading) {
        if (choices.isNotEmpty() && !silent) {
            Text("Di che cosa hanno parlato?", style = MaterialTheme.typography.titleMedium)
            Text("Listen, and tick what was in the news. Some of these were not.", style = MaterialTheme.typography.bodyMedium)
            Column {
                choices.forEach { c ->
                    val on = c.title in ticked
                    Row(
                        Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { ticked = if (on) ticked - c.title else ticked + c.title }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(checked = on, onCheckedChange = null)
                        Text(c.title, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        } else if (!silent) {
            Text("Listen first without the words. What was it about? Say it to yourself in a sentence, then read.", style = MaterialTheme.typography.bodyMedium)
        }
        CheckButton(enabled = true, onClick = { reading = true }, label = if (ticked.isEmpty()) "Leggi il testo" else "Controlla e leggi")
        return
    }

    if (ticked.isNotEmpty()) {
        VerdictLine(if (right == choices.size) "Tutto giusto!" else "$right su ${choices.size} giuste.", good = right * 3 >= choices.size * 2)
        choices.filter { it.said != (it.title in ticked) }.forEach { c ->
            Text((if (c.said) "This one was there: " else "This one was not: ") + c.title, style = MaterialTheme.typography.bodyMedium)
        }
    }
    val whole = remember(bulletin.id) { bulletin.stories.joinToString("\n") { "${it.title}.\n${it.text}" } }
    val reckoning = rememberReckoning(whole)
    WorthWords(reckoning?.worth.orEmpty(), whole, "Words worth knowing")
    LookupHint()
    bulletin.stories.forEach { s ->
        Text(s.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        PlainText(s.text, reckoning?.known)
    }
    val speaking by remember { container.settings.settings.map { it.speechNow() }.distinctUntilChanged() }.collectAsStateWithLifecycle(false)
    if (speaking) TellNewsCard(whole)
    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(bulletin.address))) } }) { Text("RSI, Notizie in lingua facile: open the page") }
    CheckButton(
        enabled = true,
        onClick = {
            clip.pause()
            val minutes = ((clip.length + 30_000) / 60_000).coerceAtLeast(1)
            val heard = !silent && clip.length > 0
            val followed = when {
                ticked.isEmpty() -> Followed.GIST
                right == choices.size -> Followed.ALL
                right * 3 >= choices.size * 2 -> Followed.MOST
                right * 2 >= choices.size -> Followed.GIST
                else -> Followed.LITTLE
            }
            if (!bulletin.heard) container.appScope.launch {
                val today = LocalDate.now().toEpochDay()
                if (heard) container.settings.addReal(RealSession(today, News.SOURCE, minutes, followed), closes = false)
                container.settings.addOutsideWords(TextCoverage.tokens(whole).size, today)
                container.learning.recordExtraPractice(1)
                repo.markHeard(bulletin.id)
            }
            onEnd()
        },
        label = endLabel,
    )
}

/** The hourly news has no text: it is heard, and then the phone writes it down. */
@Composable
private fun NewscastPage(cast: Newscast, endLabel: String, onEnd: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val repo = remember { NewsRepository.get(context) }
    val scope = rememberCoroutineScope()
    val clip = rememberClip()
    var silent by remember(cast.id) { mutableStateOf(false) }
    val sound by produceState<File?>(null, cast.id) {
        value = repo.sound(cast.id, cast.audio)
        silent = value?.let { clip.open(it) } != true
    }
    var followed by rememberSaveable(cast.id) { mutableStateOf<Followed?>(null) }
    var words by rememberSaveable(cast.id) { mutableStateOf("") }
    var writing by remember(cast.id) { mutableStateOf(false) }
    var problem by remember(cast.id) { mutableStateOf<String?>(null) }

    Text("Il notiziario" + hourOf(cast), style = MaterialTheme.typography.titleLarge)
    when {
        silent -> Text("The recording could not be fetched. Try again in a while.", style = MaterialTheme.typography.bodyMedium)
        sound == null -> {
            Text("Fetching the recording…", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        else -> ClipControls(clip)
    }
    val file = sound
    if (!silent && file != null) {
        Text("Quanto hai capito?", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Followed.entries.forEach { f -> ChoiceChip(selected = followed == f, onClick = { followed = f }, label = { Text(f.italian) }) }
        }
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        if (writing) {
            Text("Sto scrivendo…", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (words.isBlank()) {
            Text("There is no text for this one. The phone can write it down for you, with a mistake here and there in the names.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = {
                    clip.pause()
                    scope.launch {
                        if (!container.transcriber.available()) {
                            problem = "To write recordings down, the app needs a recogniser of its own. Download one in Impostazioni, Parlare."
                            return@launch
                        }
                        writing = true
                        try {
                            words = container.transcriber.transcribe(file, container.settings.current(), MAX_SECONDS).orEmpty()
                            problem = if (words.isBlank()) "No words were found in that recording." else null
                        } finally {
                            writing = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Write it down") }
        }
    }
    if (words.isNotBlank()) {
        val reckoning = rememberReckoning(words)
        WorthWords(reckoning?.worth.orEmpty(), words, "Words worth knowing")
        LookupHint()
        PlainText(words, reckoning?.known)
    }
    CheckButton(
        enabled = followed != null || silent,
        onClick = {
            clip.pause()
            val minutes = ((clip.length + 30_000) / 60_000).coerceAtLeast(1)
            followed?.takeIf { !silent }?.let { f ->
                container.appScope.launch {
                    container.settings.addReal(RealSession(LocalDate.now().toEpochDay(), News.NEWSCAST_SOURCE, minutes, f), closes = false)
                    container.learning.recordExtraPractice(1)
                }
            }
            onEnd()
        },
        label = endLabel,
    )
}

private fun hourOf(cast: Newscast): String =
    cast.millis?.let { " delle " + Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(HOUR) }.orEmpty()

/** Today's headlines, those the learner can read most of first. A tap brings the article into Dal mondo. */
@Composable
private fun Papers(headlines: List<Headline>, onArticle: (Headline) -> Unit) {
    val dictionary = LocalAppContainer.current.dictionary
    val base = rememberKnownWords()
    val sorted by produceState<List<Pair<Headline, Int>>?>(null, headlines, base) {
        val mine = base ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val newest = headlines.groupBy { it.paper }.values.flatMap { it.take(PER_PAPER) }
            val ranks = dictionary.ranks(newest.flatMap { TextCoverage.tokens("${it.title} ${it.about}") }.toSet())
            newest.map { h ->
                val text = "${h.title}. ${h.about}"
                h to TextCoverage.coverage(text, OutsideTexts.knownIn(text, mine.copy(ranks = ranks))).percent
            }.sortedByDescending { it.second }
        }
    }
    Text("Dai giornali", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    Text("Today's headlines, the easiest for you first. Tap one to read the article in Dal mondo.", style = MaterialTheme.typography.bodyMedium)
    sorted?.take(HEADLINES)?.forEach { (h, percent) ->
        OutlinedCard(onClick = { onArticle(h) }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(h.title, style = MaterialTheme.typography.bodyLarge)
                Text("${h.paper}, you know about $percent% of these words", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun dayName(bulletin: Bulletin): String =
    News.day(bulletin)?.format(DAY)?.replaceFirstChar { it.uppercase() } ?: "Notiziario"

private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)
private val HOUR = DateTimeFormatter.ofPattern("H:mm")
private const val MAX_SECONDS = 300
private const val SHOWN = 6
private const val PER_PAPER = 20
private const val HEADLINES = 12
