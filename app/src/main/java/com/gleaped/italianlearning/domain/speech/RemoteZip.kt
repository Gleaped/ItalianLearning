package com.gleaped.italianlearning.domain.speech

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/**
 * Reads a zip on a server piece by piece, so an update can fetch only the recordings that are new.
 * The list of files stands at the end of a zip, and the voice packs store their files as they are,
 * so each one can be cut out of the archive by its place in it. Anything unusual gives null, and
 * the whole pack is downloaded instead. Pure Kotlin.
 */
object RemoteZip {
    /** The end record is 22 bytes, plus a comment of at most 65,535. */
    const val TAIL_BYTES = 65_557L

    /** Files closer together than this are fetched in one go: asking again costs more than the gap. */
    private const val MAX_GAP = 128 * 1024L

    /** The most that is fetched, and so held in memory, at once. */
    private const val MAX_RUN = 4 * 1024 * 1024L

    private const val END_SIGNATURE = 0x06054b50
    private const val ENTRY_SIGNATURE = 0x02014b50
    private const val LOCAL_SIGNATURE = 0x04034b50
    private const val END_SIZE = 22
    private const val ENTRY_SIZE = 46
    private const val LOCAL_SIZE = 30

    /** Where the list of files is. */
    data class Directory(val start: Long, val size: Int, val count: Int)

    /** One file: its bytes, header included, are those from [start] up to [end]. */
    data class Entry(val name: String, val crc: Long, val size: Long, val start: Long, val end: Long)

    /** Neighbouring files fetched with one request, from [start] up to [end]. */
    data class Run(val start: Long, val end: Long, val entries: List<Entry>)

    /** Finds the list of files in the last bytes of an archive of [total] bytes. */
    fun directory(tail: ByteArray, total: Long): Directory? {
        val b = little(tail)
        for (i in tail.size - END_SIZE downTo 0) {
            if (b.getInt(i) != END_SIGNATURE) continue
            // The comment must end where the archive does, or this is a chance match inside it.
            if (i + END_SIZE + u16(b, i + 20) != tail.size) continue
            val count = u16(b, i + 10)
            val size = u32(b, i + 12)
            val start = u32(b, i + 16)
            // The marks of the larger zip format, which this does not read.
            if (count == 0xFFFF || size == 0xFFFFFFFFL || start == 0xFFFFFFFFL) return null
            if (start + size != total - tail.size + i || size > Int.MAX_VALUE) return null
            return Directory(start, size.toInt(), count)
        }
        return null
    }

    /** The files listed in [bytes]; null unless every one can be read and is stored uncompressed. */
    fun entries(bytes: ByteArray, directory: Directory): List<Entry>? {
        if (bytes.size != directory.size) return null
        val b = little(bytes)
        val found = mutableListOf<Entry>()
        var at = 0
        while (at < bytes.size) {
            if (at + ENTRY_SIZE > bytes.size || b.getInt(at) != ENTRY_SIGNATURE) return null
            val method = u16(b, at + 10)
            val packed = u32(b, at + 20)
            val size = u32(b, at + 24)
            val nameLength = u16(b, at + 28)
            val next = at + ENTRY_SIZE + nameLength + u16(b, at + 30) + u16(b, at + 32)
            if (method != 0 || packed != size || next > bytes.size) return null
            val name = String(bytes, at + ENTRY_SIZE, nameLength, Charsets.UTF_8)
            found += Entry(name, u32(b, at + 16), size, u32(b, at + 42), 0L)
            at = next
        }
        if (found.size != directory.count) return null
        val inOrder = found.sortedBy { it.start }
        return inOrder.mapIndexed { i, e -> e.copy(end = inOrder.getOrNull(i + 1)?.start ?: directory.start) }
            .takeIf { all -> all.all { it.end - it.start >= LOCAL_SIZE + it.size } }
    }

    /** Groups [wanted] into as few requests as makes sense. */
    fun runs(wanted: List<Entry>): List<Run> {
        val runs = mutableListOf<Run>()
        for (e in wanted.sortedBy { it.start }) {
            val last = runs.lastOrNull()
            if (last != null && e.start - last.end <= MAX_GAP && e.end - last.start <= MAX_RUN) {
                runs[runs.lastIndex] = last.copy(end = e.end, entries = last.entries + e)
            } else {
                runs += Run(e.start, e.end, listOf(e))
            }
        }
        return runs
    }

    /** The content of [entry], cut out of the [bytes] of [run]; null when it is not what the list promised. */
    fun content(bytes: ByteArray, run: Run, entry: Entry): ByteArray? {
        val at = (entry.start - run.start).toInt()
        if (at < 0 || at + LOCAL_SIZE > bytes.size) return null
        val b = little(bytes)
        if (b.getInt(at) != LOCAL_SIGNATURE) return null
        val from = at + LOCAL_SIZE + u16(b, at + 26) + u16(b, at + 28)
        val to = from + entry.size
        if (to > bytes.size) return null
        val content = bytes.copyOfRange(from, to.toInt())
        return content.takeIf { crc(it) == entry.crc }
    }

    fun crc(bytes: ByteArray): Long = CRC32().apply { update(bytes) }.value

    private fun little(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    private fun u16(b: ByteBuffer, at: Int): Int = b.getShort(at).toInt() and 0xFFFF
    private fun u32(b: ByteBuffer, at: Int): Long = b.getInt(at).toLong() and 0xFFFFFFFFL
}
