package com.gleaped.italianlearning.data.life

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.life.Posta
import com.gleaped.italianlearning.domain.life.PostaBook
import com.gleaped.italianlearning.domain.life.Received
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The letters that have arrived and the learner's answers (posta.json, in backups). */
class PostaRepository(context: Context) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, FILE)
    private val mutex = Mutex()
    private var loaded = false
    private var book: PostaBook? = null
    private val _received = MutableStateFlow<List<Received>?>(null)

    /** Null until the first [collect]. */
    val received: StateFlow<List<Received>?> = _received.asStateFlow()

    suspend fun book(): PostaBook = book ?: withContext(Dispatchers.IO) {
        runCatching { Posta.parse(app.assets.open("life/posta.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }
            .getOrDefault(PostaBook(emptyList()))
    }.also { book = it }

    /** Opens the letterbox: today's letter, if one is due, is in it from now on. */
    suspend fun collect(level: String, today: Long) {
        val book = book()
        mutex.withLock {
            val now = current()
            Posta.arriving(book, now, level, today)?.let { store(now + Received(it.id, today)) }
        }
    }

    suspend fun answer(id: String, reply: String, today: Long): Boolean = mutex.withLock { store(Posta.answered(current(), id, reply, today)) }

    private suspend fun store(next: List<Received>): Boolean {
        val stored = withContext(Dispatchers.IO) { SideFile.write(file, Posta.encode(next)) }
        if (stored) _received.value = next
        return stored
    }

    private suspend fun current(): List<Received> {
        if (!loaded) {
            _received.value = withContext(Dispatchers.IO) { Posta.decode(SideFile.read(file)) }
            loaded = true
        }
        return _received.value.orEmpty()
    }

    companion object {
        const val FILE = "posta.json"
    }
}
