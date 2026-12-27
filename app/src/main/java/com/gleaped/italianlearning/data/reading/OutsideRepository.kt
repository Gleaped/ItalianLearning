package com.gleaped.italianlearning.data.reading

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.reading.OutsideText
import com.gleaped.italianlearning.domain.reading.OutsideTexts
import com.gleaped.italianlearning.domain.reading.SharedText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The texts of "Dal mondo", newest first, kept in outside.json and in backups. */
class OutsideRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val mutex = Mutex()
    private val _texts = MutableStateFlow<List<OutsideText>?>(null)

    /** Null until they have been read. */
    val texts: StateFlow<List<OutsideText>?> = _texts.asStateFlow()

    suspend fun load() = mutex.withLock { read() }

    /** Keeps [text]; false when the phone has no room for it. */
    suspend fun save(text: OutsideText): Boolean = change { all -> (listOf(text) + all.filter { it.id != text.id }).take(LIMIT) }

    suspend fun setPage(id: String, page: Int): Boolean = change { all -> all.map { if (it.id == id) it.copy(page = page) else it } }

    suspend fun remove(id: String): Boolean = change { all -> all.filter { it.id != id } }

    private suspend fun change(how: (List<OutsideText>) -> List<OutsideText>): Boolean = mutex.withLock {
        val now = how(read())
        val stored = withContext(Dispatchers.IO) { SideFile.write(file, OutsideTexts.serialize(now)) }
        if (stored) _texts.value = now
        stored
    }

    private suspend fun read(): List<OutsideText> =
        _texts.value ?: withContext(Dispatchers.IO) { OutsideTexts.parse(SideFile.read(file)) }.also { _texts.value = it }

    /** The article at [address], or null when it cannot be fetched or holds no text. */
    suspend fun fetch(address: String): SharedText? = withContext(Dispatchers.IO) {
        val page = Web.page(address) ?: return@withContext null
        if (page.type.startsWith("text/plain")) SharedText("", OutsideTexts.clean(page.text), null) else OutsideTexts.fromPage(page.text)
    }

    companion object {
        const val FILE = "outside.json"
        private const val LIMIT = 60

        @Volatile private var instance: OutsideRepository? = null
        fun get(context: Context): OutsideRepository =
            instance ?: synchronized(this) { instance ?: OutsideRepository(context).also { instance = it } }
    }
}
