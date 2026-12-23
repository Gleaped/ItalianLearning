package com.gleaped.italianlearning.ui.lesson

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True on a paper done against the clock: no slower or faster playback, no reading aloud and no
 * dictionary, as on the day. How often a recording is played is left to the learner.
 */
internal val LocalExamConditions = staticCompositionLocalOf { false }
