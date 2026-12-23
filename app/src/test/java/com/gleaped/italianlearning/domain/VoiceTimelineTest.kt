package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.backup.BackupCodec
import com.gleaped.italianlearning.domain.progress.VoiceTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceTimelineTest {
    @Test
    fun takesAreReadOldestFirstAndOtherFilesIgnored() {
        val takes = VoiceTimeline.takes(listOf("take-20500.m4a", "note.txt", VoiceTimeline.fileName(20410), "take-.m4a"))
        assertEquals(listOf(20410L, 20500L), takes.map { it.epochDay })
    }

    @Test
    fun aNewTakeWaitsFourWeeks() {
        assertNull(VoiceTimeline.nextDay(emptyList(), 100))
        val takes = VoiceTimeline.takes(listOf(VoiceTimeline.fileName(100)))
        assertEquals(128L, VoiceTimeline.nextDay(takes, 101))
        assertNull(VoiceTimeline.nextDay(takes, 128))
    }

    @Test
    fun recordingsStayOutOfBackups() {
        assertFalse(BackupCodec.SIDE_FILES.any { it.startsWith(VoiceTimeline.FOLDER) })
    }
}
