package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.domain.practice.GuidedSession
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.DailyDrill
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedCard
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import com.gleaped.italianlearning.domain.practice.DailyMix
import com.gleaped.italianlearning.domain.practice.SpeakingMix
import com.gleaped.italianlearning.domain.practice.WeakSpots
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.home.OverviewViewModel
import java.time.LocalDate

/** One drill in the Palestra. */
data class Drill(
    val title: String,
    val detail: String,
    val minutes: String,
    val onOpen: () -> Unit,
    /** The drill as Today knows it, when it remembers its items; its due count is shown. */
    val daily: DailyDrill? = null,
)

/** A group of drills for one skill. */
data class DrillGroup(val title: String, val subtitle: String, val drills: List<Drill>)

/**
 * The Pratica tab: everything beyond today's session, grouped by what it is for. Speaking and the
 * rounds built from your own mistakes come first; the single-skill drills (the "Palestra") follow.
 * Each group is one card of short rows, so the screen scans as a list rather than a wall of cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeHubScreen(
    onBack: (() -> Unit)?,
    onEars: () -> Unit,
    onNumbers: () -> Unit,
    onRadio: () -> Unit,
    onWalk: () -> Unit,
    onVerbs: () -> Unit,
    onPronouns: () -> Unit,
    onPrepositions: () -> Unit,
    onConnectors: () -> Unit = {},
    onCollocations: () -> Unit = {},
    onTraps: () -> Unit,
    onDiary: () -> Unit,
    onFormal: () -> Unit = {},
    onFluency: () -> Unit = {},
    onDictogloss: () -> Unit = {},
    onConversation: () -> Unit = {},
    onOralExam: () -> Unit = {},
    onOral: () -> Unit = {},
    onSpeak: () -> Unit = {},
    onWeak: () -> Unit = {},
    onErrors: () -> Unit = {},
    onMix: () -> Unit = {},
    onProbe: () -> Unit = {},
    onOpenLesson: (unitId: String, lessonId: String) -> Unit = { _, _ -> },
    onPapers: () -> Unit = {},
    /** Starts a chain of the drills with items due again. */
    onRevisitAll: (List<SessionStep>) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: OverviewViewModel = viewModel(factory = OverviewViewModel.factory(container))
    val overview by vm.overview.collectAsStateWithLifecycle()
    val o = overview
    val errorLog by container.settings.errorLog.collectAsStateWithLifecycle(emptyList())
    val topError = ErrorLog.profile(errorLog, LocalDate.now().toEpochDay()).firstOrNull()
    val revisit = rememberDrillRevisits()

    val speaking = buildList {
        add(Drill("Conversazione", "Talk with a partner who answers what you say", "5 min", onConversation))
        if (o != null && o.speakAvailable) {
            add(
                Drill(
                    "Parla",
                    if (o.speakDoneToday) "Done today. Tap to say a few more" else "${SpeakingMix.SIZE} things from your lessons to say aloud",
                    "${SpeakingMix.SIZE} min",
                    onSpeak,
                ),
            )
        }
        add(Drill("Scioltezza", "One story told three times, faster each time", "5 min", onFluency))
        add(Drill("Esame orale", "The CELI 3 oral, rehearsed with an examiner", "15 min", onOralExam))
        add(Drill("Prova orale", "Record an exam task, listen back and score yourself", "5 min", onOral))
    }
    val strengthen = buildList {
        val weak = o?.weakDue ?: 0
        if (weak > 0) {
            val round = minOf(weak, WeakSpots.SESSION_SIZE)
            add(Drill("Punti deboli", if (weak == 1) "1 item you missed, ready for another go" else "$weak items you missed, ready for another go", "${(round + 1) / 2} min", onWeak))
        }
        topError?.let { e ->
            add(Drill("I tuoi errori", "Your commonest slip lately: ${e.kind.italian.lowercase()}", "5 min", onErrors))
        }
        if (o != null && o.mixAvailable) {
            add(
                Drill(
                    "Mix del giorno",
                    if (o.mixDoneToday) "Done today. Tap for another mix" else "Mixed questions from lessons you have finished",
                    "${DailyMix.SIZE / 2} min",
                    onMix,
                ),
            )
        }
        if (o?.probeAvailable == true) {
            add(Drill("Ripasso a distanza", "Questions from weeks ago, to see what has stayed", "5 min", onProbe))
        }
    }
    val readListen = buildList {
        o?.readSuggestion?.let { r -> add(Drill("Leggere: ${r.title}", "About ${r.percent}% of the words are ones you know", "5 min", { onOpenLesson(r.unitId, r.lessonId) })) }
        o?.listenSuggestion?.let { l -> add(Drill("Ascoltare: ${l.title}", "About ${l.percent}% of the words are ones you know", "5 min", { onOpenLesson(l.unitId, l.lessonId) })) }
        add(Drill("Ricostruisci", "Hear a short text twice, then write it back", "5 min", onDictogloss))
        add(Drill("Radio", "Recordings of lessons you've finished, back to back", "10 min", onRadio))
    }
    val groups = listOf(
        DrillGroup("Parlare", "Speaking, from a chat to the exam oral", speaking),
        DrillGroup("Rinforzare", "Rounds built from your own mistakes", strengthen),
        DrillGroup("Leggere e ascoltare", "Texts at about your level", readListen),
        DrillGroup(
            "Orecchio e voce", "Catching Italian at speed, and saying it",
            listOf(
                Drill("Orecchio", "Hear a word, pick which of two it was: pala or palla?", "3 min", onEars),
                Drill("Numeri al volo", "Prices, times, dates and phone numbers said fast", "3 min", onNumbers),
                Drill("In cammino", "Hands-free: hear the English, say the Italian aloud", "5 min", onWalk),
            ),
        ),
        DrillGroup(
            "Grammatica", "The forms and little words, until they're automatic",
            listOf(
                Drill("Coniuga", "Ten verb forms in the tenses you choose", "3 min", onVerbs),
                Drill("Pronomi", "From lo to gliel'ha data and dammelo", "3 min", onPronouns),
                Drill("Preposizioni", "A Milano, in Spagna, dal medico, finire di", "3 min", onPrepositions, DailyDrill.PREPOSITIONS),
                Drill("Connettivi", "Sebbene, purché, anzi, eppure", "3 min", onConnectors, DailyDrill.CONNECTORS),
            ),
        ),
        DrillGroup(
            "Parole e stile", "Where English leads you astray, and words as Italians put them together",
            listOf(
                Drill("Trappole", "False friends and English-shaped sentences", "3 min", onTraps, DailyDrill.TRAPS),
                Drill("Dare del Lei", "Tu into Lei and back: come sta?, si sieda!", "3 min", onFormal, DailyDrill.FORMAL),
                Drill("Collocazioni", "Fare una passeggiata, dare un'occhiata, avere fretta", "3 min", onCollocations, DailyDrill.COLLOCATIONS),
            ),
        ),
        DrillGroup(
            "Scrivere ed esame", "Your own Italian, and real exam papers",
            listOf(
                Drill("Diario", "Today's question, in three sentences", "5 min", onDiary),
                Drill("Prove ufficiali", "Score a past paper you did on paper", "", onPapers),
            ),
        ),
    ).filter { it.drills.isNotEmpty() }

    Scaffold(
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text("Pratica") },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                "Today's session on Oggi comes first. These are for when you want more, a few minutes each.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            val dueTotal = revisit.values.sum()
            val running by GuidedSessionHolder.state.collectAsStateWithLifecycle()
            if (dueTotal > 0) {
                val steps = GuidedSession.revisit(revisit)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (dueTotal == 1) "1 item is due again today" else "$dueTotal items are due again today",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            steps.joinToString(" · ") { it.label } + ". Coming back to them on time is what makes them stick.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        // Not while the day's session is running: starting this would replace it.
                        if (running == null) {
                            Button(onClick = { onRevisitAll(steps) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Ripassa tutto · about ${GuidedSession.minutes(steps)} min")
                            }
                        }
                    }
                }
            }
            groups.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        Text(group.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text(group.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        group.drills.forEachIndexed { i, drill ->
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            DrillRow(drill, due = drill.daily?.let { revisit[it] } ?: 0)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrillRow(drill: Drill, due: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = drill.onOpen)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(drill.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                drill.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (due > 0) {
                Text("$due to revisit today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (drill.minutes.isNotBlank()) {
            Text(
                drill.minutes,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
