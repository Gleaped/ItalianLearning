package com.gleaped.italianlearning.data.practice

import android.content.Context
import com.gleaped.italianlearning.domain.feedback.MistakeNotebook
import com.gleaped.italianlearning.domain.feedback.NotedMistake
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The error notebook (see [MistakeNotebook]), kept in mistakes.txt and in backups. */
class MistakeRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private var cache: List<NotedMistake>? = null

    suspend fun all(): List<NotedMistake> = mutex.withLock { load() }

    suspend fun add(mistakes: List<NotedMistake>) {
        if (mistakes.isNotEmpty()) change { (it + mistakes).takeLast(MistakeNotebook.CAP) }
    }

    /** Takes [mistakes] out again: the learner's answer was right after all. */
    suspend fun remove(mistakes: List<NotedMistake>) {
        if (mistakes.isNotEmpty()) {
            change { all ->
                val left = all.toMutableList()
                mistakes.forEach { m -> left.lastIndexOf(m).takeIf { it >= 0 }?.let { left.removeAt(it) } }
                left
            }
        }
    }

    private suspend fun change(edit: (List<NotedMistake>) -> List<NotedMistake>) = mutex.withLock {
        val all = edit(load())
        cache = all
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, "$FILE.tmp")
                tmp.writeText(MistakeNotebook.serialize(all))
                if (!tmp.renameTo(file)) {
                    file.writeText(MistakeNotebook.serialize(all))
                    tmp.delete()
                }
            }
        }
    }

    private suspend fun load(): List<NotedMistake> = cache ?: withContext(Dispatchers.IO) {
        MistakeNotebook.parse(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())
    }.also { cache = it }

    companion object {
        const val FILE = "mistakes.txt"
        @Volatile private var instance: MistakeRepository? = null
        fun get(context: Context): MistakeRepository =
            instance ?: synchronized(this) { instance ?: MistakeRepository(context).also { instance = it } }
    }
}
