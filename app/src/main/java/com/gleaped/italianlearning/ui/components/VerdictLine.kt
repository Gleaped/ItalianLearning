package com.gleaped.italianlearning.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

/** How an answer went, in a word or two. Read out by a screen reader as soon as it appears. */
@Composable
fun VerdictLine(text: String, good: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = if (good) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
