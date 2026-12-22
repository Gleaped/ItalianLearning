package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.RecordedVoices
import com.gleaped.italianlearning.domain.speech.VoiceChoiceCodes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app's voice table and the render script's voices.json must agree, or recordings are never found. */
class RecordedVoicesTest {
    /** The welcome page lets people hear every voice before downloading anything. */
    @Test
    fun everyVoiceHasASampleInsideTheApp() {
        RecordedVoices.all.forEach { voice ->
            val file = java.io.File("src/main/assets/voices/${AudioKey.key(RecordedVoices.SAMPLE, voice.code)}.m4a")
            assertTrue(voice.name, file.isFile && file.length() > 1000)
        }
    }

    @Test
    fun aSharedPackIsDownloadedOnce() {
        assertEquals(1, RecordedVoices.packsOf(RecordedVoices.DEFAULT).size)
        assertEquals(2, RecordedVoices.packsOf(VoiceChoiceCodes("g", "h")).size)
        assertTrue(RecordedVoices.megabytes(VoiceChoiceCodes("g", "h")) > 0)
    }

    private val config = run {
        val file = listOf(File("../tools/audio/voices.json"), File("tools/audio/voices.json")).first { it.isFile }
        Json.parseToJsonElement(file.readText()).jsonObject
    }

    private fun codes(name: String) = config.getValue(name).jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun voicesMatchVoicesJson() {
        assertEquals(codes("women"), RecordedVoices.women.map { it.code })
        assertEquals(codes("men"), RecordedVoices.men.map { it.code })
        assertEquals(config.getValue("defaultPack").jsonPrimitive.content, RecordedVoices.DEFAULT_PACK)
    }

    /** Same rule as pack_of() in render_pack.py. */
    @Test
    fun packsFollowTheRenderScript() {
        for (list in listOf(RecordedVoices.women, RecordedVoices.men)) {
            list.forEachIndexed { i, v ->
                val expected = if (i == 0) RecordedVoices.DEFAULT_PACK else "voicepack-${v.code}.zip"
                assertEquals(expected, v.pack)
            }
        }
    }

    @Test
    fun sampleMatchesVoicesJson() {
        assertEquals(config.getValue("sample").jsonPrimitive.content, RecordedVoices.SAMPLE)
    }

    @Test
    fun parsesOldAndNewStyles() {
        assertEquals(RecordedVoices.DEFAULT, RecordedVoices.parse(""))
        assertEquals(VoiceChoiceCodes("g", "h"), RecordedVoices.parse("velluto"))
        assertEquals(VoiceChoiceCodes("i", "j"), RecordedVoices.parse("vivace"))
        assertEquals(VoiceChoiceCodes("g", "j"), RecordedVoices.parse("g,j"))
        assertEquals(RecordedVoices.DEFAULT, RecordedVoices.parse("z,y"))
        assertEquals("", RecordedVoices.format(RecordedVoices.DEFAULT))
        assertEquals("a,h", RecordedVoices.format(VoiceChoiceCodes("a", "h")))
    }

    @Test
    fun choiceMapsMainAndSecondAndLeavesTalkers() {
        val choice = VoiceChoiceCodes("g", "j")
        assertEquals("g", choice.codeFor(AudioKey.VOICE_MAIN))
        assertEquals("j", choice.codeFor(AudioKey.VOICE_SECOND))
        assertEquals("c", choice.codeFor("c"))
    }
}
