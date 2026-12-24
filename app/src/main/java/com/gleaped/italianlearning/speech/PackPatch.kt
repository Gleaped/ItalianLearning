package com.gleaped.italianlearning.speech

import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.RemoteZip
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Brings the recordings in [dir] up to date with the pack at [url] by fetching only what is new or
 * changed. Each recording is checked and then put in its place, so a lost connection or a stop
 * loses nothing: the next attempt finds what has arrived and asks for the rest.
 */
class PackPatch(private val url: String, private val dir: File) {
    /** The server's version tag of the pack [dir] now matches. */
    var etag: String = ""
        private set

    /** Bytes fetched, for the tests and the log. */
    var fetched: Long = 0L
        private set

    /** The address the release page sends to, kept so that each request need not ask the way again. */
    private var direct: String? = null

    /** True when [dir] is up to date; false when the whole pack is the better or only way, with [dir] as it was. */
    fun run(onPercent: (Int) -> Unit, cancelled: () -> Boolean): Boolean {
        val total = size() ?: return false
        val tail = get(maxOf(0L, total - RemoteZip.TAIL_BYTES), total)
        val directory = RemoteZip.directory(tail, total) ?: return false
        val entries = RemoteZip.entries(get(directory.start, directory.start + directory.size), directory) ?: return false
        val wanted = entries.filter { AudioKey.isPackFile(it.name) }
        if (wanted.isEmpty()) return false

        // Comparing thousands of recordings takes a while, so a stop is heard here too.
        val missing = wanted.filter { entry ->
            if (cancelled()) error("stopped")
            !isHere(entry)
        }
        val runs = RemoteZip.runs(missing)
        val bytes = runs.sumOf { it.end - it.start }
        if (bytes > total * MOST_OF_IT) return false
        if (dir.usableSpace < bytes) error("not enough free space on the phone")
        var done = 0L
        for (run in runs) {
            if (cancelled()) error("stopped")
            val block = get(run.start, run.end)
            for (entry in run.entries) {
                save(entry.name, RemoteZip.content(block, run, entry) ?: throw IOException("a recording arrived damaged"))
            }
            done += run.end - run.start
            onPercent((done * 100 / bytes).toInt())
        }
        // What the pack no longer holds goes last, once everything new is in its place.
        val names = wanted.mapTo(HashSet()) { it.name }
        dir.listFiles { f -> AudioKey.isPackFile(f.name) && f.name !in names }.orEmpty().forEach { it.delete() }
        return true
    }

    private fun isHere(entry: RemoteZip.Entry): Boolean {
        val file = File(dir, entry.name)
        return file.length() == entry.size && RemoteZip.crc(file.readBytes()) == entry.crc
    }

    /** Written next to its place and then moved there, so a recording is never half there. */
    private fun save(name: String, content: ByteArray) {
        val target = File(dir, name)
        val fresh = File(dir, "$name.new")
        fresh.writeBytes(content)
        if (!fresh.renameTo(target)) {
            fresh.delete()
            throw IOException("the recording could not be saved")
        }
    }

    /** The size of the pack, noting its version; null when the server does not send parts of files. */
    private fun size(): Long? = attempt { connection ->
        connection.setRequestProperty("Range", "bytes=0-0")
        if (connection.responseCode == 404) error("not published yet")
        val size = connection.takeIf { it.responseCode == 206 }?.getHeaderField("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
        etag = connection.getHeaderField("ETag").orEmpty()
        connection.inputStream.use { it.read() }
        size.takeIf { etag.isNotEmpty() }
    }

    /** The bytes from [start] up to [end], always of the version seen first. */
    private fun get(start: Long, end: Long): ByteArray = attempt { connection ->
        connection.setRequestProperty("Range", "bytes=$start-${end - 1}")
        val code = connection.responseCode
        if (code != 206) {
            // The direct address runs out after a while: the next try asks for a new one.
            direct = null
            throw IOException("server answered $code")
        }
        if (connection.getHeaderField("ETag") != etag) error("newer recordings have just come out")
        val bytes = connection.inputStream.use { it.readBytes() }
        if (bytes.size.toLong() != end - start) throw IOException("the connection was lost")
        fetched += bytes.size
        bytes
    }

    /** Tries [block] a few times; only connection trouble is worth another try. */
    private fun <T> attempt(block: (HttpURLConnection) -> T): T {
        var tries = 0
        while (true) {
            // Left open on success, so the next request can use the same connection.
            val connection = (URL(direct ?: url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("Accept-Encoding", "identity")
            }
            try {
                val result = block(connection)
                direct = connection.url.toString()
                return result
            } catch (e: IOException) {
                connection.disconnect()
                direct = null
                if (++tries >= MAX_TRIES) throw e
                Thread.sleep(RETRY_MILLIS * tries)
            }
        }
    }

    private companion object {
        const val MAX_TRIES = 4
        const val RETRY_MILLIS = 2_000L

        /** Above this share of the pack, one long download is quicker than many short ones. */
        const val MOST_OF_IT = 0.6
    }
}
