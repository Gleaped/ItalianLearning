package com.gleaped.italianlearning.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.practice.DayWord
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.lesson.CheckButton
import kotlinx.coroutines.launch
import java.time.LocalDate

/** "Le parole di oggi": the day's words once more, from the English, in about a minute. Changes no review date. */
@Composable
fun EveningWordsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    var words by remember { mutableStateOf<List<DayWord>?>(null) }
    var left by remember { mutableStateOf<List<DayWord>>(emptyList()) }
    /** Words not known the first time: each is asked once more at the end. */
    var again by remember { mutableStateOf<Set<DayWord>>(emptySet()) }
    var open by remember { mutableStateOf(false) }
    var known by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val found = container.learning.wordsOfToday()
        left = found
        words = found
    }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    CountAnswers(known + again.size)

    fun answer(word: DayWord, knew: Boolean) {
        open = false
        left = left.drop(1)
        if (word !in again) {
            if (knew) known++ else { again = again + word; left = left + word }
        }
        if (left.isEmpty()) container.appScope.launch { container.settings.setEveningWordsDay(LocalDate.now().toEpochDay()) }
    }

    DrillScaffold("Le parole di oggi", onBack = onBack) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val all = words
            val word = left.firstOrNull()
            when {
                all == null -> Unit

                all.isEmpty() -> {
                    Text("No new words today", style = MaterialTheme.typography.titleLarge)
                    Text("The words you meet in Ripasso today will be here in the evening.", style = MaterialTheme.typography.bodyLarge)
                    CheckButton(enabled = true, onClick = onBack, label = "Done")
                }

                word != null -> {
                    ProgressBar(progress = { 1f - left.size / (all.size + again.size).toFloat() }, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (word in again) "Once more" else "Say it in Italian, aloud if you can",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(word.back, style = MaterialTheme.typography.headlineSmall)
                    if (!open) {
                        CheckButton(
                            enabled = true,
                            onClick = {
                                open = true
                                container.tts.speak(SpeakableText.forCard(word.front))
                            },
                            label = "Show answer",
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LookupText(word.front, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                            SpeakerButton(SpeakableText.forCard(word.front))
                        }
                        word.example?.let { LookupText(it, style = MaterialTheme.typography.bodyLarge) }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { answer(word, knew = false) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Non ancora") }
                            OutlinedButton(onClick = { answer(word, knew = true) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("La sapevo") }
                        }
                    }
                }

                else -> {
                    Text("Buonanotte, parole", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "You knew $known of ${all.size} straight away. Sleep does its part now, and Ripasso brings them back when it's time.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    all.forEach { LookupText(it.front, style = MaterialTheme.typography.titleMedium) }
                    CheckButton(enabled = true, onClick = onBack, label = "A domani")
                }
            }
        }
    }
}
