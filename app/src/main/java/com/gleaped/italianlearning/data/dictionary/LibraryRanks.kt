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
import java.io.File

/**
 * Frequency ranks for every word in the reading and listening libraries, looked up once in the
 * dictionary in the background and kept for the life of the app. Used to treat common words as
 * known when working out how much of a text a learner can follow. The answer is kept in a small file
 * until the next update of the app, so from the second start on it is there with the first screen
 * and the plan does not change under the learner's eyes. Before that [ranks] is empty until the
 * lookup is done, and screens show lesson-based figures first.
 */
class LibraryRanks(
    private val scope: CoroutineScope,
    private val content: ContentRepository,
    private val dictionary: DictionaryRepository,
    private val kept: File,
    /** Changes with every update of the app. */
    private val stamp: () -> String,
) {
    private val _ranks = MutableStateFlow<Map<String, Int>>(emptyMap())
    val ranks: StateFlow<Map<String, Int>> = _ranks.asStateFlow()
    @Volatile private var started = false

    /** Takes over what an earlier start worked out, if it still holds. Quick: call it before the first screen. */
    suspend fun loadKept() {
        if (_ranks.value.isNotEmpty()) return
        val lines = withContext(Dispatchers.IO) { runCatching { kept.readLines() }.getOrDefault(emptyList()) }
        if (lines.firstOrNull() != stamp()) return
        val known = HashMap<String, Int>(lines.size * 2)
        for (line in lines.drop(1)) {
            val space = line.indexOf(' ')
            val rank = if (space > 0) line.substring(space + 1).toIntOrNull() else null
            if (rank != null) known[line.substring(0, space)] = rank
        }
        if (known.isEmpty()) return
        started = true
        _ranks.value = known
    }

    fun ensureLoaded() {
        if (started) return
        started = true
        scope.launch {
            val loaded = content.load()
            val words = withContext(Dispatchers.Default) {
                val out = HashSet<String>()
                loaded.units.values.filter { it.level == "LET" || it.level == "ASC" }.forEach { unit ->
                    unit.lessons.forEach { lesson -> out.addAll(lesson.passageWords) }
                }
                out
            }
            val found = dictionary.ranks(words)
            _ranks.value = found
            if (found.isNotEmpty()) withContext(Dispatchers.IO) {
                runCatching { kept.writeText(found.entries.joinToString("\n", prefix = stamp() + "\n") { "${it.key} ${it.value}" }) }
            }
        }
    }
}
