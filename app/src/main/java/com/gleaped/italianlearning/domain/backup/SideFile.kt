package com.gleaped.italianlearning.domain.backup

import java.io.File
import java.io.IOException

/**
 * How the small stores (mistakes, drills, conversations and so on) read and write their one file.
 * A damaged or unreadable file reads as empty, and the next save would then wipe everything that
 * was there. So what looks like a loss is set aside first, as "name.bad", and can be recovered.
 */
object SideFile {
    /** The text of [file], or null when there is none or it cannot be read. */
    fun read(file: File): String? {
        if (!file.isFile) return null
        return try {
            file.readText()
        } catch (e: IOException) {
            setAside(file)
            null
        }
    }

    /** Replaces [file] with [text] in one step, so a crash cannot leave half a file. Returns false when that failed. */
    fun write(file: File, text: String): Boolean = try {
        if (looksLikeALoss(file.length(), text.toByteArray(Charsets.UTF_8).size.toLong())) setAside(file)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.outputStream().use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (!tmp.renameTo(file)) {
            file.writeText(text)
            tmp.delete()
        }
        true
    } catch (e: IOException) {
        false
    }

    /** One more answer never shrinks a store to a fraction of its size; reading it as empty does. */
    fun looksLikeALoss(before: Long, after: Long): Boolean = before > SMALL && after < before / 4

    private fun setAside(file: File) {
        runCatching { file.copyTo(File(file.parentFile, file.name + ".bad"), overwrite = true) }
    }

    private const val SMALL = 400L
}
