package com.gleaped.italianlearning.ui.progress

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import com.gleaped.italianlearning.domain.profile.StartLevel
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.gleaped.italianlearning.ui.components.ProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.progress.VocabProfile
import com.gleaped.italianlearning.domain.progress.VocabSize
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.words.ActiveWords
import java.time.LocalDate

private sealed interface VocabLoad {
    data object Loading : VocabLoad
    data object NoDictionary : VocabLoad
    data class Ready(val profile: VocabProfile) : VocabLoad
}

/** The profile is worked out once per run of the app, and again when more lessons are finished. */
private object VocabCache {
    var key: Int = -1
    var profile: VocabProfile? = null
}

/**
 * "Il tuo vocabolario": how many of the commonest Italian words, thousand by thousand, the
 * learner has met in the course, against rough sizes for each CEFR level.
 */
@Composable
fun VocabSection() {
    val container = LocalAppContainer.current
    val load by produceState<VocabLoad>(VocabLoad.Loading) {
        val completed = container.learning.completedLessonIds.first()
        val secureFronts = container.learning.secureWordFronts(VocabSize.SECURE_DAYS)
        val start = container.settings.current().startLevel
        val key = (completed.size * 31 + secureFronts.size) * 31 + start.index
        VocabCache.profile?.takeIf { VocabCache.key == key }?.let {
            value = VocabLoad.Ready(it)
            return@produceState
        }
        // Every sentence of the finished lessons is read for this: not on the main thread.
        val profile = withContext(Dispatchers.Default) {
            val content = container.content.load()
            val forms = TextCoverage.knownWords(content.course, content.units, completed, start)
            val ranks = container.dictionary.ranks(forms)
            if (ranks.isEmpty()) return@withContext null
            // A deck word counts by its main word: the longest one, so "il cane" is ranked as "cane".
            val secureNorms = secureFronts.mapNotNull { front -> TextCoverage.tokens(SpeakableText.forCard(front)).maxByOrNull { it.length } }
            val secureRanks = container.dictionary.ranks(secureNorms).values
            VocabSize.profile(ranks.values, secureRanks)
        }
        if (profile == null) {
            value = VocabLoad.NoDictionary
            return@produceState
        }
        VocabCache.key = key
        VocabCache.profile = profile
        value = VocabLoad.Ready(profile)
    }

    // Whoever starts higher up is credited with the levels below, and the line says so.
    val fromStart by produceState(true) { value = container.settings.current().startLevel == StartLevel.A1 }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Il tuo vocabolario", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        when (val l = load) {
            VocabLoad.Loading -> Text("Counting…", style = MaterialTheme.typography.bodyMedium)
            VocabLoad.NoDictionary -> Text(
                "This needs the dictionary's frequency list, which isn't installed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is VocabLoad.Ready -> {
                val p = l.profile
                val level = VocabSize.levelFor(p.estimate)
                val next = VocabSize.nextMark(p.estimate)
                Text(
                    "About ${"%,d".format(p.estimate)} of the ${"%,d".format(VocabSize.BAND * VocabSize.BANDS)} commonest words" +
                        (if (fromStart) " met in the course" else ", counting the levels below yours") +
                        (level?.let { ", around the usual size for $it" } ?: "") + ".",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (p.secure > 0) {
                    Text(
                        "${"%,d".format(p.secure)} of them are deck words you've kept for three weeks or more: those are safely yours.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                WordsInUse()
                var open by rememberSaveable { mutableStateOf(false) }
                TextButton(onClick = { open = !open }, contentPadding = PaddingValues(0.dp)) { Text(if (open) "Meno" else "Nel dettaglio") }
                if (open) p.bands.forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${b.from / 1000 + 1}k",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(36.dp),
                        )
                        ProgressBar(progress = { b.met / b.size.toFloat() }, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                        Text("${b.percent}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(40.dp))
                    }
                }
                if (open) Text(
                    (next?.let { "Next marker: about ${"%,d".format(it.second)} words for ${it.first}. " } ?: "") +
                        "The first thousands matter most: they are most of every text. Level sizes are a rough guide from vocabulary-size studies, not an exam rule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** How many words come out in the learner's own Italian, and which ones came out for the first time this week. */
@Composable
private fun WordsInUse() {
    val container = LocalAppContainer.current
    val uses by container.words.uses.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.words.load() }
    if (uses.isEmpty()) return
    val fresh = remember(uses) { ActiveWords.fresh(uses, LocalDate.now().toEpochDay()) }
    val own = remember(uses) { uses.values.count { it.days >= ActiveWords.OWNED_DAYS } }
    Text(
        (if (uses.size == 1) "1 word has" else "${"%,d".format(uses.size)} words have") + " come out in your own speech and writing" +
            (if (own > 0) ", ${"%,d".format(own)} of them on three days or more" else "") + ".",
        style = MaterialTheme.typography.bodyLarge,
    )
    if (fresh.isNotEmpty()) {
        Text(
            "New in the last seven days: ${fresh.take(FRESH_SHOWN).joinToString(", ")}" + (if (fresh.size > FRESH_SHOWN) " and ${fresh.size - FRESH_SHOWN} more" else "") + ".",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private const val FRESH_SHOWN = 8
