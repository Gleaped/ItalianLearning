package com.gleaped.italianlearning.data.progress

import android.content.Context
import com.gleaped.italianlearning.domain.progress.CTestHistory
import com.gleaped.italianlearning.domain.progress.CTestScore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** C-test scores over time, kept in ctest.txt in private storage (and in backups). */
class CTestRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private val _scores = MutableStateFlow<List<CTestScore>?>(null)
    val scores: StateFlow<List<CTestScore>?> = _scores

    suspend fun load(): List<CTestScore> = mutex.withLock { loadLocked() }

    suspend fun record(score: CTestScore) = mutex.withLock {
        val all = CTestHistory.add(loadLocked(), score)
        _scores.value = all
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, "$FILE.tmp")
                tmp.writeText(CTestHistory.serialize(all))
                if (!tmp.renameTo(file)) {
                    file.writeText(CTestHistory.serialize(all))
                    tmp.delete()
                }
            }
        }
    }

    private suspend fun loadLocked(): List<CTestScore> = _scores.value ?: withContext(Dispatchers.IO) {
        CTestHistory.parse(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())
    }.also { _scores.value = it }

    companion object {
        const val FILE = "ctest.txt"
        @Volatile private var instance: CTestRepository? = null
        fun get(context: Context): CTestRepository =
            instance ?: synchronized(this) { instance ?: CTestRepository(context).also { instance = it } }
    }
}
