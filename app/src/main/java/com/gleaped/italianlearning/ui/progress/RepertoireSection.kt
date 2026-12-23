package com.gleaped.italianlearning.ui.progress

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.phrases.Phrase
import com.gleaped.italianlearning.domain.phrases.Repertoire
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.components.SpeakerButton

/**
 * "Il tuo repertorio": the fluency phrases the learner has actually produced in role-plays and
 * writing, by what they do in talk, with three to try next.
 */
@Composable
fun RepertoireSection(onPractise: () -> Unit) {
    val container = LocalAppContainer.current
    var bank by remember { mutableStateOf<List<Phrase>>(emptyList()) }
    val uses by container.phrases.uses.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        container.phrases.load()
        bank = container.phrases.bank()
    }
    if (bank.isEmpty()) return
    var showAll by remember { mutableStateOf(false) }
    val level = rememberLearnerLevel() ?: "B2"
    val next = remember(bank, uses.size, level) { Repertoire.targets(bank, uses, level) }
    val used = bank.count { it.id in uses }
    val owned = bank.count { (uses[it.id]?.days ?: 0) >= Repertoire.OWNED_DAYS }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Il tuo repertorio", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            if (used == 0) {
                "Fluent speakers lean on ready-made phrases: secondo me, d'altra parte, non so se mi spiego. " +
                    "Use them in role-plays and writing and they are counted here, once a day each."
            } else {
                "$used of ${bank.size} phrases used in your own words, $owned your own (used on ${Repertoire.OWNED_DAYS} or more days)."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Repertoire.tally(bank, uses).forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.kind.italian, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                ProgressBar(
                    progress = { if (t.total == 0) 0f else t.used.toFloat() / t.total },
                    modifier = Modifier.width(96.dp).padding(horizontal = 8.dp),
                )
                Text("${t.used}/${t.total}", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (next.isNotEmpty()) {
            Text("Da provare", style = MaterialTheme.typography.titleSmall)
            next.forEach { PhraseRow(it, uses[it.id]?.days ?: 0) }
            TextButton(onClick = onPractise) { Text("Try them in a role-play") }
        }
        TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Hide the full list" else "See all ${bank.size} phrases") }
        if (showAll) {
            bank.groupBy { it.kind }.forEach { (kind, phrases) ->
                if (kind != null) Text(kind.italian, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                phrases.forEach { PhraseRow(it, uses[it.id]?.days ?: 0) }
            }
        }
    }
}

@Composable
private fun PhraseRow(p: Phrase, days: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                p.it,
                style = MaterialTheme.typography.bodyLarge,
                color = if (days >= Repertoire.OWNED_DAYS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                p.en + " · " + p.level + when {
                    days >= Repertoire.OWNED_DAYS -> " · yours"
                    days > 0 -> " · used on $days ${if (days == 1) "day" else "days"}"
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SpeakerButton(p.it)
    }
}
