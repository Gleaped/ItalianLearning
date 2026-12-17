package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.backup.Backup
import com.gleaped.italianlearning.domain.backup.BackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFilesTest {
    @Test
    fun sideFilesRoundTripAndUnknownNamesAreDropped() {
        val backup = Backup(files = mapOf("traps.txt" to "c-anni\t2\t100\t0", "../evil" to "x", "phrases.txt" to "p1\t3\t9"))
        val back = BackupCodec.decode(BackupCodec.encode(backup))!!
        assertEquals(backup.files, back.files)
        assertEquals(setOf("traps.txt", "phrases.txt"), BackupCodec.restorableFiles(back).keys)
        assertTrue(BackupCodec.summary(back).endsWith("exam papers, role-plays and drills"))
    }

    @Test
    fun oldBackupsWithoutFilesStillRead() {
        val old = """{"app":"italiano","version":1,"exportedAtMillis":1,"lessons":[],"results":[],"cards":[],"days":[],"writing":[]}"""
        val b = BackupCodec.decode(old)!!
        assertTrue(b.files.isEmpty())
        assertEquals("0 lessons, 0 cards, 0 texts", BackupCodec.summary(b))
    }
}
