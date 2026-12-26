package com.gleaped.italianlearning.data.life

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.life.Gap
import com.gleaped.italianlearning.domain.life.Gaps
import com.gleaped.italianlearning.domain.life.SentenceBank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.ref.SoftReference
import java.util.zip.GZIPInputStream

/** What the learner could not say (gaps.json, in backups) and the sentences to find it in. */
class GapRepository(context: Context) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, FILE)
    private val mutex = Mutex()
    private val bankMutex = Mutex()
    private var loaded = false

    /** About 15 MB while it is used; Android may take it back when memory runs short. */
    private var bank = SoftReference<SentenceBank>(null)
    private val _gaps = MutableStateFlow<List<Gap>>(emptyList())

    /** Empty until [load] has run. */
    val gaps: StateFlow<List<Gap>> = _gaps.asStateFlow()

    /** Null when the sentences cannot be read. */
    suspend fun bank(): SentenceBank? = bankMutex.withLock {
        bank.get() ?: withContext(Dispatchers.Default) {
            runCatching {
                val text = app.assets.open("life/sentences.bin").use { raw -> GZIPInputStream(raw, 64 * 1024).readBytes().toString(Charsets.UTF_8) }
                SentenceBank(text)
            }.getOrNull()
        }?.also { bank = SoftReference(it) }
    }

    suspend fun load() = mutex.withLock { ensureLoaded() }

    /** Keeps [gap]; returns it as it is stored, or null when it could not be. */
    suspend fun put(gap: Gap): Gap? = mutex.withLock {
        ensureLoaded()
        val next = Gaps.put(_gaps.value, gap)
        if (store(next)) next.first() else null
    }

    suspend fun remove(id: Long): Boolean = mutex.withLock {
        ensureLoaded()
        store(_gaps.value.filter { it.id != id })
    }

    private suspend fun store(next: List<Gap>): Boolean {
        val stored = withContext(Dispatchers.IO) { SideFile.write(file, Gaps.encode(next)) }
        if (stored) _gaps.value = next
        return stored
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        _gaps.value = withContext(Dispatchers.IO) { Gaps.decode(SideFile.read(file)) }
        loaded = true
    }

    companion object {
        const val FILE = "gaps.json"
    }
}
