package com.gleaped.italianlearning.ui.practice

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.practice.Followed
import com.gleaped.italianlearning.domain.practice.RealItalian
import com.gleaped.italianlearning.domain.practice.RealLog
import com.gleaped.italianlearning.domain.practice.RealOpen
import com.gleaped.italianlearning.domain.practice.RealSession
import com.gleaped.italianlearning.domain.practice.RealSource
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LocalWordLookup
import com.gleaped.italianlearning.ui.components.WordLookupRequest
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * "Italiano vero": podcasts, radio and series that suit the learner now, and a word afterwards on how much was
 * understood, which counts the hours and chooses the next ones.
 */
@Composable
fun RealScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val level = rememberLearnerLevel()
    val log by container.settings.realLog.collectAsStateWithLifecycle(RealLog())
    val open by container.settings.realOpen.collectAsStateWithLifecycle(null)
    var all by remember { mutableStateOf<List<RealSource>>(emptyList()) }
    var everything by rememberSaveable { mutableStateOf(false) }
    var advice by rememberSaveable { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val today = remember { LocalDate.now().toEpochDay() }

    LaunchedEffect(Unit) {
        all = withContext(Dispatchers.IO) {
            runCatching {
                RealItalian.parse(context.assets.open("practice/vero.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }

    fun go(source: RealSource) {
        problem = null
        advice = null
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.address)))
            scope.launch { container.settings.setRealOpen(RealOpen(source.id, System.currentTimeMillis())) }
        } catch (_: ActivityNotFoundException) {
            problem = "No app on this phone can open it. Look for “${source.title}” in your podcast or video app."
        }
    }

    DrillScaffold("Italiano vero", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val waiting = open
            if (waiting != null) {
                Debrief(
                    title = all.firstOrNull { it.id == waiting.source }?.title ?: "Un ascolto tuo",
                    guess = remember(waiting) { if (waiting.source == RealItalian.OTHER) 20 else RealItalian.guess(waiting, System.currentTimeMillis()) },
                    onSaved = { minutes, followed ->
                        advice = RealItalian.advice(followed)
                        scope.launch {
                            container.settings.addReal(RealSession(today, waiting.source, minutes, followed))
                            container.learning.recordExtraPractice(1)
                        }
                    },
                    onNever = { scope.launch { container.settings.setRealOpen(null) } },
                )
                return@Column
            }
            Text("Fuori di qui", style = MaterialTheme.typography.titleLarge)
            Text(
                "Italian made for Italians, as near to your level as it gets. Choose one, listen, then come back and say how it went. " +
                    "Following the main idea is enough.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (log.minutes > 0) {
                Text(
                    "${RealItalian.hours(log.minutes)} in all, ${RealItalian.hours(log.week(today))} this week",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            advice?.let { Card(Modifier.fillMaxWidth()) { Text(it, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge) } }
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            val now = level
            if (all.isEmpty() || now == null) return@Column
            val suggested = remember(all, now, log) { RealItalian.suggest(all, now, log) }
            Text("Per te, adesso", style = MaterialTheme.typography.titleMedium)
            suggested.forEach { SourceCard(it, startOpen = it == suggested.first(), onGo = { go(it) }) }
            OutlinedButton(
                onClick = { scope.launch { container.settings.setRealOpen(RealOpen(RealItalian.OTHER, System.currentTimeMillis())) } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("I listened to something else") }
            TextButton(onClick = { everything = !everything }) { Text(if (everything) "Show less" else "See all ${all.size}") }
            if (everything) {
                RealItalian.LEVELS.forEach { l ->
                    Text(l, style = MaterialTheme.typography.titleMedium)
                    all.filter { it.level == l }.forEach { SourceCard(it, startOpen = false, onGo = { go(it) }) }
                }
            }
            Text(
                "These are other people's sites and apps: some have paid parts, and a series may be missing in your country.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SourceCard(source: RealSource, startOpen: Boolean, onGo: () -> Unit) {
    var opened by rememberSaveable(source.id, startOpen) { mutableStateOf(startOpen) }
    OutlinedCard(onClick = { opened = !opened }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(source.title, style = MaterialTheme.typography.titleMedium)
            Text("${source.kind.italian} · ${source.level}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(source.about, style = MaterialTheme.typography.bodyMedium)
            if (opened) {
                Text("What you will hear", style = MaterialTheme.typography.titleSmall)
                Text(source.ear, style = MaterialTheme.typography.bodyMedium)
                Text("How to use it", style = MaterialTheme.typography.titleSmall)
                Text(source.how, style = MaterialTheme.typography.bodyMedium)
                // In the card, not at the foot of the screen: several cards can be open at once.
                Button(onClick = onGo, modifier = Modifier.fillMaxWidth()) { Text(if (source.link.isBlank()) "Cerca dove vederla" else "Apri") }
            }
        }
    }
}

/** After the listening: how long, how much of it, and a word that was caught by ear. */
@Composable
private fun Debrief(title: String, guess: Int, onSaved: (Int, Followed) -> Unit, onNever: () -> Unit) {
    val lookup = LocalWordLookup.current
    var minutes by rememberSaveable { mutableIntStateOf(guess) }
    var followed by rememberSaveable { mutableStateOf<Followed?>(null) }
    var word by rememberSaveable { mutableStateOf("") }
    Text("Com'è andata?", style = MaterialTheme.typography.titleLarge)
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text("How long did you listen?", style = MaterialTheme.typography.bodyMedium)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { minutes = (minutes - 5).coerceAtLeast(5) }, enabled = minutes > 5) { Text("Less") }
        Text("$minutes min", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { minutes = (minutes + 5).coerceAtMost(180) }, enabled = minutes < 180) { Text("More") }
    }
    Text("How much did you follow?", style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Followed.entries.forEach { f -> ChoiceChip(selected = followed == f, onClick = { followed = f }, label = { Text(f.english) }) }
    }
    if (lookup != null) {
        OutlinedTextField(
            value = word,
            onValueChange = { word = it.take(40) },
            label = { Text("A word you heard and don't know") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (word.isNotBlank()) TextButton(onClick = { lookup(WordLookupRequest(word.trim())) }) { Text("Look it up") }
    }
    CheckButton(enabled = followed != null, onClick = { followed?.let { onSaved(minutes, it) } }, label = "Fatto")
    TextButton(onClick = onNever) { Text("I didn't listen after all") }
}
