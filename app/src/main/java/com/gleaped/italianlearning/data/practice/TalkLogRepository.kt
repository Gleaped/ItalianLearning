package com.gleaped.italianlearning.data.practice

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.progress.TalkDay
import com.gleaped.italianlearning.domain.progress.TalkLog
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** How much the learner has said in their own words (numbers only), kept in talk.txt and in backups. */
class TalkLogRepository(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()

    suspend fun add(text: String) = change { TalkLog.add(it, text, LocalDate.now().toEpochDay()) }

    suspend fun summary(): TalkLog.Summary = mutex.withLock { TalkLog.summary(read(), LocalDate.now().toEpochDay()) }

    // Read from the file every time: a restored backup replaces it behind our back.
    private suspend fun read(): List<TalkDay> = withContext(Dispatchers.IO) { TalkLog.parse(SideFile.read(file)) }

    private suspend fun change(how: (List<TalkDay>) -> List<TalkDay>) = mutex.withLock {
        val days = how(read())
        withContext(Dispatchers.IO) { SideFile.write(file, TalkLog.serialize(days)) }
    }

    companion object {
        const val FILE = "talk.txt"
    }
}
