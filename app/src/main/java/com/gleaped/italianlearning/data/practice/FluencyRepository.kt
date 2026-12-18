package com.gleaped.italianlearning.data.practice

import android.content.Context
import com.gleaped.italianlearning.domain.practice.Fluency
import com.gleaped.italianlearning.domain.practice.FluencySession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Finished Scioltezza sessions (numbers only, no audio), kept in fluency.txt and in backups. */
class FluencyRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private var cache: List<FluencySession>? = null

    suspend fun sessions(): List<FluencySession> = mutex.withLock { load() }

    suspend fun add(session: FluencySession) = mutex.withLock {
        val all = (load() + session).takeLast(LIMIT)
        cache = all
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, "$FILE.tmp")
                tmp.writeText(Fluency.serialize(all))
                if (!tmp.renameTo(file)) {
                    file.writeText(Fluency.serialize(all))
                    tmp.delete()
                }
            }
        }
    }

    private suspend fun load(): List<FluencySession> = cache ?: withContext(Dispatchers.IO) {
        Fluency.parse(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())
    }.also { cache = it }

    companion object {
        const val FILE = "fluency.txt"
        private const val LIMIT = 500
        @Volatile private var instance: FluencyRepository? = null
        fun get(context: Context): FluencyRepository =
            instance ?: synchronized(this) { instance ?: FluencyRepository(context).also { instance = it } }
    }
}
