package com.gleaped.italianlearning.ui.lookup

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.dictionary.DetailParser
import com.gleaped.italianlearning.domain.dictionary.Example
import com.gleaped.italianlearning.domain.dictionary.LemmaDetail
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.ui.components.ItalianText

/** Senses shown before "Show all meanings". */
private const val SENSES_SHOWN = 5

/** Idioms shown before "Show all". */
private const val PHRASES_SHOWN = 6

/** A small heading for one part of an entry, in the same style as "Forme". */
@Composable
internal fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
}

/** Usage labels ("literary", "regional") as quiet chips under the headword. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LabelChips(labels: List<String>) {
    if (labels.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEach { label ->
            SuggestionChip(onClick = {}, enabled = false, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
        }
    }
}

/** Every English sense, numbered, with its labels and Wiktionary's short examples. */
@Composable
internal fun SensesSection(lemma: LemmaRow, detail: LemmaDetail) {
    val senses = detail.senses
    if (senses.isEmpty()) return
    var all by remember(lemma.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Significati")
        val shown = if (all) senses else senses.take(SENSES_SHOWN)
        shown.forEachIndexed { i, s ->
            Row {
                Text(
                    "${i + 1}.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(28.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val tags = listOfNotNull(DetailParser.posTag(s.pos, lemma.pos)) + s.labels
                    if (tags.isNotEmpty()) {
                        Text(
                            tags.joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Text(s.gloss, style = MaterialTheme.typography.bodyLarge)
                    s.examples.forEach { ExampleLine(it, small = true) }
                }
            }
        }
        if (senses.size > SENSES_SHOWN) {
            TextButton(onClick = { all = !all }) {
                Text(if (all) "Show fewer meanings" else "Show all ${senses.size} meanings")
            }
        }
    }
}

/** An Italian sentence (long-press works on its words) with its translation underneath. */
@Composable
internal fun ExampleLine(example: Example, small: Boolean = false) {
    Column {
        ItalianText(
            example.italian,
            style = if (small) {
                MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)
            } else {
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            },
        )
        example.english?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Example sentences from Tatoeba (the first one is already shown in the entry's header). */
@Composable
internal fun ExamplesSection(lemma: LemmaRow, detail: LemmaDetail) {
    val rest = detail.examples.filter { it.italian != lemma.exampleIt }
    if (rest.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Esempi")
        rest.forEach { ExampleLine(it) }
    }
}

/** Synonyms and antonyms as chips; tapping one opens its entry. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RelatedWordsSection(title: String, words: List<String>, onOpenWord: (String) -> Unit) {
    if (words.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            words.forEach { w ->
                AssistChip(onClick = { onOpenWord(w) }, label = { Text(w, maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
        }
    }
}

/** Idioms and set phrases that contain this word ("lupo" → "in bocca al lupo"). */
@Composable
internal fun PhrasesSection(phrases: List<LemmaRow>, onOpenEntry: (Long) -> Unit) {
    if (phrases.isEmpty()) return
    var all by remember(phrases) { mutableStateOf(false) }
    Column {
        SectionTitle("Espressioni")
        val shown = if (all) phrases else phrases.take(PHRASES_SHOWN)
        shown.forEach { p ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenEntry(p.id) }
                    .padding(vertical = 8.dp),
            ) {
                Text(p.lemma, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                p.glosses.firstOrNull()?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (phrases.size > PHRASES_SHOWN) {
            TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${phrases.size}") }
        }
    }
}

/** Where the word comes from, collapsed to two lines until tapped. */
@Composable
internal fun EtymologySection(etymology: String?) {
    if (etymology.isNullOrBlank()) return
    var open by remember(etymology) { mutableStateOf(false) }
    Column(Modifier.clickable { open = !open }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle("Etimologia")
        Text(
            etymology,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (open) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A pronominal verb without its own chart ("abbacinarsi") points at its base verb, whose chart
 * applies with the pronoun in front (mi abbacino, ti abbacini…).
 */
@Composable
internal fun BaseVerbLink(lemma: LemmaRow, onOpenWord: (String) -> Unit) {
    val base = lemma.baseVerb ?: return
    if (lemma.pos != "verb") return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle("Coniugazione")
        if (lemma.formsJson.contains("\"rows\"")) {
            Text(
                "Pronominal form of $base.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Conjugated like $base, with the pronoun in front (mi, ti, si, ci, vi, si).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = { onOpenWord(base) }) { Text("Open $base") }
    }
}
