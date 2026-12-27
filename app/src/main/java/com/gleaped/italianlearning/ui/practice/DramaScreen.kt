package com.gleaped.italianlearning.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.LiveListening
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.RadioDrama
import com.gleaped.italianlearning.domain.practice.TableTalk
import com.gleaped.italianlearning.domain.practice.TableTalks
import com.gleaped.italianlearning.speech.LiveStudio
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.lesson.CheckButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** "Radiodramma": the story so far, the next episode, and those already heard. Titles still to come stay hidden. */
@Composable
fun DramaScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: the episode then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val tts = container.tts
    val scope = rememberCoroutineScope()
    val ladder by container.settings.liveLadder.collectAsStateWithLifecycle(LiveLadder())
    val memory = remember { DrillMemoryRepository.get(context) }
    val states by memory.all.collectAsStateWithLifecycle()
    val studio = remember { LiveStudio(context, tts) }
    val today = remember { LocalDate.now().toEpochDay() }
    var all by remember { mutableStateOf<List<TableTalk>>(emptyList()) }
    var open by remember { mutableStateOf<TableTalk?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            studio.clear()
        }
    }
    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) { readEpisodes(context) }
    }
    BackHandler(enabled = open != null) {
        tts.stop()
        open = null
    }

    DrillScaffold(
        "Radiodramma",
        onBack = {
            tts.stop()
            if (open != null) open = null else onBack()
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(remember(open) { ScrollState(0) }).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val episode = open
            if (episode != null) {
                Text("Puntata ${RadioDrama.number(all, episode)} di ${all.size}", style = MaterialTheme.typography.labelLarge)
                Meal(
                    talk = episode,
                    // The story must never be lost in the noise.
                    stage = LiveListening.stage(ladder.stage.coerceAtMost(2)),
                    studio = studio,
                    onAnswered = { right ->
                        scope.launch {
                            memory.record(MemoryDrill.DRAMA, episode.id, right, today)
                            container.settings.addRadioWords(episode.turns.sumOf { it.text.split(' ').size }, today)
                            container.learning.recordExtraPractice(episode.questions.size)
                        }
                    },
                    onDone = {
                        tts.stop()
                        if (onFinished != null) onFinished() else open = null
                    },
                    doneLabel = if (onFinished != null) finishLabel else "Fine della puntata",
                    people = TableTalks.CAST,
                )
                return@Column
            }
            if (all.isEmpty()) return@Column
            val heard = DrillMemory.of(MemoryDrill.DRAMA, states).keys
            val next = RadioDrama.next(all, heard)
            Text(RadioDrama.title(all, next), style = MaterialTheme.typography.titleLarge)
            Text(
                "Two mysteries with the same people, ${all.size} episodes of two minutes, only for the ear. One a day is a good pace, but nobody will stop you. The first story is B1, the second B2, and each episode begins with what happened so far.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (next != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Puntata ${RadioDrama.number(all, next)}: ${next.title}", style = MaterialTheme.typography.titleMedium)
                        Text(next.scene, style = MaterialTheme.typography.bodyMedium)
                        CheckButton(enabled = true, onClick = { open = next }, label = if (heard.isEmpty()) "Comincia" else "Continua la storia")
                    }
                }
            } else {
                Text("The story is over. The episodes also come by in Radio, without questions.", style = MaterialTheme.typography.bodyLarge)
            }
            val past = RadioDrama.open(all, heard)
            if (past.isNotEmpty()) {
                Text("Puntate precedenti", style = MaterialTheme.typography.titleMedium)
                OutlinedCard(Modifier.fillMaxWidth()) {
                    past.forEachIndexed { i, t ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        Text(
                            "${RadioDrama.number(all, t)}. ${t.title}",
                            Modifier.fillMaxWidth().clickable { open = t }.padding(horizontal = 16.dp, vertical = 14.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }
}
