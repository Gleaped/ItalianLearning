package com.gleaped.italianlearning.ui.life

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.life.Bivio
import com.gleaped.italianlearning.domain.life.BivioBook
import com.gleaped.italianlearning.domain.life.BivioPage
import com.gleaped.italianlearning.domain.life.BivioReading
import com.gleaped.italianlearning.domain.life.BivioStory
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import kotlinx.coroutines.launch

/** "Al bivio": stories that ask the reader what to do next. They go on where they were left. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BivioScreen(onBack: () -> Unit, startStory: String? = null) {
    val container = LocalAppContainer.current
    val readings by container.bivi.readings.collectAsStateWithLifecycle()
    val book by produceState<BivioBook?>(null) { value = container.bivi.book() }
    LaunchedEffect(Unit) { container.bivi.load() }
    var storyId by rememberSaveable { mutableStateOf(startStory) }
    val story = book?.stories?.firstOrNull { it.id == storyId }
    val leave: () -> Unit = {
        container.tts.stop()
        if (storyId != null) storyId = null else onBack()
    }
    BackHandler(enabled = storyId != null) { leave() }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(story?.title ?: "Al bivio") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val b = book
            val read = readings
            when {
                b == null || read == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                story == null -> Stories(b, read) { storyId = it }
                else -> Reading(story, read.firstOrNull { it.story == story.id })
            }
        }
    }
}

@Composable
private fun Stories(book: BivioBook, readings: List<BivioReading>, onOpen: (String) -> Unit) {
    val level = rememberLearnerLevel()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("You are in the story, and what happens next is up to you.", style = MaterialTheme.typography.bodyLarge)
        (if (level == null) book.stories else book.stories.sortedBy { StartLevel.distance(it.level, level) }).forEach { s ->
            val reading = readings.firstOrNull { it.story == s.id }
            OutlinedCard(onClick = { onOpen(s.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                    Text("${s.english} · ${s.level}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (reading != null) Text(endings(reading, s), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

private fun endings(reading: BivioReading, story: BivioStory): String = "${reading.found.size} of ${story.endings.size} endings found"

@Composable
private fun Reading(story: BivioStory, reading: BivioReading?) {
    val container = LocalAppContainer.current
    val page = Bivio.page(story, reading)
    fun go(next: BivioReading) {
        container.tts.stop()
        container.appScope.launch {
            container.bivi.put(next)
            if (Bivio.page(story, next).ending != null) runCatching { container.learning.recordExtraPractice(next.path.size) }
        }
    }
    // Each page begins at its top.
    key(page.id) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LookupText(page.text, style = MaterialTheme.typography.bodyLarge)
            SpeakerButton(page.text)
            if (page.ending == null) {
                Text("Che cosa fai?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                page.choices.forEach { c ->
                    OutlinedCard(onClick = { go(Bivio.turn(story, reading, c.to)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(c.it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(16.dp))
                    }
                }
                if (reading != null && reading.path.size > 1) TextButton(onClick = { go(Bivio.restart(reading)) }) { Text("Start again") }
            } else if (reading != null) {
                Ending(page, story, reading, onBack = { go(Bivio.back(reading)) }, onRestart = { go(Bivio.restart(reading)) })
            }
        }
    }
}

@Composable
private fun Ending(page: BivioPage, story: BivioStory, reading: BivioReading, onBack: () -> Unit, onRestart: () -> Unit) {
    Text("Fine: ${page.ending}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
    Text(endings(reading, story), style = MaterialTheme.typography.labelLarge)
    Text("Now close your eyes and tell it to somebody in four sentences: where you were, what you chose, what came of it.", style = MaterialTheme.typography.bodyLarge)
    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Go back and choose differently") }
    OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) { Text("Start again from the beginning") }
}
