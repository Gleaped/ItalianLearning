package com.gleaped.italianlearning.ui.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.reading.OutsideTexts
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LocalWordLookup
import com.gleaped.italianlearning.ui.components.WordLookupRequest
import kotlinx.coroutines.launch

/** The new [words] that open up most of [text]: a tap explains one, and one button puts them all in the deck, each with its sentence. */
@Composable
internal fun WorthWords(words: List<String>, text: String, title: String) {
    val lookup = LocalWordLookup.current
    val container = LocalAppContainer.current
    if (words.isEmpty() || lookup == null) return
    var added by remember(words) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            words.forEach { word ->
                SuggestionChip(onClick = { lookup(WordLookupRequest(word, OutsideTexts.sentenceWith(word, text))) }, label = { Text(word) })
            }
        }
        if (added) {
            Text("In your review deck ✓", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        } else {
            TextButton(
                onClick = {
                    added = true
                    container.appScope.launch {
                        for (word in words) {
                            val entry = container.dictionary.entryFor(word) ?: continue
                            val meaning = entry.plainMeaning?.let(::listOf) ?: entry.glosses
                            container.learning.addDictionaryWord(entry.id, entry.lemma, meaning, OutsideTexts.sentenceWith(word, text) ?: entry.exampleIt)
                        }
                    }
                },
            ) { Text(if (words.size == 1) "Add it to my deck" else "Add all ${words.size} to my deck") }
        }
    }
}

/** After something heard: the few words of [text] still new to the learner, to be kept with one tap. Nothing while they are looked for, or when there are none. */
@Composable
internal fun NewWordsOf(text: String) {
    val worth = rememberReckoning(text)?.worth.orEmpty()
    // A name often stands alone at the start of a line ("Sonia? Scusa l'ora"), where nothing tells it from a word.
    WorthWords(remember(worth) { worth.filter { it in text }.take(HEARD_WORDS) }, text, "New words in it")
}

/** Few enough to be learned from one hearing. */
private const val HEARD_WORDS = 5
