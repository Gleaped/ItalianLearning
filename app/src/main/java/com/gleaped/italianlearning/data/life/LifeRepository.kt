package com.gleaped.italianlearning.data.life

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.life.Life
import com.gleaped.italianlearning.domain.life.LifeBook
import com.gleaped.italianlearning.domain.life.LifeLog
import com.gleaped.italianlearning.domain.life.Lived
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The moments of "La tua vita in italiano" and the ones that really happened (life.json, in backups). */
class LifeRepository(context: Context) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, FILE)
    private val mutex = Mutex()
    private var loaded = false
    private var book: LifeBook? = null
    private val _lived = MutableStateFlow<List<Lived>>(emptyList())

    /** Empty until [load] has run. */
    val lived: StateFlow<List<Lived>> = _lived.asStateFlow()

    suspend fun book(): LifeBook = book ?: withContext(Dispatchers.IO) {
        runCatching { Life.parse(app.assets.open("life/moments.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }
            .getOrDefault(LifeBook(emptyList()))
    }.also { book = it }

    suspend fun load() = mutex.withLock { ensureLoaded() }

    suspend fun add(entry: Lived): Boolean = change { LifeLog.add(it, entry) }

    suspend fun remove(id: String): Boolean = change { LifeLog.remove(it, id) }

    private suspend fun change(edit: (List<Lived>) -> List<Lived>): Boolean = mutex.withLock {
        ensureLoaded()
        val next = edit(_lived.value)
        val stored = withContext(Dispatchers.IO) { SideFile.write(file, LifeLog.encode(next)) }
        if (stored) _lived.value = next
        stored
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        _lived.value = withContext(Dispatchers.IO) { LifeLog.decode(SideFile.read(file)) }
        loaded = true
    }

    companion object {
        const val FILE = "life.json"
    }
}
