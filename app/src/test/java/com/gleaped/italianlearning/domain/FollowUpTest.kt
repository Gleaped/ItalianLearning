package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import com.gleaped.italianlearning.domain.practice.FollowUp
import com.gleaped.italianlearning.domain.progress.Retention
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FollowUpTest {
    @Test
    fun asksForWhatTheAnswerLacks() {
        assertEquals(FollowUp.REASON, FollowUp.after("Preferisco vivere in campagna."))
        assertEquals(FollowUp.EXAMPLE, FollowUp.after("Secondo me la città è comoda perché ci sono molti servizi."))
        assertEquals(FollowUp.OTHER_SIDE, FollowUp.after("Penso che la bici sia utile, per esempio in centro, perché costa poco."))
        assertEquals(FollowUp.ENDING, FollowUp.after("Ieri ho perso il treno e sono arrivato tardi al lavoro."))
        assertEquals(FollowUp.FEELING, FollowUp.after("Mangio presto perché lavoro la sera."))
    }

    @Test
    fun saysNothingToAnEmptyOrEnglishAnswer() {
        assertNull(FollowUp.after(""))
        assertNull(FollowUp.after("sì"))
        assertNull(FollowUp.after("I think the city is better because of the shops"))
    }

    @Test
    fun everyQuestionIsRecorded() {
        val script = sequenceOf("tools/audio/render_pack.py", "../tools/audio/render_pack.py").map(::File).first { it.isFile }.readText()
        FollowUp.ALL.forEach { assertTrue(it, "\"$it\"" in script) }
    }

    @Test
    fun aUnitHoldsWhenItIsStillRightWeeksLater() {
        fun answers(lesson: String, day: Long, right: Int, wrong: Int) =
            (0 until right + wrong).map { AttemptRecord(lessonId = lesson, exerciseIndex = it, exerciseId = null, type = "gap_fill", verdict = if (it < right) Verdict.CORRECT else Verdict.WRONG, epochDay = day) }
        val first = answers("b1-01-l1", 0, 4, 0) + answers("b1-02-l1", 0, 4, 0) + answers("b1-03-l1", 0, 4, 0)
        val later = answers("b1-01-l1", 21, 3, 1) + answers("b1-02-l1", 21, 1, 3) + answers("b1-03-l1", 20, 4, 0)
        assertEquals(setOf("b1-01"), Retention.heldUnits(first + later) { it.substringBeforeLast("-l") })
    }
}
