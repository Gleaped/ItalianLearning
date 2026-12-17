package com.gleaped.italianlearning.ui.practice

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import java.time.LocalDate

/** Where the learner stands on one drill's items: how many learned, how many due again today. */
@Composable
fun DrillMemoryNote(drill: MemoryDrill, total: Int) {
    val repo = DrillMemoryRepository.get(LocalContext.current)
    val all by repo.all.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now().toEpochDay() }
    val states = DrillMemory.of(drill, all)
    if (states.isEmpty() || total == 0) {
        Text(
            "The app remembers every answer: the ones you miss come back tomorrow, the ones you know at longer and longer gaps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val learned = DrillMemory.learned(states)
    val due = DrillMemory.dueCount(states, today)
    Text(
        "$learned of $total learned · ${states.size} met" + if (due > 0) " · $due due again today, they come first" else "",
        style = MaterialTheme.typography.bodySmall,
        color = if (due > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Under a round's score: what happens to the answers now. */
@Composable
fun DrillMemorySummary(missed: Int) {
    Text(
        when (missed) {
            0 -> "All of them return in a few days, then less and less often, until they stick."
            1 -> "The one you missed comes back tomorrow; the rest return in a few days, then less and less often."
            else -> "The $missed you missed come back tomorrow; the rest return in a few days, then less and less often."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
