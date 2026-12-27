package com.gleaped.italianlearning.data.reading

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

/** A page as text, with the kind its server gave it ("text/html; charset=..."). */
class WebPage(val type: String, val text: String)

/** Fetches a page or a recording the learner asked for, as any browser would. Blocking: call it on Dispatchers.IO. */
object Web {
    private const val TIMEOUT_MS = 12_000
    private const val MAX_REDIRECTS = 6
    private const val MAX_PAGE_BYTES = 4 * 1024 * 1024
    private const val BROWSER = "Mozilla/5.0 (Android; Mobile)"
    private val CHARSET = Regex("(?i)(?:charset|encoding)=[\"']?([\\w-]+)")

    /** The page or feed at [address]; null when it cannot be fetched or is no text. */
    fun page(address: String): WebPage? = open(address, "text/html,text/plain,application/rss+xml,application/xml,text/xml") { line ->
        val type = line.contentType.orEmpty()
        if (!type.startsWith("text/") && "html" !in type && "xml" !in type) return@open null
        val bytes = ByteArrayOutputStream()
        line.inputStream.use { copy(it, MAX_PAGE_BYTES.toLong()) { buffer, n -> bytes.write(buffer, 0, n) } }
        WebPage(type, decode(bytes.toByteArray(), type))
    }

    /** Saves the sound at [address] in [file]; false when that failed or it is longer than [maxBytes]. */
    fun sound(address: String, file: File, maxBytes: Long): Boolean = open(address, "audio/*,*/*;q=0.5") { line ->
        if (line.contentType.orEmpty().startsWith("text/")) return@open null
        // Under another name until it is whole: half a recording must never pass for one.
        val part = File(file.parentFile, file.name + ".part")
        val whole = part.outputStream().use { out -> line.inputStream.use { copy(it, maxBytes) { buffer, n -> out.write(buffer, 0, n) } } }
        val kept = whole && part.length() > 0 && part.renameTo(file)
        if (!kept) part.delete()
        true.takeIf { kept }
    } == true

    /** False when there was more than [max]. */
    private fun copy(input: InputStream, max: Long, write: (ByteArray, Int) -> Unit): Boolean {
        val buffer = ByteArray(32 * 1024)
        var size = 0L
        while (size < max) {
            val n = input.read(buffer)
            if (n < 0) return true
            write(buffer, n)
            size += n
        }
        return false
    }

    private fun <T> open(address: String, accept: String, read: (HttpURLConnection) -> T?): T? = runCatching {
        // Only over a safe line: Android refuses the other kind anyway.
        var url = URL(address.replaceFirst(Regex("^http:"), "https:"))
        repeat(MAX_REDIRECTS) {
            val line = url.openConnection() as HttpURLConnection
            try {
                line.connectTimeout = TIMEOUT_MS
                line.readTimeout = TIMEOUT_MS
                line.instanceFollowRedirects = false
                line.setRequestProperty("User-Agent", BROWSER)
                line.setRequestProperty("Accept", accept)
                line.setRequestProperty("Accept-Language", "it")
                if (line.responseCode in 300..399) {
                    url = URL(url, line.getHeaderField("Location") ?: return@runCatching null)
                    if (url.protocol != "https") url = URL(url.toString().replaceFirst("http:", "https:"))
                    return@repeat
                }
                return@runCatching if (line.responseCode == HttpURLConnection.HTTP_OK) read(line) else null
            } finally {
                line.disconnect()
            }
        }
        null
    }.getOrNull()

    /** The page says in its header, or near its beginning, how its letters are written. */
    private fun decode(bytes: ByteArray, type: String): String {
        val named = CHARSET.find(type) ?: CHARSET.find(String(bytes, 0, minOf(bytes.size, 2_048), Charsets.ISO_8859_1))
        val charset = named?.let { runCatching { Charset.forName(it.groupValues[1]) }.getOrNull() } ?: Charsets.UTF_8
        return String(bytes, charset)
    }
}
