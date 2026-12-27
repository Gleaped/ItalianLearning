package com.gleaped.italianlearning.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.srs.MemoryCurve
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.ProgressBar
import java.time.LocalDate

private data class MemoryView(
    val words: Int,
    /** Probably known now, in a month and in three, when nothing is reviewed until then. */
    val ahead: List<Pair<String, Int>>,
    val percent: Int?,
    val seen: Int,
    val longPercent: Int?,
    val target: Int,
    /** 1.0 when the scheduler keeps to the usual pace. */
    val pace: Double,
)

/** Fewer words than this in Ripasso are no memory to speak of yet. */
private const val WORDS_NEEDED = 30
private const val LATELY_DAYS = 90
private const val PACE_SHOWN = 0.05

/** "La tua memoria": how much of what was learnt is still there, and what the reviews do for it. */
@Composable
fun MemorySection() {
    val container = LocalAppContainer.current
    val view by produceState<MemoryView?>(null) {
        val today = LocalDate.now().toEpochDay()
        val settings = container.settings.current()
        val words = container.learning.wordStates()
        if (words.size < WORDS_NEEDED) return@produceState
        val log = container.memory.load()
        val lately = log.recalls.filter { today - it.day < LATELY_DAYS }
        value = MemoryView(
            words = words.size,
            ahead = listOf("Oggi" to 0, "Tra un mese" to 30, "Tra tre mesi" to 90).map { (label, days) -> label to MemoryCurve.knownIn(words, today, days) },
            percent = MemoryCurve.percent(lately),
            seen = lately.size,
            longPercent = MemoryCurve.percent(log.recalls.filter { it.elapsed >= MemoryCurve.LONG_DAYS }, MemoryCurve.ENOUGH / 2),
            target = settings.desiredRetentionPercent,
            pace = if (settings.adaptPace) log.pace else MemoryCurve.USUAL,
        )
    }
    val v = view ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("La tua memoria", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            "You probably remember about ${v.ahead.first().second} of the ${v.words} words you have met in Ripasso. " +
                "The lines below show what would be left without any more practice: that is what a few minutes a day keep for you.",
            style = MaterialTheme.typography.bodyLarge,
        )
        v.ahead.forEach { (label, known) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(88.dp))
                ProgressBar(progress = { known / v.words.toFloat() }, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                Text("$known", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(40.dp))
            }
        }
        v.percent?.let {
            Text(
                "When a card came back, you still knew it $it times out of 100 (your aim is ${v.target}), over the last ${v.seen} cards." +
                    (v.longPercent?.let { long -> " After a month or more: $long out of 100." } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        when {
            v.pace > 1 + PACE_SHOWN -> "Words stay with you longer than usual, so Ripasso now waits longer before asking: fewer cards for the same result."
            v.pace < 1 - PACE_SHOWN -> "Ripasso now asks a little sooner than usual, because that is what your memory needs to keep the words."
            else -> null
        }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
