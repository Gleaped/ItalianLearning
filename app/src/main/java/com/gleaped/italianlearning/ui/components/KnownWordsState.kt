package com.gleaped.italianlearning.ui.components

import com.gleaped.italianlearning.domain.profile.StartLevel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.coverage.KnownWords
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** The words met so far, rebuilt only when a lesson has been finished since last time. */
private object KnownWordsCache {
    var key: Pair<Set<String>, StartLevel>? = null
    var forms: Set<String> = emptySet()
    var rankLimit: Int = 0
}

/**
 * What the learner is taken to know, the same way the coverage meter counts it: words met in
 * lessons plus common words by frequency rank. Null while it is worked out.
 */
@Composable
fun rememberKnownWords(): KnownWords? {
    val container = LocalAppContainer.current
    val ranks by container.libraryRanks.ranks.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.libraryRanks.ensureLoaded() }
    val base by produceState<Pair<Set<String>, Int>?>(null) {
        val completed = container.learning.completedLessonIds.first()
        val start = container.settings.current().startLevel
        value = withContext(Dispatchers.Default) {
            if (KnownWordsCache.key != completed to start) {
                val content = container.content.load()
                KnownWordsCache.forms = TextCoverage.knownWords(content.course, content.units, completed, start)
                KnownWordsCache.rankLimit = TextCoverage.rankLimit(content.units, completed, start)
                KnownWordsCache.key = completed to start
            }
            KnownWordsCache.forms to KnownWordsCache.rankLimit
        }
    }
    return base?.let { (forms, limit) -> KnownWords(forms, ranks, limit) }
}
