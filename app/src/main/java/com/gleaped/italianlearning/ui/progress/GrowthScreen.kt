package com.gleaped.italianlearning.ui.progress

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.writing.Growth
import com.gleaped.italianlearning.domain.writing.Snapshot
import com.gleaped.italianlearning.domain.writing.Structure
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Connectors worth trying next, roughly in the order a learner meets them. */
private val TRY_NEXT = listOf(
    "infatti", "comunque", "siccome", "inoltre", "perciò", "tuttavia", "nonostante", "sebbene", "purché",
    "affinché", "a meno che", "eppure", "anzi", "dal momento che", "pertanto", "ciononostante", "per quanto",
)

/**
 * "Il tuo italiano cresce": what the learner's own texts (writing exercises and the Diario) show
 * about how their Italian is growing: longer sentences, more varied words, more connectors and
 * more structures, with the first time each one appeared.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowthScreen(onBack: () -> Unit, onOpenDiary: () -> Unit) {
    val container = LocalAppContainer.current
    val entries by container.writing.entries.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.writing.load() }
    val report = remember(entries) { Growth.report(entries) }
    val dateFormat = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN) }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Il tuo italiano cresce") },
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "What your own texts show: how long your sentences are, how varied your words, which connectors and " +
                    "structures you use, how often the checker flags a common slip, and when each one first appeared. Structures are found by their forms, so " +
                    "the counts are close rather than exact.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (report.totalTexts == 0) {
                Text("Nothing written yet.", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Write a few sentences in the Diario or finish a writing exercise, and this page starts to fill in.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onOpenDiary, modifier = Modifier.fillMaxWidth()) { Text("Open the Diario") }
                return@Column
            }

            Text(
                "${report.totalTexts} text${if (report.totalTexts == 1) "" else "s"} · ${report.totalWords} words in Italian",
                style = MaterialTheme.typography.titleMedium,
            )

            val c = report.comparison
            if (c != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your first ${c.early.texts} texts and your last ${c.recent.texts}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        CompareRow("Words per sentence", c.early, c.recent) { "%.1f".format(Locale.ITALIAN, it.wordsPerSentence) to it.wordsPerSentence }
                        CompareRow("Word variety", c.early, c.recent) { "${(it.variety * 100).roundToInt()}%" to it.variety }
                        CompareRow("Connectors per 100 words", c.early, c.recent) { "%.1f".format(Locale.ITALIAN, it.connectorsPer100) to it.connectorsPer100 }
                        CompareRow("Structures used", c.early, c.recent) { "${it.structures}" to it.structures.toDouble() }
                        CompareRow("Common slips per 100 words", c.early, c.recent, lowerIsBetter = true) {
                            "%.1f".format(Locale.ITALIAN, it.slipsPer100) to it.slipsPer100
                        }
                    }
                }
            } else {
                Text(
                    "After ${Growth.COMPARE * 2} texts, your first ones and your latest ones are compared here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text("Structures", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Structure.entries.forEach { st ->
                val used = st in report.structuresUsed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (used) "✓" else "○",
                        color = if (used) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.width(28.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(st.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (used) st.example else "Not yet. Try it: ${st.example}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Text("Connectors", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            if (report.connectorsUsed.isEmpty()) {
                Text("None yet. Perché, poi and quindi are a good start.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    "${report.connectorsUsed.size} so far: " + report.connectorsUsed.sorted().joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val next = TRY_NEXT.filter { it !in report.connectorsUsed }.take(3)
            if (next.isNotEmpty()) {
                Text(
                    "Try in your next text: " + next.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (report.months.size > 1) {
                Text("Month by month", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                val longest = report.months.maxOf { it.wordsPerSentence }.coerceAtLeast(1.0)
                report.months.forEach { m ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${m.month.month.getDisplayName(TextStyle.SHORT, Locale.ITALIAN)} ${m.month.year} · ${m.texts} text${if (m.texts == 1) "" else "s"} · " +
                                "%.1f words a sentence · %d connectors · %d structures".format(Locale.ITALIAN, m.wordsPerSentence, m.connectors, m.structures),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        ProgressBar(progress = { (m.wordsPerSentence / longest).toFloat() }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            if (report.firsts.isNotEmpty()) {
                Text("Firsts", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                report.firsts.take(15).forEach { f ->
                    Column {
                        Text(
                            "${f.what} · ${dateFormat.format(Instant.ofEpochMilli(f.atMillis).atZone(ZoneId.systemDefault()))}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(f.prompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Button(onClick = onOpenDiary, modifier = Modifier.fillMaxWidth()) { Text("Write today's Diario") }
        }
    }
}

/** One measure, early against recent, with an arrow when it grew. */
@Composable
private fun CompareRow(
    label: String,
    early: Snapshot,
    recent: Snapshot,
    lowerIsBetter: Boolean = false,
    value: (Snapshot) -> Pair<String, Double>,
) {
    val (a, av0) = value(early)
    val (b, bv0) = value(recent)
    // Compared so that "bigger" always means "better".
    val av = if (lowerIsBetter) -av0 else av0
    val bv = if (lowerIsBetter) -bv0 else bv0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            "$a → $b" + if (bv > av) (if (lowerIsBetter) " ↓" else " ↑") else "",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bv > av) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bv > av) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
