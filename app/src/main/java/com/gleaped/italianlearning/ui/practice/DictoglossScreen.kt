package com.gleaped.italianlearning.ui.practice

import com.gleaped.italianlearning.ui.components.ChoiceChip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.RectangleShape
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.components.rememberPracticeLevel
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.data.writing.Drafts
import com.gleaped.italianlearning.domain.practice.Dictogloss
import com.gleaped.italianlearning.domain.practice.GlossResult
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.lesson.AnswerField
import com.gleaped.italianlearning.ui.components.LookupText
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import java.time.LocalDate

/**
 * Ricostruisci (dictogloss): hear a short text twice without seeing it, write it back, then
 * compare. Words that did not come back are shown in bold and underlined in the original.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DictoglossScreen(
    onBack: () -> Unit,
    /** Set when the screen is a step of the day's session: it then ends with a button to the next step. */
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "Next",
) {
    val container = LocalAppContainer.current
    val tts = container.tts
    DisposableEffect(Unit) { onDispose { tts.stop() } }
    val units by produceState<Collection<CourseUnit>?>(null, container) { value = container.content.load().units.values }
    val today = LocalDate.now().toEpochDay()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val level = picked ?: rememberPracticeLevel(Dictogloss.LEVELS)
    var shift by rememberSaveable { mutableIntStateOf(0) }
    val texts = remember(units, level) { units?.let { Dictogloss.texts(it, level) } }
    val text = texts?.let { Dictogloss.pick(it, today, shift) }

    // Kept as it is typed, so a back swipe or a call never costs the text; it then goes on from the writing.
    val context = LocalContext.current
    val drafts = remember { Drafts(context) }
    val draftKey = text?.let { "gloss:${it.id}" }
    var attempt by remember(text) { mutableStateOf(drafts.read(draftKey)) }
    var plays by remember(text) { mutableIntStateOf(if (attempt.isBlank()) 0 else Dictogloss.PLAYS) }
    var result by remember(text) { mutableStateOf<GlossResult?>(null) }

    fun play() {
        val t = text ?: return
        tts.speakSequence(t.sentences, second = null, partOf = t.source)
    }

    DrillScaffold("Ricostruisci", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (texts == null) {
                CircularProgressIndicator()
                return@Column
            }
            if (result == null && plays == 0) {
                Text(
                    "Listen to a short text twice, without the words in front of you. Then write it back as fully as you can: " +
                        "rebuilding it shows exactly which small words and endings slipped past your ear.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dictogloss.LEVELS.forEach { l -> ChoiceChip(selected = level == l, onClick = { picked = l; shift = 0 }, label = { Text(l) }) }
                }
            }
            if (text == null) {
                Text("No texts at this level yet.", style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            Text(text.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            val r = result
            if (r == null) {
                Text(
                    when (plays) {
                        0 -> "First listening: just follow the story."
                        1 -> "Second listening: catch the details, the little words and the endings."
                        else -> "Now write it back. Your own words are fine where you can't remember the exact ones."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (plays < Dictogloss.PLAYS) {
                    CheckButton(enabled = true, onClick = { plays++; play() }, label = if (plays == 0) "Listen" else "Listen again")
                    if (plays == 0) TextButton(onClick = { shift++ }, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) { Text("Another text") }
                } else {
                    AnswerField(
                        value = attempt,
                        onValueChange = {
                            attempt = it
                            drafts.keep(draftKey, it)
                        },
                        enabled = true,
                        onDone = {},
                        label = "The text, as you remember it",
                        singleLine = false,
                        minLines = 5,
                    )
                    CheckButton(
                        enabled = attempt.isNotBlank(),
                        onClick = {
                            tts.stop()
                            val scored = Dictogloss.score(attempt, text)
                            result = scored
                            drafts.keep(draftKey, "")
                            container.appScope.launch { container.learning.recordExtraPractice(scored.keyCaught.coerceAtLeast(1)) }
                        },
                        label = "Compare",
                    )
                }
            } else {
                Text("${r.percent}% of the key words came back (${r.keyCaught} of ${r.keyTotal})", style = MaterialTheme.typography.titleMedium)
                Text(
                    "The original, with what didn't come back in bold and underlined:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedCard(Modifier.fillMaxWidth()) {
                    // Long-press a word to look it up or keep it in the deck with this sentence.
                    val missed = SpanStyle(fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
                    LookupText(
                        buildAnnotatedString {
                            r.words.forEachIndexed { i, w ->
                                if (i > 0) append(" ")
                                if (w.heard) append(w.text) else withStyle(missed) { append(w.text) }
                            }
                        },
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Text(
                    "Long-press a word to look it up or save it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("You wrote:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(attempt, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { play() }, modifier = Modifier.fillMaxWidth()) { Text("Listen with the text") }
                if (onFinished != null) {
                    OutlinedButton(onClick = { shift++ }, modifier = Modifier.fillMaxWidth()) { Text("Another text") }
                    CheckButton(enabled = true, onClick = onFinished, label = finishLabel)
                } else {
                    CheckButton(enabled = true, onClick = { shift++ }, label = "Another text")
                }
            }
        }
    }
}
