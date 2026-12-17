package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.VoiceCasts
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app's cast table and the render script's voices.json must agree, or recordings are never found. */
class VoiceCastsTest {
    private val config = run {
        val file = listOf(File("../tools/audio/voices.json"), File("tools/audio/voices.json")).first { it.isFile }
        Json.parseToJsonElement(file.readText()).jsonObject
    }

    @Test
    fun castsMatchVoicesJson() {
        val casts = config.getValue("casts").jsonObject
        val ids = VoiceCasts.all.map { it.id.ifEmpty { "standard" } }.toSet()
        assertEquals(casts.keys, ids)
        for (cast in VoiceCasts.all) {
            val c = casts.getValue(cast.id.ifEmpty { "standard" }).jsonObject
            assertEquals(c.getValue("main").jsonPrimitive.content, cast.main)
            assertEquals(c.getValue("second").jsonPrimitive.content, cast.second)
            assertEquals(c.getValue("pack").jsonPrimitive.content, cast.pack)
        }
    }

    @Test
    fun sampleMatchesVoicesJson() {
        assertEquals(config.getValue("sample").jsonPrimitive.content, VoiceCasts.SAMPLE)
    }

    @Test
    fun everyCodeIsAPackVoice() {
        val voices = config.getValue("voices").jsonObject.keys
        for (cast in VoiceCasts.all) {
            assertTrue(cast.main in voices && cast.second in voices)
        }
        assertTrue("abcdef".all { it.toString() in voices })
    }

    @Test
    fun castMapsMainAndSecondAndLeavesTalkers() {
        val velluto = VoiceCasts.byId("velluto")
        assertEquals("g", velluto.codeFor(AudioKey.VOICE_MAIN))
        assertEquals("h", velluto.codeFor(AudioKey.VOICE_SECOND))
        assertEquals("c", velluto.codeFor("c"))
        assertEquals(VoiceCasts.STANDARD, VoiceCasts.byId("unknown"))
    }
}
