package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.backup.Backup
import com.gleaped.italianlearning.domain.backup.BackupCodec
import com.gleaped.italianlearning.domain.backup.PreferenceCodec
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.backup.Snapshots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SnapshotsTest {
    @Test
    fun aCopyIsDueOnceAWeek() {
        assertTrue(Snapshots.due(emptyList(), 100))
        assertFalse(Snapshots.due(listOf(80, 94), 100))
        assertTrue(Snapshots.due(listOf(80, 93), 100))
    }

    @Test
    fun aCopyFromAWrongClockNeverStopsTheNextOne() {
        assertTrue(Snapshots.due(listOf(900), 100))
        val names = (1..6).map { "italiano-copy-2026-12-0$it-100000.json" } + "italiano-copy-2031-01-01-100000.json"
        assertEquals(listOf("italiano-copy-2031-01-01-100000.json"), Snapshots.surplus(names, LocalDate.of(2026, 12, 23)))
    }

    @Test
    fun copiesBeforeARestoreDoNotPushOutTheWeeklyOnes() {
        val weekly = (1..6).map { "italiano-copy-2026-11-0$it-100000.json" }
        val before = (1..4).map { Snapshots.fileName(LocalDate.of(2026, 12, it).atTime(10, 0), beforeChange = true) }
        assertTrue(before.none(Snapshots::isWeekly))
        assertEquals(LocalDate.of(2026, 12, 1), Snapshots.dayOf(before.first()))
        assertEquals(listOf(before.first()), Snapshots.surplus(weekly + before, LocalDate.of(2026, 12, 23)))
    }

    @Test
    fun onlyTheAppsOwnCopiesAreListed() {
        val day = LocalDate.of(2026, 12, 23)
        assertEquals(day, Snapshots.dayOf(Snapshots.fileName(day.atTime(17, 35))))
        assertNull(Snapshots.dayOf("italiano-copy-2026-12-23-173500.json.tmp"))
        assertNull(Snapshots.dayOf("italiano-copy-2026-13-40-000000.json"))
    }

    @Test
    fun settingsComeBackWithTheirType() {
        listOf(true, 7, 20_000L, 0.8f, "g,h", "a: b\nc", setOf("b1-01", "b1-02"), emptySet<String>()).forEach { value ->
            assertEquals(value, PreferenceCodec.decode(PreferenceCodec.encode(value)!!))
        }
        assertNull(PreferenceCodec.decode("x:1"))
        assertNull(PreferenceCodec.decode("i:abc"))
    }

    @Test
    fun aBackupCarriesTheSettings() {
        val b = Backup(settings = mapOf("start_level" to "s:A2"))
        assertEquals(b.settings, BackupCodec.decode(BackupCodec.encode(b))!!.settings)
    }

    @Test
    fun aStoreThatWouldBeWipedIsSetAside() {
        val dir = java.nio.file.Files.createTempDirectory("side").toFile()
        try {
            val file = java.io.File(dir, "drills.txt")
            val bad = java.io.File(dir, "drills.txt.bad")
            assertNull(SideFile.read(file))
            assertTrue(SideFile.write(file, "x".repeat(1000)))
            assertTrue(SideFile.write(file, "x".repeat(1010)))
            assertFalse(bad.exists())
            assertTrue(SideFile.write(file, "one line"))
            assertEquals("one line", SideFile.read(file))
            assertEquals(1010, bad.readText().length)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun aResetKeepsWhatTheLearnerWroteAndSaid() {
        assertTrue(BackupCodec.SIDE_FILES.containsAll(BackupCodec.PROGRESS_FILES))
        listOf("papers.json", "oral.json", "conversations.json", "flags.json").forEach { assertFalse(it in BackupCodec.PROGRESS_FILES) }
    }
}
