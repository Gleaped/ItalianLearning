package com.gleaped.italianlearning.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.practice.WrittenItaly
import com.gleaped.italianlearning.domain.practice.WrittenLook
import com.gleaped.italianlearning.domain.practice.WrittenPiece
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.VerdictLine
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.lesson.OptionButton
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SignsPhase { SETUP, READING, SUMMARY }

/**
 * "Cartelli e bollette": a sign, a ticket or a letter as it looks, and two things to find in it. Then the words that
 * only such texts use, explained. A piece with a mistake in it comes back another day.
 */
@Composable
fun SignsScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val level = rememberLearnerLevel()
    val memory = remember { DrillMemoryRepository.get(context) }
    val states by memory.all.collectAsState()
    val today = remember { LocalDate.now().toEpochDay() }
    var all by remember { mutableStateOf<List<WrittenPiece>>(emptyList()) }
    var phase by remember { mutableStateOf(SignsPhase.SETUP) }
    var pieces by remember { mutableStateOf<List<WrittenPiece>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var question by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<String?>(null) }
    var slips by remember { mutableIntStateOf(0) }
    var missed by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        memory.load()
        all = withContext(Dispatchers.IO) {
            runCatching {
                WrittenItaly.parse(context.assets.open("practice/scritte.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }
    CountAnswers(answered)

    fun start() {
        pieces = WrittenItaly.round(all, level ?: "A2", DrillMemory.of(MemoryDrill.SIGNS, states), today)
        index = 0
        question = 0
        picked = null
        slips = 0
        missed = 0
        answered = 0
        phase = SignsPhase.READING
    }

    fun next(piece: WrittenPiece) {
        picked = null
        if (question + 1 < piece.questions.size) {
            question++
            return
        }
        val clean = slips == 0
        if (!clean) missed++
        scope.launch { memory.record(MemoryDrill.SIGNS, piece.id, clean, today) }
        slips = 0
        question = 0
        if (index + 1 < pieces.size) index++ else phase = SignsPhase.SUMMARY
    }

    DrillScaffold("Cartelli e bollette", onBack = onBack) { padding ->
        Column(
            // Every new piece begins at its top.
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(if (phase == SignsPhase.READING) remember(index) { androidx.compose.foundation.ScrollState(0) } else rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                SignsPhase.SETUP -> {
                    Text("L'Italia che si legge per strada", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Signs, tickets, bills, washing labels, a letter from the bank. They use words no conversation does, and they matter. " +
                            "Find what you need in each; there is no need to understand it all.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DrillMemoryNote(MemoryDrill.SIGNS, all.size)
                    CheckButton(enabled = all.isNotEmpty() && level != null, onClick = { start() }, label = "Inizia")
                }

                SignsPhase.READING -> {
                    val piece = pieces[index]
                    val asked = piece.questions[question]
                    val answer = picked
                    val options = remember(piece, question) { asked.options() }
                    ProgressBar(progress = { index.toFloat() / pieces.size }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${index + 1} of ${pieces.size}  ·  ${piece.place}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AsItLooks(piece)
                    if (index == 0 && question == 0 && answer == null) LookupHint()
                    Text(asked.ask, style = MaterialTheme.typography.titleMedium)
                    options.forEach { option ->
                        OptionButton(option, selected = option == answer, answered = answer != null, isCorrect = option == asked.right) {
                            if (picked == null) {
                                picked = option
                                answered++
                                if (option != asked.right) slips++
                            }
                        }
                    }
                    if (answer != null) {
                        val right = answer == asked.right
                        VerdictLine(if (right) "Giusto!" else "Era: ${asked.right}", good = right)
                        if (question == piece.questions.lastIndex) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    piece.words.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                }
                            }
                        }
                        CheckButton(enabled = true, onClick = { next(piece) }, label = "Continua")
                    }
                }

                SignsPhase.SUMMARY -> {
                    Text("Round finished", style = MaterialTheme.typography.titleLarge)
                    Text("${pieces.size - missed} of ${pieces.size} understood without a slip.", style = MaterialTheme.typography.bodyLarge)
                    DrillMemorySummary(missed)
                    Text("Met one out there that you can't read? Photograph it in Che c'è scritto?", style = MaterialTheme.typography.bodyMedium)
                    RoundEnd(
                        onAgain = { start() },
                        changeLabel = "Read how it works",
                        onChange = { phase = SignsPhase.SETUP },
                        onFinished = onFinished,
                        finishLabel = finishLabel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

/** The text on something like the thing it stands on. */
@Composable
private fun AsItLooks(piece: WrittenPiece) {
    val scheme = MaterialTheme.colorScheme
    val (paper, ink) = when (piece.look) {
        WrittenLook.SIGN -> scheme.primary to scheme.onPrimary
        WrittenLook.SCREEN -> scheme.inverseSurface to scheme.inverseOnSurface
        WrittenLook.LABEL -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        WrittenLook.PAPER, WrittenLook.TICKET -> scheme.surfaceContainerHighest to scheme.onSurface
    }
    // Tickets and boards are set in columns, which only letters of one width keep.
    val columns = piece.look == WrittenLook.TICKET || "   " in piece.text
    Card(colors = CardDefaults.cardColors(containerColor = paper, contentColor = ink), modifier = Modifier.fillMaxWidth()) {
        LookupText(
            piece.text,
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            style = when {
                columns -> MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                piece.look == WrittenLook.SIGN -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.bodyLarge
            },
            color = ink,
            fontWeight = if (piece.look == WrittenLook.SIGN) FontWeight.SemiBold else null,
            textAlign = if (piece.look == WrittenLook.SIGN) TextAlign.Center else null,
        )
    }
}
