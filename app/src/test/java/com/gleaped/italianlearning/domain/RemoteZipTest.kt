package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.RemoteZip
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteZipTest {
    private val files = (0 until 300).associate { i -> "line-$i.m4a" to ByteArray(500 + i * 40) { ((it * 31) xor i).toByte() } }

    private fun zip(files: Map<String, ByteArray>, stored: Boolean = true, comment: String = ""): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            if (comment.isNotEmpty()) z.setComment(comment)
            files.forEach { (name, bytes) ->
                val entry = ZipEntry(name)
                if (stored) {
                    entry.method = ZipEntry.STORED
                    entry.size = bytes.size.toLong()
                    entry.crc = RemoteZip.crc(bytes)
                }
                z.putNextEntry(entry)
                z.write(bytes)
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun slice(zip: ByteArray, from: Long, to: Long) = zip.copyOfRange(from.toInt(), to.toInt())

    private fun directory(zip: ByteArray): RemoteZip.Directory? =
        RemoteZip.directory(slice(zip, maxOf(0L, zip.size - RemoteZip.TAIL_BYTES), zip.size.toLong()), zip.size.toLong())

    private fun list(zip: ByteArray): List<RemoteZip.Entry>? =
        directory(zip)?.let { RemoteZip.entries(slice(zip, it.start, it.start + it.size), it) }

    @Test
    fun everyFileCanBeCutOutByItsPlace() {
        for (comment in listOf("", "a comment at the end")) {
            val zip = zip(files, comment = comment)
            val entries = list(zip)!!
            assertEquals(files.keys, entries.map { it.name }.toSet())
            for (run in RemoteZip.runs(entries)) {
                val bytes = slice(zip, run.start, run.end)
                run.entries.forEach { assertArrayEquals(files[it.name], RemoteZip.content(bytes, run, it)) }
            }
        }
    }

    @Test
    fun neighboursShareARequestAndDistantFilesDoNot() {
        val entries = list(zip(files))!!
        assertEquals(1, RemoteZip.runs(entries.take(5)).size)
        assertEquals(2, RemoteZip.runs(listOf(entries.first(), entries.last())).size)
        // Every file asked for is in exactly one request, in whatever order they were given.
        val picked = entries.filterIndexed { i, _ -> i % 37 == 0 }.shuffled()
        assertEquals(picked.map { it.name }.toSet(), RemoteZip.runs(picked).flatMap { it.entries }.map { it.name }.toSet())
        assertEquals(picked.size, RemoteZip.runs(picked).sumOf { it.entries.size })
    }

    @Test
    fun aDamagedFileIsRefused() {
        val zip = zip(files)
        val entry = list(zip)!![10]
        val run = RemoteZip.runs(listOf(entry)).single()
        val bytes = slice(zip, run.start, run.end)
        assertNotNull(RemoteZip.content(bytes, run, entry))
        bytes[bytes.size - 1] = (bytes.last() + 1).toByte()
        assertNull(RemoteZip.content(bytes, run, entry))
        assertNull(RemoteZip.content(bytes.copyOf(bytes.size / 2), run, entry))
    }

    @Test
    fun whatItCannotReadIsLeftToTheFullDownload() {
        assertNull(list(zip(files, stored = false)))
        assertNull(directory(ByteArray(100_000)))
        assertNull(directory(ByteArray(3)))
        val zip = zip(files)
        assertNull(directory(zip.copyOf(zip.size - 1)))
        assertTrue(list(zip(emptyMap()))!!.isEmpty())
    }
}
