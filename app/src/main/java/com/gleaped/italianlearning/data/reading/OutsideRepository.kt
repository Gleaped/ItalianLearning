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
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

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
        runCatching {
            // Only over a safe line: Android refuses the other kind anyway.
            var url = URL(address.replaceFirst(Regex("^http:"), "https:"))
            repeat(MAX_REDIRECTS) {
                val line = url.openConnection() as HttpURLConnection
                try {
                    line.connectTimeout = TIMEOUT_MS
                    line.readTimeout = TIMEOUT_MS
                    line.instanceFollowRedirects = false
                    line.setRequestProperty("User-Agent", BROWSER)
                    line.setRequestProperty("Accept", "text/html,text/plain")
                    line.setRequestProperty("Accept-Language", "it")
                    if (line.responseCode in 300..399) {
                        url = URL(url, line.getHeaderField("Location") ?: return@runCatching null)
                        if (url.protocol != "https") url = URL(url.toString().replaceFirst("http:", "https:"))
                        return@repeat
                    }
                    if (line.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                    val type = line.contentType.orEmpty()
                    if (!type.startsWith("text/") && "html" !in type) return@runCatching null
                    val bytes = ByteArrayOutputStream()
                    line.inputStream.use { input ->
                        val buffer = ByteArray(32 * 1024)
                        while (bytes.size() < MAX_BYTES) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            bytes.write(buffer, 0, n)
                        }
                    }
                    val page = decode(bytes.toByteArray(), type)
                    return@runCatching if (type.startsWith("text/plain")) SharedText("", OutsideTexts.clean(page), null) else OutsideTexts.fromPage(page)
                } finally {
                    line.disconnect()
                }
            }
            null
        }.getOrNull()
    }

    /** The page says in its header, or near its beginning, how its letters are written. */
    private fun decode(bytes: ByteArray, type: String): String {
        val named = CHARSET.find(type) ?: CHARSET.find(String(bytes, 0, minOf(bytes.size, 2_048), Charsets.ISO_8859_1))
        val charset = named?.let { runCatching { Charset.forName(it.groupValues[1]) }.getOrNull() } ?: Charsets.UTF_8
        return String(bytes, charset)
    }

    companion object {
        const val FILE = "outside.json"
        private const val LIMIT = 60
        private const val TIMEOUT_MS = 12_000
        private const val MAX_REDIRECTS = 6
        private const val MAX_BYTES = 4 * 1024 * 1024
        private const val BROWSER = "Mozilla/5.0 (Android; Mobile)"
        private val CHARSET = Regex("(?i)charset=[\"']?([\\w-]+)")

        @Volatile private var instance: OutsideRepository? = null
        fun get(context: Context): OutsideRepository =
            instance ?: synchronized(this) { instance ?: OutsideRepository(context).also { instance = it } }
    }
}
