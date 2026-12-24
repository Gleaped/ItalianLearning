package com.gleaped.italianlearning.speech

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** What the server says about a file: its size, its version tag and when it was put there. */
data class RemoteFile(val bytes: Long, val etag: String, val modifiedMillis: Long)

/**
 * Fetches a large file in a way that survives a lost connection: what has arrived is kept next to
 * [target] and the next attempt asks for the rest, unless the file on the server has changed since.
 */
class ResumableDownload(
    private val url: String,
    private val target: File,
    /** Room asked for besides the file itself, as a part of its size: 1 for an unpacked copy, 0 for none. */
    private val spare: Int = 1,
) {
    private val part = File(target.parentFile, target.name + ".part")
    private val tag = File(target.parentFile, target.name + ".etag")

    /** The server's version tag of the file that was fetched. */
    var etag: String = ""
        private set

    /** Downloads into the target file; [onPercent] follows along and [cancelled] is asked between blocks. */
    fun run(onPercent: (Int) -> Unit, cancelled: () -> Boolean) {
        if (finishedEarlier()) return
        var tries = 0
        while (true) {
            val before = part.length()
            try {
                fetch(onPercent, cancelled)
                target.delete()
                if (!part.renameTo(target)) throw IOException("no room to save the file")
                return
            } catch (e: IOException) {
                // Progress was made: the line dropped, so carry on from there. Otherwise give up after a few tries.
                tries = if (part.length() > before) 0 else tries + 1
                if (tries >= MAX_TRIES || cancelled()) throw e
                Thread.sleep(RETRY_MILLIS * (tries + 1))
            }
        }
    }

    /** The file arrived whole before, but the app was closed before it could be used, and the server still has the same one. */
    private fun finishedEarlier(): Boolean {
        if (!target.isFile || part.exists()) return false
        val known = runCatching { tag.readText() }.getOrDefault("")
        if (known.isEmpty()) return false
        // Offline there is nobody to ask, and what arrived whole is as good as it was.
        val remote = look(url)
        if (remote != null && (remote.etag != known || remote.bytes != target.length())) return false
        etag = known
        return true
    }

    private fun fetch(onPercent: (Int) -> Unit, cancelled: () -> Boolean) {
        val known = runCatching { tag.readText() }.getOrDefault("")
        var have = if (known.isNotEmpty()) part.length() else 0L
        val connection = open(url)
        connection.setRequestProperty("Accept-Encoding", "identity")
        try {
            if (have > 0) {
                connection.setRequestProperty("Range", "bytes=$have-")
                connection.setRequestProperty("If-Range", known)
            }
            val code = connection.responseCode
            if (code == 416) {
                // The part is as long as the file or longer: start over.
                part.delete()
                throw IOException("the download has to start again")
            }
            if (code == 404) error("not published yet")
            if (code != 200 && code != 206) throw IOException("server answered $code")
            if (code == 200) have = 0L
            etag = connection.getHeaderField("ETag").orEmpty()
            tag.writeText(etag)
            val total = have + connection.contentLengthLong
            // Room for the rest of the file and for its unpacked copy.
            if (connection.contentLengthLong > 0 && target.parentFile!!.usableSpace < (1 + spare) * total - have) error("not enough free space on the phone")
            connection.inputStream.use { input ->
                java.io.FileOutputStream(part, have > 0).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var done = have
                    while (true) {
                        if (cancelled()) error("stopped")
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (total > have) onPercent((done * 100 / total).toInt())
                    }
                    if (total > have && done < total) throw IOException("the connection was lost")
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        /** Part of a download nobody came back for in [ABANDONED_DAYS] days only takes up room. */
        fun forget(target: File) {
            val files = listOf("", ".part", ".etag").map { File(target.parentFile, target.name + it) }.filter { it.exists() }
            val newest = files.maxOfOrNull { it.lastModified() } ?: return
            if (System.currentTimeMillis() - newest > ABANDONED_DAYS * 86_400_000L) files.forEach { it.delete() }
        }

        private const val ABANDONED_DAYS = 14
        private const val MAX_TRIES = 4
        private const val RETRY_MILLIS = 2_000L

        private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }

        /** Asks about the file without fetching it: one byte, because the host refuses a plain HEAD. Null when offline. */
        fun look(url: String): RemoteFile? = runCatching {
            val c = open(url)
            try {
                c.setRequestProperty("Range", "bytes=0-0")
                if (c.responseCode != 206) return@runCatching null
                val bytes = c.getHeaderField("Content-Range")?.substringAfterLast('/')?.toLongOrNull() ?: 0L
                RemoteFile(bytes, c.getHeaderField("ETag").orEmpty(), c.lastModified)
            } finally {
                c.disconnect()
            }
        }.getOrNull()
    }
}
