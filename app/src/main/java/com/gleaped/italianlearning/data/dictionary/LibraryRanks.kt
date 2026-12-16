package com.gleaped.italianlearning.data.dictionary

import com.gleaped.italianlearning.data.content.ContentRepository
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Frequency ranks for every word in the reading and listening libraries, looked up once in the
 * dictionary in the background and kept for the life of the app. Used to treat common words as
 * known when working out how much of a text a learner can follow. [ranks] is empty until the
 * lookup is done, so screens show lesson-based figures first and sharpen them when it arrives.
 */
class LibraryRanks(
    private val scope: CoroutineScope,
    private val content: ContentRepository,
    private val dictionary: DictionaryRepository,
) {
    private val _ranks = MutableStateFlow<Map<String, Int>>(emptyMap())
    val ranks: StateFlow<Map<String, Int>> = _ranks.asStateFlow()
    @Volatile private var started = false

    fun ensureLoaded() {
        if (started) return
        started = true
        scope.launch {
            val loaded = content.load()
            val words = withContext(Dispatchers.Default) {
                val out = HashSet<String>()
                loaded.units.values.filter { it.level == "LET" || it.level == "ASC" }.forEach { unit ->
                    unit.lessons.forEach { lesson -> out.addAll(TextCoverage.tokens(TextCoverage.passageOf(lesson))) }
                }
                out
            }
            _ranks.value = dictionary.ranks(words)
        }
    }
}
