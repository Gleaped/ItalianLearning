package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.HubTurns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HubTurnsTest {
    private val ids = listOf("Conversazione", "Parla", "Reagisci al volo")

    @Test
    fun everyActivityGetsItsTurn() {
        var opened = emptyMap<String, Long>()
        val offered = (1L..6L).map { day -> HubTurns.next(ids, opened)!!.also { opened = opened + (it to day) } }
        assertEquals(ids + ids, offered)
        assertNull(HubTurns.next(emptyList(), opened))
    }

    @Test
    fun theDaysAreKeptAndReadBack() {
        val opened = mapOf("Conversazione" to 20814L, "Che hanno detto?" to 20811L)
        assertEquals(opened, HubTurns.parse(HubTurns.write(opened)))
        assertEquals(emptyMap<String, Long>(), HubTurns.parse(""))
        assertEquals(mapOf("Parla" to 3L), HubTurns.parse("Parla=3;=4;Radio=x;zz"))
    }
}
