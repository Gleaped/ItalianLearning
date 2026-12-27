package com.gleaped.italianlearning.data.life

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.life.MyStory
import com.gleaped.italianlearning.domain.life.Stories
import com.gleaped.italianlearning.domain.life.StoryBook
import com.gleaped.italianlearning.domain.life.StoryLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The learner's own stories (stories.json, in backups) and the questions they answer. */
class StoryRepository(context: Context) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, FILE)
    private val mutex = Mutex()
    private var loaded = false
    private var book: StoryBook? = null
    private val _stories = MutableStateFlow<List<MyStory>?>(null)

    /** Null until [load] has run. */
    val stories: StateFlow<List<MyStory>?> = _stories.asStateFlow()

    suspend fun book(): StoryBook = book ?: withContext(Dispatchers.IO) {
        runCatching { Stories.parse(app.assets.open("life/stories.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }
            .getOrDefault(StoryBook(emptyList()))
    }.also { book = it }

    suspend fun load() = mutex.withLock { current() }

    suspend fun put(story: MyStory): Boolean = change { StoryLog.put(it, story) }

    suspend fun remove(id: String): Boolean = change { list -> list.filter { it.id != id } }

    private suspend fun change(edit: (List<MyStory>) -> List<MyStory>): Boolean = mutex.withLock {
        val next = edit(current())
        val stored = withContext(Dispatchers.IO) { SideFile.write(file, StoryLog.encode(next)) }
        if (stored) _stories.value = next
        stored
    }

    private suspend fun current(): List<MyStory> {
        if (!loaded) {
            _stories.value = withContext(Dispatchers.IO) { StoryLog.decode(SideFile.read(file)) }
            loaded = true
        }
        return _stories.value.orEmpty()
    }

    companion object {
        const val FILE = "stories.json"
    }
}
