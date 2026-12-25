package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.domain.practice.StepKind
import com.gleaped.italianlearning.domain.reminders.PlanHint
import com.gleaped.italianlearning.domain.reminders.WidgetText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTextTest {
    @Test
    fun theWidgetNamesWhatThePlanHolds() {
        val plan = listOf(
            SessionStep(StepKind.REVIEW, "Ripasso", 5),
            SessionStep(StepKind.TALK, "Conversazione: Al bar", 4, route = "conversation"),
        )
        val hint = PlanHint.of(plan)!!
        assertEquals(hint, PlanHint.decode(hint.encode()))
        assertEquals("Al bar" to "Conversation. Today's plan, about 9 min.", WidgetText.of(40, practicedToday = false, next = hint))
        assertEquals("Domani: Al bar", WidgetText.of(40, practicedToday = true, next = hint).second)
        assertNull(PlanHint.of(emptyList()))
        for (raw in listOf(null, "", "a\nb", "a\nb\nc")) assertNull(PlanHint.decode(raw))
    }

    @Test
    fun calmCopy() {
        assertEquals("Fatto per oggi ✓", WidgetText.of(0, practicedToday = true).first)
        assertTrue(WidgetText.of(12, practicedToday = false).second.startsWith("12 cards"))
        assertTrue(WidgetText.of(300, practicedToday = false).second.none { it.isDigit() })
        assertEquals("Ti va una lezione?", WidgetText.of(0, practicedToday = false).first)
    }
}
