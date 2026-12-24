package com.gleaped.italianlearning.content

import com.gleaped.italianlearning.domain.oral.OralPaper
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScenePicturesTest {
    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
    private val json = Json { ignoreUnknownKeys = true }
    private val shipped = File(assets, "scenes").listFiles().orEmpty().map { it.name.removeSuffix(".webp") }.toSet()

    private val inLessons = File(assets, "course/units").listFiles().orEmpty()
        .flatMap { ContentParser.parseUnit(it.readText()).lessons }
        .flatMap { it.exercises }
        .mapNotNull { e ->
            when (e) {
                is SpeakRespond -> e.image?.let { it to e.imageText }
                is GrammarNote -> e.image?.let { it to e.imageText }
                else -> null
            }
        }

    @Test
    fun `every photo task of the oral papers has a picture`() {
        val papers = File(assets, "oral").listFiles().orEmpty()
            .map { json.decodeFromString(OralPaper.serializer(), it.readText()) }
        val photos = papers.flatMap { it.tasks }.filter { it.kind == "photo" }
        assertEquals(papers.size, photos.size)
        photos.forEach {
            assertNotNull(it.title, it.image)
            assertTrue("${it.image}", it.image in shipped)
            assertTrue("a description for TalkBack", it.material.isNotBlank())
        }
    }

    @Test
    fun `every picture in the lessons is shipped and described`() {
        assertTrue(inLessons.size >= 12)
        inLessons.forEach { (name, text) ->
            assertTrue(name, name in shipped)
            assertTrue(name, text.isNotBlank())
        }
    }
}
