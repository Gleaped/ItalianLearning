package com.gleaped.italianlearning.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.practice.EarTest
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.SmallWords
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.practice.EarHistory
import java.time.LocalDate

/** "Il tuo orecchio": the monthly tests, and how far up Dal vivo and Parole piccole the ear has come. Nothing until one of them was begun. */
@Composable
fun EarSection(onOpen: () -> Unit) {
    val settings = LocalAppContainer.current.settings
    val tests by settings.earTests.collectAsStateWithLifecycle(emptyList())
    val live by settings.liveLadder.collectAsStateWithLifecycle(LiveLadder())
    val small by settings.smallLadder.collectAsStateWithLifecycle(LiveLadder())
    val start = LiveLadder()
    if (tests.isEmpty() && live == start && small == start) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Il tuo orecchio", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        if (tests.isNotEmpty()) {
            Text("Words you catch when real people speak:", style = MaterialTheme.typography.bodyLarge)
            EarHistory(tests)
        }
        if (live != start) {
            val stage = LiveListening.stage(live.stage)
            Text("Dal vivo: step ${stage.number} of ${LiveListening.STAGES.size}, ${stage.english.replaceFirstChar { it.lowercase() }}", style = MaterialTheme.typography.bodyLarge)
        }
        if (small != start) {
            Text("Parole piccole: speed ${small.stage.coerceIn(1, SmallWords.SPEEDS.size)} of ${SmallWords.SPEEDS.size}", style = MaterialTheme.typography.bodyLarge)
        }
        if (EarTest.nextDay(tests, LocalDate.now().toEpochDay()) == null) {
            OutlinedButton(onClick = onOpen) { Text(if (tests.isEmpty()) "Try the Prova d'orecchio" else "Take this month's Prova d'orecchio") }
        }
    }
}
