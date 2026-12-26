package com.gleaped.italianlearning.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.phrases.Phrase
import com.gleaped.italianlearning.domain.phrases.Repertoire
import com.gleaped.italianlearning.domain.writing.MissingWord
import com.gleaped.italianlearning.domain.writing.NoteKind
import com.gleaped.italianlearning.domain.writing.WritingFocus
import com.gleaped.italianlearning.domain.writing.WritingReport
import kotlinx.coroutines.launch

/**
 * "Da rivedere": what an offline check of [text] found. It is a list of things to look at, not a mark:
 * the check knows spelling, grammar between neighbouring words and frequent slips, not whether the whole text is right.
 */
@Composable
fun WritingNotes(
    text: String,
    modifier: Modifier = Modifier,
    /** Count the repertoire phrases in [text] as used today and keep its slips in the notebook; off when re-reading an old text. */
    countPhrases: Boolean = true,
) {
    val container = LocalAppContainer.current
    val report by produceState<WritingReport?>(null, text) {
        value = container.dictionary.checkWriting(text).also { if (countPhrases) container.mistakes.addOwn(it.notes) }
    }
    val phrases by produceState(emptyList<Phrase>(), text, countPhrases) {
        value = if (countPhrases) {
            container.words.record(text)
            container.phrases.record(text).found
        } else {
            val bank = container.phrases.bank()
            Repertoire.found(text, bank).mapNotNull { id -> bank.firstOrNull { it.id == id } }
        }
    }
    val missing by produceState(emptyList<MissingWord>(), text) { value = container.dictionary.missingWords(text) }
    val r = report ?: return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Da rivedere", style = MaterialTheme.typography.titleMedium)
        Text(
            "${r.words} words, ${r.sentences} sentences" +
                if (r.connectors.isNotEmpty()) ", linking words: ${r.connectors.take(6).joinToString(", ")}" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (phrases.isNotEmpty()) {
            Text(
                "Phrases from your repertoire: " + phrases.joinToString(", ") { it.it },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (r.notes.isEmpty() && missing.isEmpty()) {
            Text(
                "Nothing stood out. The check finds spelling and frequent slips, not every grammar mistake, so read it through once more.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        missing.forEach { MissingWordRow(it) }
        // A few points at a time: the ones that matter most first, the rest one tap away.
        val focus = remember(r, missing) {
            WritingFocus.focus(r.notes.filterNot { n -> n.kind == NoteKind.SPELLING && missing.any { it.english.equals(n.quote, ignoreCase = true) } })
        }
        var showAll by remember(r) { mutableStateOf(false) }
        val shown = if (showAll) focus.first + focus.rest else focus.first
        shown.forEach { note ->
            val label = when (note.kind) {
                NoteKind.SPELLING -> "Spelling"
                NoteKind.PATTERN -> "Usage"
                NoteKind.REGISTER -> "Register"
                NoteKind.STYLE -> "Style"
            }
            Text(
                buildString {
                    append(label).append(": ")
                    note.quote?.let { append("“").append(it).append("” ") }
                    append(note.message)
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
        if (focus.rest.isNotEmpty() && !showAll) {
            TextButton(onClick = { showAll = true }) {
                Text(if (focus.rest.size == 1) "1 more thing to look at" else "${focus.rest.size} more things to look at")
            }
        }
        if (!r.spellingChecked) {
            Text(
                "The dictionary is not installed, so spelling was not checked.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A word written in English for want of the Italian one: here it is, and one tap keeps it. */
@Composable
private fun MissingWordRow(word: MissingWord) {
    val container = LocalAppContainer.current
    word.italian.forEachIndexed { i, row ->
        val added by remember(row.id) { container.learning.hasDictionaryWord(row.id) }.collectAsStateWithLifecycle(false)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                LookupText(row.lemma, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (i == 0) "The word you were missing: ${word.english}" else "Or this one",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SpeakerButton(row.lemma)
            TextButton(
                onClick = { container.appScope.launch { container.learning.addDictionaryWord(row.id, row.lemma, row.plainMeaning?.let(::listOf) ?: row.glosses, row.core?.example ?: row.exampleIt) } },
                enabled = !added,
            ) { Text(if (added) "In Ripasso" else "Learn it") }
        }
    }
}
