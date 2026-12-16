package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.srs.Leeches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeechesTest {
    @Test
    fun leechAfterFourLapses() {
        assertFalse(Leeches.isLeech(3))
        assertTrue(Leeches.isLeech(4))
    }

    @Test
    fun tipIsStablePerCard() {
        assertEquals(Leeches.tip("v:casa"), Leeches.tip("v:casa"))
    }
}
