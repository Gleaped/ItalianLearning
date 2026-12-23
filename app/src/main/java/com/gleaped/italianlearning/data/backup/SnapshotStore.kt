package com.gleaped.italianlearning.data.backup

import com.gleaped.italianlearning.domain.backup.Backup
import com.gleaped.italianlearning.domain.backup.BackupCodec
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.backup.Snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/** Safety copies the app makes by itself, one a week, in its private storage. The newest few are kept. */
class SnapshotStore(filesDir: File, private val backup: BackupRepository) {
    private val dir = File(filesDir, "copies")
    private val mutex = Mutex()

    suspend fun all(): List<File> = withContext(Dispatchers.IO) { list() }

    private fun list(): List<File> = dir.listFiles().orEmpty().filter { dayOf(it) != null }.sortedByDescending { it.name }

    /** Makes the week's copy when it is due. */
    suspend fun takeIfDue() {
        val days = all().filter { Snapshots.isWeekly(it.name) }.mapNotNull(::dayOf).map { it.toEpochDay() }
        if (Snapshots.due(days, LocalDate.now().toEpochDay())) take()
    }

    /** Makes a copy now, [beforeChange] when a restore or reset follows. True when it was saved or there was nothing to keep. */
    suspend fun take(beforeChange: Boolean = false): Boolean = mutex.withLock {
        try {
            val now = backup.export(System.currentTimeMillis())
            if (now.lessons.isEmpty() && now.cards.isEmpty() && now.writing.isEmpty() && now.files.isEmpty()) return@withLock true
            withContext(Dispatchers.IO) {
                dir.mkdirs()
                val saved = SideFile.write(File(dir, Snapshots.fileName(LocalDateTime.now(), beforeChange)), BackupCodec.encode(now))
                if (saved) Snapshots.surplus(list().map { it.name }, LocalDate.now()).forEach { File(dir, it).delete() }
                saved
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    suspend fun read(file: File): Backup? = withContext(Dispatchers.IO) {
        BackupCodec.decode(runCatching { file.readText() }.getOrNull())
    }

    companion object {
        fun dayOf(file: File): LocalDate? = Snapshots.dayOf(file.name)
    }
}
