package com.gleaped.italianlearning.data.life

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.life.Bivio
import com.gleaped.italianlearning.domain.life.BivioBook
import com.gleaped.italianlearning.domain.life.BivioReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The stories with choices, where the reader is in each and the endings found (bivi.json, in backups). */
class BivioRepository(context: Context) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, FILE)
    private val mutex = Mutex()
    private var loaded = false
    private var book: BivioBook? = null
    private val _readings = MutableStateFlow<List<BivioReading>?>(null)

    /** Null until [load] has run. */
    val readings: StateFlow<List<BivioReading>?> = _readings.asStateFlow()

    suspend fun book(): BivioBook = book ?: withContext(Dispatchers.IO) {
        runCatching { Bivio.parse(app.assets.open("life/bivi.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }
            .getOrDefault(BivioBook(emptyList()))
    }.also { book = it }

    suspend fun load() = mutex.withLock { ensureLoaded() }

    /** Keeps where the reader is. The story goes on even when the phone has no space left to remember it. */
    suspend fun put(reading: BivioReading) = mutex.withLock {
        ensureLoaded()
        val next = _readings.value.orEmpty().filter { it.story != reading.story } + reading
        _readings.value = next
        withContext(Dispatchers.IO) { SideFile.write(file, Bivio.encode(next)) }
        Unit
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        _readings.value = withContext(Dispatchers.IO) { Bivio.decode(SideFile.read(file)) }
        loaded = true
    }

    companion object {
        const val FILE = "bivi.json"
    }
}
