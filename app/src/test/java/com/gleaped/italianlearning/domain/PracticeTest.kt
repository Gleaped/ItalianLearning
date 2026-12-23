package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ExerciseTypes
import com.gleaped.italianlearning.domain.grading.Grader
import com.gleaped.italianlearning.domain.grading.Verdict
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import com.gleaped.italianlearning.domain.practice.WeakSpots
import com.gleaped.italianlearning.domain.progress.LessonCheckpoint
import com.gleaped.italianlearning.domain.progress.LessonCheckpointCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeTest {

    private fun attempt(verdict: Verdict, day: Long, index: Int = 0, type: String = ExerciseTypes.GAP_FILL) =
        AttemptRecord("b1-01-l1", index, "b1-01-l1-e0$index", type, verdict, day)

    // ---- weak spots

    @Test
    fun `a wrong answer comes back the next day`() {
        val attempts = listOf(attempt(Verdict.WRONG, day = 100))
        assertTrue(WeakSpots.due(attempts, todayEpochDay = 100).isEmpty())
        assertEquals(1, WeakSpots.due(attempts, todayEpochDay = 101).size)
    }

    @Test
    fun `correct answers space it out to 3 then 7 days and then close it`() {
        val first = listOf(attempt(Verdict.WRONG, 100), attempt(Verdict.CORRECT, 101))
        assertEquals(104L, WeakSpots.open(first).single().dueEpochDay)
        val second = first + attempt(Verdict.CORRECT, 104)
        assertEquals(111L, WeakSpots.open(second).single().dueEpochDay)
        val third = second + attempt(Verdict.CORRECT, 111)
        assertTrue(WeakSpots.open(third).isEmpty())
    }

    @Test
    fun `a new wrong answer starts again at one day`() {
        val attempts = listOf(
            attempt(Verdict.WRONG, 100),
            attempt(Verdict.CORRECT, 101),
            attempt(Verdict.WRONG, 104),
        )
        assertEquals(105L, WeakSpots.open(attempts).single().dueEpochDay)
    }

    @Test
    fun `almost keeps the step and waits the same gap again`() {
        val attempts = listOf(
            attempt(Verdict.WRONG, 100),
            attempt(Verdict.CORRECT, 101),
            attempt(Verdict.ALMOST, 104),
        )
        assertEquals(107L, WeakSpots.open(attempts).single().dueEpochDay)
    }

    @Test
    fun `never wrong means never weak, and long exercise types are left out`() {
        assertTrue(WeakSpots.open(listOf(attempt(Verdict.CORRECT, 100), attempt(Verdict.ALMOST, 101))).isEmpty())
        assertTrue(WeakSpots.open(listOf(attempt(Verdict.WRONG, 100, type = ExerciseTypes.FREE_WRITE))).isEmpty())
    }

    @Test
    fun `an exercise that a content update moved is still the same weak spot`() {
        fun gap(id: String) = com.gleaped.italianlearning.content.GapFill(id = id, sentence = "___", answers = listOf("x"))
        fun answer(verdict: Verdict, day: Long, index: Int) = AttemptRecord("l1", index, "gap", ExerciseTypes.GAP_FILL, verdict, day)
        val open = WeakSpots.open(listOf(answer(Verdict.WRONG, 100, 0), answer(Verdict.CORRECT, 101, 1)))
        assertEquals(104L, open.single().dueEpochDay)
        assertEquals(1, open.single().exerciseIndex)

        // Two exercises were added before it since the last answer.
        val unit = com.gleaped.italianlearning.content.CourseUnit(
            id = "u1", level = "A1", title = "U", objective = "", grammarFocus = "", remedialUnitIds = emptyList(), vocabulary = emptyList(),
            lessons = listOf(com.gleaped.italianlearning.content.Lesson("l1", "L", minutes = 5, exercises = listOf(gap("a"), gap("b"), gap("c"), gap("gap")))),
        )
        val (spot, exercise) = WeakSpots.resolve(open, mapOf("u1" to unit)).single()
        assertEquals(3, spot.exerciseIndex)
        assertEquals("gap", exercise.id)
    }

    @Test
    fun `the latest misses come first`() {
        val attempts = listOf(
            attempt(Verdict.WRONG, 105, index = 1),
            attempt(Verdict.WRONG, 100, index = 2),
        )
        assertEquals(listOf(1, 2), WeakSpots.due(attempts, 110).map { it.exerciseIndex })
        assertEquals(listOf(0, 3, 4), listOf(2, 3, 20).map { WeakSpots.shareOfMix(it, 8) })
    }

    // ---- typing slips

    @Test
    fun `one slip in a long word of a sentence is almost`() {
        val r = Grader.gradeTyped("Qui non si può parchegiare", listOf("Qui non si può parcheggiare."), allowSlip = true)
        assertEquals(Verdict.ALMOST, r.verdict)
        assertEquals(Grader.spellingNote("parcheggiare"), r.note)
    }

    @Test
    fun `swapped neighbours count as one slip`() {
        val r = Grader.gradeTyped("Domani andiamo al ristornate", listOf("Domani andiamo al ristorante"), allowSlip = true)
        assertEquals(Verdict.WRONG, r.verdict) // the swap is inside the protected ending
        val ok = Grader.gradeTyped("Domani andiamo al rsitorante", listOf("Domani andiamo al ristorante"), allowSlip = true)
        assertEquals(Verdict.ALMOST, ok.verdict)
    }

    @Test
    fun `a wrong ending is never excused`() {
        val answers = listOf("Penso che loro parlino troppo")
        assertEquals(Verdict.WRONG, Grader.gradeTyped("Penso che loro parlano troppo", answers, allowSlip = true).verdict)
    }

    @Test
    fun `short words, short answers and two slips stay wrong`() {
        assertEquals(Verdict.WRONG, Grader.gradeTyped("Io sano qui oggi", listOf("Io sono qui oggi"), allowSlip = true).verdict)
        assertEquals(Verdict.WRONG, Grader.gradeTyped("parchegiare", listOf("parcheggiare"), allowSlip = true).verdict)
        assertEquals(
            Verdict.WRONG,
            Grader.gradeTyped("Qui non si può parchegiare la machina", listOf("Qui non si può parcheggiare la macchina"), allowSlip = true).verdict,
        )
    }

    @Test
    fun `slips are not tolerated unless asked for`() {
        assertEquals(Verdict.WRONG, Grader.gradeTyped("Qui non si può parchegiare", listOf("Qui non si può parcheggiare")).verdict)
    }

    // ---- lesson checkpoint

    @Test
    fun `a checkpoint survives encoding`() {
        val c = LessonCheckpoint("b1-05", "b1-05-l1", 4, mapOf(0 to Verdict.CORRECT, 1 to null, 2 to Verdict.WRONG, 3 to Verdict.ALMOST))
        assertEquals(c, LessonCheckpointCodec.decode(LessonCheckpointCodec.encode(c)))
        val empty = LessonCheckpoint("b1-05", "b1-05-l1", 1, emptyMap())
        assertEquals(empty, LessonCheckpointCodec.decode(LessonCheckpointCodec.encode(empty)))
        val marks = c.copy(elapsedSeconds = 60, shares = mapOf(0 to 0.75, 3 to 0.5))
        assertEquals(marks, LessonCheckpointCodec.decode(LessonCheckpointCodec.encode(marks)))
        assertEquals(c, LessonCheckpointCodec.decode("b1-05\nb1-05-l1\n4\n0:C,1:-,2:W,3:A\n0"))
    }

    @Test
    fun `opening other lessons keeps the place in a paper and in the last five`() {
        fun at(id: String, seconds: Int = 0) = LessonCheckpoint("u", id, 3, mapOf(0 to Verdict.CORRECT), elapsedSeconds = seconds, savedDay = 20_000)
        var saved = LessonCheckpointCodec.put(emptyList(), at("paper", 900))
        for (i in 1..7) saved = LessonCheckpointCodec.put(saved, at("l$i"))
        assertEquals(listOf("l7", "l6", "l5", "l4", "l3", "paper"), saved.map { it.lessonId })
        assertEquals(saved, LessonCheckpointCodec.decodeAll(LessonCheckpointCodec.encodeAll(saved)))
        assertEquals("l4", LessonCheckpointCodec.put(saved, at("l4").copy(index = 5)).first().lessonId)
        assertEquals(5, LessonCheckpointCodec.remove(saved, "paper").size)
        // One lesson saved by an older version.
        assertEquals(listOf("b1-05-l1"), LessonCheckpointCodec.decodeAll("b1-05\nb1-05-l1\n2\n0:C").map { it.lessonId })
        assertTrue(LessonCheckpointCodec.decodeAll(null).isEmpty())
    }

    @Test
    fun `damaged checkpoint text is ignored`() {
        assertNull(LessonCheckpointCodec.decode(null))
        assertNull(LessonCheckpointCodec.decode(""))
        assertNull(LessonCheckpointCodec.decode("b1-05\nb1-05-l1\nx\n"))
        assertNull(LessonCheckpointCodec.decode("b1-05\nb1-05-l1\n2\n0:Z"))
    }
}
