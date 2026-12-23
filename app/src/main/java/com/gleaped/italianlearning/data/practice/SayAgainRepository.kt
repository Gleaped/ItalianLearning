package com.gleaped.italianlearning.data.practice

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.conversation.KeptAnswer
import com.gleaped.italianlearning.domain.conversation.SayAgain
import com.gleaped.italianlearning.domain.conversation.SecondGo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Conversation answers to say again on a later day (see [SayAgain]), kept in say_again.txt and in backups. */
class SayAgainRepository(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private var cache: List<KeptAnswer>? = null

    suspend fun due(today: Long): List<KeptAnswer> = mutex.withLock { SayAgain.due(load(), today) }

    suspend fun add(fresh: List<SecondGo>, today: Long) {
        if (fresh.isNotEmpty()) change { SayAgain.add(it, fresh, today) }
    }

    suspend fun answered(go: SecondGo, right: Boolean, today: Long) = change { SayAgain.answered(it, go, right, today) }

    private suspend fun change(edit: (List<KeptAnswer>) -> List<KeptAnswer>) = mutex.withLock {
        val all = edit(load())
        cache = all
        withContext(Dispatchers.IO) { SideFile.write(file, SayAgain.serialize(all)) }
    }

    private suspend fun load(): List<KeptAnswer> = cache ?: withContext(Dispatchers.IO) {
        SayAgain.parse(SideFile.read(file))
    }.also { cache = it }

    companion object {
        const val FILE = "say_again.txt"
    }
}
