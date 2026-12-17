package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.reminders.WidgetText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTextTest {
    @Test
    fun calmCopy() {
        assertEquals("Fatto per oggi ✓", WidgetText.of(0, practicedToday = true).first)
        assertTrue(WidgetText.of(12, practicedToday = false).second.startsWith("12 cards"))
        assertTrue(WidgetText.of(300, practicedToday = false).second.none { it.isDigit() })
        assertEquals("Pronto per una lezione?", WidgetText.of(0, practicedToday = false).first)
    }
}
