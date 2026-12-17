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
import androidx.compose.material3.ElevatedCard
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
 * "Palestra": every extra drill in one place, grouped by the skill it trains, so Today stays
 * short. Each drill is a self-contained round of a few minutes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeHubScreen(
    onBack: () -> Unit,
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
    /** Starts a chain of the drills with items due again. */
    onRevisitAll: (List<SessionStep>) -> Unit = {},
) {
    val revisit = rememberDrillRevisits()
    val groups = listOf(
        DrillGroup(
            "Orecchio e voce", "Catching Italian at speed, and saying it",
            listOf(
                Drill("Orecchio", "Hear a word, pick which of two it was: pala or palla?", "3 min", onEars),
                Drill("Numeri al volo", "Prices, times, dates and phone numbers said fast; type the digits", "3 min", onNumbers),
                Drill("Radio", "The recordings of lessons you've finished, back to back. Just listen", "10 min", onRadio),
                Drill("In cammino", "Hands-free: hear the English, say the Italian aloud", "5 min", onWalk),
            ),
        ),
        DrillGroup(
            "Grammatica", "The forms and little words, until they're automatic",
            listOf(
                Drill("Coniuga", "Ten verb forms in the tenses you choose", "3 min", onVerbs),
                Drill("Pronomi", "Rewrite with pronouns: from lo to gliel'ha data and dammelo", "3 min", onPronouns),
                Drill("Preposizioni", "A Milano, in Spagna, dal medico, finire di", "3 min", onPrepositions, DailyDrill.PREPOSITIONS),
                Drill("Connettivi", "Sebbene, purché, anzi, eppure: the words that hold an argument together", "3 min", onConnectors, DailyDrill.CONNECTORS),
            ),
        ),
        DrillGroup(
            "Da inglese a italiano", "Where English leads you astray, and the formal you English doesn't have",
            listOf(
                Drill("Trappole", "False friends and English-shaped sentences, met on purpose", "3 min", onTraps, DailyDrill.TRAPS),
                Drill("Dare del Lei", "Tu into Lei and back: come sta?, si sieda!, La ringrazio", "3 min", onFormal, DailyDrill.FORMAL),
            ),
        ),
        DrillGroup(
            "Lessico", "Words as Italians put them together",
            listOf(
                Drill("Collocazioni", "Fare una passeggiata, dare un'occhiata, prendere una decisione, avere fretta", "3 min", onCollocations, DailyDrill.COLLOCATIONS),
            ),
        ),
        DrillGroup(
            "Scrivere", "Your own Italian, about your own life",
            listOf(
                Drill("Diario", "Today's question, in three sentences, with the offline check", "5 min", onDiary),
            ),
        ),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Palestra") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                "Short drills for one skill at a time. Today's plan comes first; these are for when you want more.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(group.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(group.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    group.drills.forEach { drill ->
                        ElevatedCard(onClick = drill.onOpen, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(drill.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(drill.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val due = drill.daily?.let { revisit[it] } ?: 0
                                    if (due > 0) {
                                        Text("$due to revisit today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(drill.minutes, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
