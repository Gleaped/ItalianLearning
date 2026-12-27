package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.HubGroup
import com.gleaped.italianlearning.domain.practice.HubTurns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HubTurnsTest {
    private val titles = listOf("Conversazione", "Parla", "Leggere: Il treno", "In cammino", "A due")

    @Test
    fun everyActivityGetsItsTurn() {
        var opened = emptyMap<String, Long>()
        val offered = (1L..6L).map { day -> HubTurns.next(titles, opened)!!.also { opened = opened + (HubTurns.key(it) to day) } }
        assertEquals(titles.take(3) + titles.take(3), offered)
        assertNull(HubTurns.next(emptyList(), opened))
    }

    @Test
    fun toolsAreListedButNotProposed() {
        assertEquals("Parla", HubTurns.next(listOf("Come si dice…?", "Dal mondo", "Parla"), mapOf("Parla" to 9L)))
        // Better a tool than an empty place.
        assertEquals("Dal mondo", HubTurns.next(listOf("Dal mondo"), emptyMap()))
    }

    @Test
    fun aTextChangesButTheActivityStays() {
        assertEquals("Conversazione", HubTurns.next(listOf("Leggere: Un caffè", "Conversazione"), mapOf("Leggere" to 3L)))
        assertEquals(HubGroup.LEVEL, HubTurns.groupOf("La chiave di ottone: La lettera"))
        assertEquals(HubGroup.PARTNER, HubTurns.groupOf("Conversazione"))
    }
}
