package com.gleaped.italianlearning.ui.components

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/** A turning circle, but only once the wait is long enough to notice: most screens are there before it. */
@Composable
fun Loading(modifier: Modifier = Modifier) {
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(NOTICEABLE_MILLIS)
        waiting = true
    }
    if (waiting) CircularProgressIndicator(modifier)
}

private const val NOTICEABLE_MILLIS = 400L
