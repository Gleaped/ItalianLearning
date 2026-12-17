package com.gleaped.italianlearning.data.practice

import android.content.Context
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.ItemMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * What the Palestra remembers about each drill item (see [DrillMemory]), kept in drills.txt in
 * private storage. One instance for the process, so the hub, Today and a round agree.
 */
class DrillMemoryRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private var loaded = false
    private val _all = MutableStateFlow<Map<String, ItemMemory>>(emptyMap())

    /** Every remembered item, keyed "drill:id"; empty until [load] has run. */
    val all: StateFlow<Map<String, ItemMemory>> = _all.asStateFlow()

    suspend fun load(): Map<String, ItemMemory> = mutex.withLock { ensureLoaded() }

    suspend fun states(drill: MemoryDrill): Map<String, ItemMemory> = DrillMemory.of(drill, load())

    suspend fun record(drill: MemoryDrill, id: String, right: Boolean, today: Long): ItemMemory = mutex.withLock {
        val current = ensureLoaded()
        val key = DrillMemory.key(drill, id)
        val next = DrillMemory.answer(current[key], right, today)
        val updated = current + (key to next)
        _all.value = updated
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(DrillMemory.serialize(updated))
                if (!tmp.renameTo(file)) {
                    file.writeText(DrillMemory.serialize(updated))
                    tmp.delete()
                }
            }
        }
        next
    }

    private suspend fun ensureLoaded(): Map<String, ItemMemory> {
        if (!loaded) {
            _all.value = withContext(Dispatchers.IO) {
                DrillMemory.deserialize(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())
            }
            loaded = true
        }
        return _all.value
    }

    companion object {
        const val FILE = "drills.txt"
        @Volatile private var instance: DrillMemoryRepository? = null
        fun get(context: Context): DrillMemoryRepository =
            instance ?: synchronized(this) { instance ?: DrillMemoryRepository(context).also { instance = it } }
    }
}
