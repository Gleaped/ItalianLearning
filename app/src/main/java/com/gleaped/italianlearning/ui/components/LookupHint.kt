package com.gleaped.italianlearning.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier

/** The levels at which every other word may be new. */
val BEGINNER_LEVELS = setOf("A1", "A2")

/** Says that any Italian word can be looked up in place. It goes away for good once the learner has looked one up. */
@Composable
fun LookupHint(modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val known by produceState(true, container) { container.settings.recentLookups.collect { value = it.isNotEmpty() } }
    if (known) return
    Text(
        "Didn't get a word? Hold your finger on it to see what it means.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
