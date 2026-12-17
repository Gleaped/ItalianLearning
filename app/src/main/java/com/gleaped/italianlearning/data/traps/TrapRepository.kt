package com.gleaped.italianlearning.data.traps

import android.content.Context
import com.gleaped.italianlearning.domain.practice.Trap
import com.gleaped.italianlearning.domain.practice.TrapState
import com.gleaped.italianlearning.domain.practice.Traps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The trap bank (assets/traps/traps.json) and how well each trap is known, kept in traps.txt in
 * private storage. One instance for the process, so a round and the setup screen agree.
 */
class TrapRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "traps.txt")
    private val mutex = Mutex()
    private var bank: List<Trap>? = null
    private var states: Map<String, TrapState>? = null

    suspend fun bank(): List<Trap> = mutex.withLock { loadBank() }

    suspend fun states(): Map<String, TrapState> = mutex.withLock { loadStates() }

    suspend fun record(id: String, avoided: Boolean, today: Long): TrapState = mutex.withLock {
        val current = loadStates()
        val next = Traps.answer(current[id], avoided, today)
        val all = current + (id to next)
        states = all
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(Traps.serialize(all))
                if (!tmp.renameTo(file)) {
                    file.writeText(Traps.serialize(all))
                    tmp.delete()
                }
            }
        }
        next
    }

    private suspend fun loadBank(): List<Trap> = bank ?: withContext(Dispatchers.IO) {
        runCatching { Traps.parse(appContext.assets.open(PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }) }
            .getOrDefault(emptyList())
    }.also { bank = it }

    private suspend fun loadStates(): Map<String, TrapState> = states ?: withContext(Dispatchers.IO) {
        Traps.deserialize(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())
    }.also { states = it }

    companion object {
        private const val PATH = "traps/traps.json"
        @Volatile private var instance: TrapRepository? = null
        fun get(context: Context): TrapRepository =
            instance ?: synchronized(this) { instance ?: TrapRepository(context).also { instance = it } }
    }
}
