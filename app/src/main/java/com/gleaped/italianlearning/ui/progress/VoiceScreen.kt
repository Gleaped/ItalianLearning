package com.gleaped.italianlearning.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import kotlinx.coroutines.launch

/** "La tua voce nel tempo" as a step of the day's session, once a month: the question again, then the two takes to compare. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceScreen(onBack: () -> Unit, onFinished: (() -> Unit)? = null, finishLabel: String = "") {
    val container = LocalAppContainer.current
    var recorded by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("La tua voce") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VoiceTimelineSection(
                asStep = true,
                onRecorded = {
                    recorded = true
                    GuidedSessionHolder.touch()
                    container.appScope.launch { container.learning.recordExtraPractice(1) }
                },
            )
            // Until there is a recording, the way on is the strip's Skip.
            if (recorded && onFinished != null) {
                Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) { Text(finishLabel) }
            }
        }
    }
}
