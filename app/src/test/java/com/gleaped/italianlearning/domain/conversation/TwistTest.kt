package com.gleaped.italianlearning.domain.conversation

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class TwistTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val scenes = File("src/main/assets/conversations").listFiles()!!.map { json.decodeFromString(Scenario.serializer(), it.readText()) }
    private val twisted = scenes.flatMap { s -> s.twists.map { s.with(it) to it } }

    @Test
    fun theFirstTimeIsPlainThenTheTwistsTakeTurns() {
        val bar = scenes.first { it.id == "a1-bar" }
        assertNull(bar.twistAt(0))
        assertEquals(bar.twists[0], bar.twistAt(1))
        assertNull(bar.twistAt(2))
        assertEquals(bar.twists[0], bar.twistAt(3))
        assertNull(scenes.first { it.twists.isEmpty() }.twistAt(1))
        assertEquals(bar, bar.with(null))
    }

    @Test
    fun aTwistedSceneCanStillBePlayedToItsGoal() {
        assertTrue(twisted.size >= 11)
        for ((s, _) in twisted) {
            val e = ConversationEngine(s, Random(1))
            e.open()
            var guard = 0
            while (!e.ended && guard++ < 30) assertEquals("${s.id}/${e.current.id}", Response.Kind.MATCHED, e.respond(listOf(e.current.model!!)).kind)
            assertTrue("${s.id} goal", e.debrief().goalReached)
        }
    }

    @Test
    fun everyTwistedMomentIsReachedAndUnderstandsItsModel() {
        for ((s, t) in twisted) for (st in t.states.filter { !it.end }) {
            assertTrue("${s.id}/${st.id} is reached", s.states.any { it.id == st.id })
            val e = ConversationEngine(s.copy(start = st.id), Random(1))
            e.open()
            assertEquals("${s.id}/${st.id}", Response.Kind.MATCHED, e.respond(listOf(st.model!!)).kind)
        }
    }

    /** The screen puts back a talk cut short by saying the same answers again. */
    @Test
    fun theSameAnswersAndTheSameChanceGiveTheSameTalk() {
        for (s in scenes) {
            fun talk(): List<Response> {
                val e = ConversationEngine(s, Random(7))
                return listOf(e.open()) + (0 until 12).mapNotNull { i ->
                    if (e.ended) null else if (i % 4 == 2) e.respond(emptyList(), skipped = true) else e.respond(listOf(e.current.model.orEmpty(), "Come stai?"))
                }
            }
            assertEquals(s.id, talk(), talk())
        }
    }
}
