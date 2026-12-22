package com.gleaped.italianlearning.data.progress

import android.content.Context
import com.gleaped.italianlearning.domain.progress.MockMarks
import com.gleaped.italianlearning.domain.progress.MockResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The marks of simulated papers, kept in mocks.txt in private storage (and in backups). */
class MockRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private val _results = MutableStateFlow<List<MockResult>?>(null)
    val results: StateFlow<List<MockResult>?> = _results

    suspend fun load(): List<MockResult> = mutex.withLock { loadLocked() }

    suspend fun record(marks: List<MockResult>) = mutex.withLock {
        val all = MockMarks.add(loadLocked(), marks)
        _results.value = all
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, "$FILE.tmp")
                tmp.writeText(MockMarks.serialize(all))
                if (!tmp.renameTo(file)) {
                    file.writeText(MockMarks.serialize(all))
                    tmp.delete()
                }
            }
        }
    }

    private suspend fun loadLocked(): List<MockResult> = _results.value ?: withContext(Dispatchers.IO) {
        MockMarks.parse(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())
    }.also { _results.value = it }

    companion object {
        const val FILE = "mocks.txt"
        @Volatile private var instance: MockRepository? = null
        fun get(context: Context): MockRepository =
            instance ?: synchronized(this) { instance ?: MockRepository(context).also { instance = it } }
    }
}
