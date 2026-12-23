package com.gleaped.italianlearning.data.practice

import com.gleaped.italianlearning.domain.backup.SideFile
import android.content.Context
import com.gleaped.italianlearning.domain.feedback.MistakeNotebook
import com.gleaped.italianlearning.domain.feedback.NotedMistake
import com.gleaped.italianlearning.domain.writing.WritingNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/** The error notebook (see [MistakeNotebook]), kept in mistakes.txt and in backups. */
class MistakeRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private var cache: List<NotedMistake>? = null

    suspend fun all(): List<NotedMistake> = mutex.withLock { load() }

    suspend fun add(mistakes: List<NotedMistake>) {
        if (mistakes.isNotEmpty()) change { (it + mistakes).takeLast(MistakeNotebook.CAP) }
    }

    /** Keeps the grammar slips found in the learner's own writing or speaking, each once a day. */
    suspend fun addOwn(notes: List<WritingNote>) {
        val today = LocalDate.now().toEpochDay()
        val mistakes = notes.mapNotNull { MistakeNotebook.own(it, today) }
        val fresh = MistakeNotebook.unseen(all(), mistakes)
        if (fresh.isNotEmpty()) add(fresh)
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
            SideFile.write(file, MistakeNotebook.serialize(all))
        }
    }

    private suspend fun load(): List<NotedMistake> = cache ?: withContext(Dispatchers.IO) {
        MistakeNotebook.parse(SideFile.read(file))
    }.also { cache = it }

    companion object {
        const val FILE = "mistakes.txt"
        @Volatile private var instance: MistakeRepository? = null
        fun get(context: Context): MistakeRepository =
            instance ?: synchronized(this) { instance ?: MistakeRepository(context).also { instance = it } }
    }
}
