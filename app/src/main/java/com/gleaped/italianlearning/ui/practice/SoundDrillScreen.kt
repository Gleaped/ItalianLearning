package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.ProgressBar
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.practice.SoundContrast
import com.gleaped.italianlearning.domain.practice.SoundDrill
import com.gleaped.italianlearning.domain.practice.SoundTrial
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * "Orecchio": hear a word, pick which of two near-identical words it was. Six voices, many words,
 * instant feedback: the high-variability training that teaches the ear new sounds.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundDrillScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the guided session: it starts at once and ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tts = container.tts
    val contrasts by produceState<List<SoundContrast>>(emptyList(), context) {
        value = withContext(Dispatchers.IO) {
            runCatching { SoundDrill.parse(context.assets.open("sounds/pairs.json").bufferedReader().use { it.readText() }) }
                .getOrDefault(emptyList())
        }
    }
    val scores by container.settings.soundScores.collectAsStateWithLifecycle(emptyMap())
    val seconds by container.settings.soundSeconds.collectAsStateWithLifecycle(0L)

    var trials by remember { mutableStateOf<List<SoundTrial>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var picked by remember { mutableIntStateOf(-1) }
    var right by remember { mutableIntStateOf(0) }
    var started by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }

    fun play(word: String, talker: Int) {
        if (!tts.speakTalker(word, talker)) tts.speak(word, second = talker % 2 == 1)
    }

    fun start(focus: String?) {
        trials = SoundDrill.round(contrasts, scores, Random(System.nanoTime()), focus)
        index = 0
        picked = -1
        right = 0
        finished = false
        started = SystemClock.elapsedRealtime()
    }

    LaunchedEffect(contrasts) {
        if (onFinished != null && contrasts.isNotEmpty() && trials.isEmpty()) start(null)
    }

    CountAnswers(if (picked >= 0) index + 1 else index)

    /** The time listened, up to the last answer given. */
    fun countTime() {
        val done = if (picked >= 0) index + 1 else index
        val spent = ((SystemClock.elapsedRealtime() - started) / 1000).coerceIn(0, 30L * done)
        if (done > 0) container.appScope.launch { container.settings.addSoundSeconds(spent) }
    }

    fun endRound() {
        finished = true
        countTime()
    }
    // A round left halfway trained the ear too.
    DisposableEffect(Unit) { onDispose { if (trials.isNotEmpty() && !finished) countTime() } }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text("Orecchio") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val trial = trials.getOrNull(index)
            when {
                trials.isEmpty() || finished -> {
                    if (finished) {
                        Text("Fatto! $right of ${trials.size} right.", style = MaterialTheme.typography.headlineSmall)
                    }
                    if (finished && onFinished != null) {
                        Button(onClick = onFinished, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(finishLabel) }
                    }
                    val minutes = (seconds / 60).toInt()
                    Text(
                        "Hear a word and pick which of two it was. Six different voices and many words teach the ear faster than one voice. " +
                            "Studies saw gains build over a few hundred minutes, so little and often works best.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("$minutes of ${SoundDrill.GOAL_MINUTES} minutes trained", style = MaterialTheme.typography.labelLarge)
                    ProgressBar(
                        progress = { (minutes.toFloat() / SoundDrill.GOAL_MINUTES).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { start(null) },
                        enabled = contrasts.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(if (finished) "Another round" else "Start: ${SoundDrill.ROUND} sounds, about 3 min") }
                    Text("Or train one sound", style = MaterialTheme.typography.titleMedium)
                    contrasts.forEach { c ->
                        val s = scores[c.id]
                        Card(onClick = { start(c.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.title, style = MaterialTheme.typography.titleMedium)
                                    Text(c.pairs.take(3).joinToString(" · ") { it.joinToString(" / ") }, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(s?.percent?.let { "$it%" } ?: "new", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                trial != null -> {
                    LaunchedEffect(index, trials) { play(trial.word, trial.talker) }
                    val contrast = contrasts.firstOrNull { it.id == trial.contrastId }
                    Text("${index + 1} of ${trials.size} · ${contrast?.title.orEmpty()}", style = MaterialTheme.typography.labelLarge)
                    ProgressBar(progress = { index.toFloat() / trials.size }, modifier = Modifier.fillMaxWidth())
                    FilledTonalButton(onClick = { play(trial.word, trial.talker) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Ascolta di nuovo")
                    }
                    Text("Which one did you hear?", style = MaterialTheme.typography.titleMedium)
                    trial.options.forEachIndexed { i, word ->
                        val answered = picked >= 0
                        val colors = when {
                            !answered -> ButtonDefaults.outlinedButtonColors()
                            i == trial.answer -> ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            i == picked -> ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                            else -> ButtonDefaults.outlinedButtonColors()
                        }
                        OutlinedButton(
                            onClick = {
                                if (picked >= 0) return@OutlinedButton
                                picked = i
                                val ok = i == trial.answer
                                if (ok) right++
                                scope.launch { container.settings.recordSound(trial.contrastId, ok) }
                            },
                            colors = colors,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        ) { Text(word, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }
                    }
                    if (picked >= 0) {
                        val ok = picked == trial.answer
                        Text(
                            if (ok) "Giusto: “${trial.word}”" else "It was “${trial.word}”. Listen to both.",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        contrast?.note?.takeIf { !ok && it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            trial.options.forEach { word ->
                                TextButton(onClick = { play(word, trial.talker) }) { Text("▶ $word") }
                            }
                        }
                        Button(
                            onClick = {
                                if (index + 1 >= trials.size) endRound() else { index++; picked = -1 }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(if (index + 1 >= trials.size) "Finish" else "Next") }
                    }
                }
            }
        }
    }
}
