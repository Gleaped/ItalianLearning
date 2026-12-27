package com.gleaped.italianlearning.data.reading

import android.content.Context
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.reading.Bulletin
import com.gleaped.italianlearning.domain.reading.Headline
import com.gleaped.italianlearning.domain.reading.News
import com.gleaped.italianlearning.domain.reading.Newscast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The bulletins of "Notizie": the last ones stay in news.json, so they can be read without a connection. */
class NewsRepository private constructor(context: Context) {
    private val file = File(context.applicationContext.noBackupFilesDir, "news.json")
    private val sounds = File(context.applicationContext.cacheDir, "news")
    private val mutex = Mutex()
    private val _bulletins = MutableStateFlow<List<Bulletin>?>(null)

    /** The newest first; null until they have been read. */
    val bulletins: StateFlow<List<Bulletin>?> = _bulletins.asStateFlow()

    suspend fun load() = mutex.withLock { read() }

    private suspend fun read(): List<Bulletin> =
        _bulletins.value ?: withContext(Dispatchers.IO) { News.parse(SideFile.read(file)) }.also { _bulletins.value = it }

    /** Fetches the newest bulletins that are not here yet; false when the station could not be reached. */
    suspend fun refresh(): Boolean = mutex.withLock {
        val kept = read()
        withContext(Dispatchers.IO) {
            val ids = Web.page(News.LIST)?.let { News.bulletins(it.text) }.orEmpty().take(FETCHED)
            if (ids.isEmpty()) return@withContext false
            val new = coroutineScope {
                ids.filter { id -> kept.none { it.id == id } }
                    .map { id -> async { Web.page(News.addressOf(id))?.let { News.bulletin(id, it.text) } } }.awaitAll().filterNotNull()
            }
            val all = News.merged(new, kept)
            if (new.isNotEmpty()) SideFile.write(file, News.serialize(all))
            _bulletins.value = all
            all.isNotEmpty()
        }
    }

    suspend fun markHeard(id: String) = mutex.withLock {
        val all = read().map { if (it.id == id) it.copy(heard = true) else it }
        withContext(Dispatchers.IO) { SideFile.write(file, News.serialize(all)) }
        _bulletins.value = all
    }

    /** The newest hourly news; null when the station could not be reached. */
    suspend fun newscast(): Newscast? = withContext(Dispatchers.IO) {
        val id = Web.page(News.NEWSCASTS)?.let { News.newscasts(it.text) }?.firstOrNull() ?: return@withContext null
        News.newscast(id, Web.page(News.newscastAddress(id))?.text.orEmpty())
    }

    /** The recording of the page [id], fetched the first time from one of [addresses]; null when it cannot be had. */
    suspend fun sound(id: String, addresses: List<String>): File? = withContext(Dispatchers.IO) {
        sounds.mkdirs()
        val own = File(sounds, "$id.mp3")
        if (own.length() > 0) return@withContext own
        // Only the last few stay: a recording is two or three megabytes.
        sounds.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(SOUNDS_KEPT - 1).forEach { it.delete() }
        own.takeIf { addresses.any { address -> Web.sound(address, own, MAX_SOUND_BYTES) } }
    }

    /** Today's headlines of the papers; empty when none could be reached. */
    suspend fun headlines(): List<Headline> = withContext(Dispatchers.IO) {
        coroutineScope {
            News.PAPERS.map { paper -> async { Web.page(paper.feed)?.let { News.headlines(paper.name, it.text) }.orEmpty() } }.awaitAll().flatten()
        }
    }

    companion object {
        private const val FETCHED = 5
        private const val SOUNDS_KEPT = 4
        private const val MAX_SOUND_BYTES = 25L * 1024 * 1024

        @Volatile private var instance: NewsRepository? = null
        fun get(context: Context): NewsRepository =
            instance ?: synchronized(this) { instance ?: NewsRepository(context).also { instance = it } }
    }
}
