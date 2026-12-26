package com.gleaped.italianlearning.data.practice

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.srs.Fsrs
import com.gleaped.italianlearning.domain.srs.MemoryCurve
import com.gleaped.italianlearning.domain.srs.MemoryLog
import com.gleaped.italianlearning.domain.srs.Rating
import com.gleaped.italianlearning.domain.srs.Recall
import com.gleaped.italianlearning.domain.srs.SrsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** What happened each time a card came back (see [MemoryCurve]), kept in memory.txt and in backups. */
class MemoryRepository(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private val _log = MutableStateFlow<MemoryLog?>(null)

    /** What the last rating added, so that taking it back takes away that and nothing else. */
    private var last: Recall? = null

    /** Whether the scheduler follows the learner's own pace (Settings, Studio). */
    private var adapts = true

    /** Null until [load] has run. */
    val log: StateFlow<MemoryLog?> = _log.asStateFlow()

    suspend fun load(): MemoryLog = locked { ensure() }

    /** Hands the scheduler the learner's pace, or the usual one when [adapts] is off. */
    suspend fun follow(adapts: Boolean) = locked {
        this.adapts = adapts
        ensure()
        apply()
    }

    /** Notes how a card in [state], as it was before the answer, was remembered on [day]. */
    suspend fun record(state: SrsState, rating: Rating, day: Long) = locked {
        val recall = MemoryCurve.recall(state, rating, day)
        last = recall
        if (recall != null) save(MemoryCurve.add(ensure(), recall, tune = adapts))
    }

    suspend fun undo() = locked {
        val log = ensure()
        if (last != null && log.recalls.lastOrNull() == last) save(MemoryCurve.undo(log))
        last = null
    }

    /** Away from the screen's thread, so that nobody waits for a busy screen to let go of the lock. */
    private suspend fun <T> locked(block: suspend () -> T): T = withContext(Dispatchers.Default) { mutex.withLock { block() } }

    private suspend fun ensure(): MemoryLog = _log.value ?: withContext(Dispatchers.IO) {
        SideFile.read(file)?.let(MemoryCurve::deserialize) ?: MemoryLog()
    }.also { _log.value = it }

    private suspend fun save(log: MemoryLog) {
        _log.value = log
        apply()
        withContext(Dispatchers.IO) { SideFile.write(file, MemoryCurve.serialize(log)) }
    }

    private fun apply() {
        Fsrs.pace = if (adapts) _log.value?.pace ?: MemoryCurve.USUAL else MemoryCurve.USUAL
    }

    companion object {
        const val FILE = "memory.txt"
    }
}
