package com.gleaped.italianlearning.ui.practice

import kotlinx.coroutines.launch
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.PrimaryActionBar
import com.gleaped.italianlearning.ui.lesson.PrimaryActionHost
import com.gleaped.italianlearning.ui.lesson.PrimaryActionState

/** The frame of a drill, the same as a lesson's: the main button stays at the bottom, above the keyboard, and never jumps. */
@Composable
fun DrillScaffold(title: String, onBack: () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    val main = remember { PrimaryActionState() }
    PrimaryActionHost(main) {
        Scaffold(
            modifier = Modifier.imePadding(),
            topBar = {
                ItalianoTopBar(
                    title = { Text(title) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                )
            },
            bottomBar = { PrimaryActionBar(main) },
            content = content,
        )
    }
}

/** Counts each answer of a round as it is given, so a round left halfway still belongs to the day's practice. [answered] starts at 0 again with a new round. */
@Composable
fun CountAnswers(answered: Int) {
    val container = LocalAppContainer.current
    LaunchedEffect(answered) {
        // Outlives the screen: the last answer counts too when the learner goes on at once.
        if (answered > 0) container.appScope.launch { container.learning.recordExtraPractice(1) }
    }
}

/** The ways on from a finished round. In the day's session the next step comes first, otherwise another round does. */
@Composable
fun RoundEnd(
    onAgain: () -> Unit,
    changeLabel: String,
    onChange: () -> Unit,
    onFinished: (() -> Unit)?,
    finishLabel: String,
    onBack: () -> Unit,
) {
    if (onFinished != null) {
        OutlinedButton(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
        CheckButton(enabled = true, onClick = onFinished, label = finishLabel)
    } else {
        OutlinedButton(onClick = onChange, modifier = Modifier.fillMaxWidth()) { Text(changeLabel) }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        CheckButton(enabled = true, onClick = onAgain, label = "Another round")
    }
}
