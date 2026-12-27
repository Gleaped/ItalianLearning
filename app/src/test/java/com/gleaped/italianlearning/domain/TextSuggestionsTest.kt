package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.content.UnitRef
import com.gleaped.italianlearning.domain.coverage.KnownWords
import com.gleaped.italianlearning.domain.coverage.TextSuggestions
import com.gleaped.italianlearning.domain.profile.StartLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextSuggestionsTest {
    /** Letters-only words: the tokenizer ignores digits. */
    private fun word(prefix: String, i: Int) = prefix + ('a' + i / 26) + ('a' + i % 26)

    private val known = (0 until 100).map { word("k", it) }.toSet()

    private fun passage(unknown: Int) =
        (0 until (100 - unknown)).joinToString(" ") { word("k", it) } + " " + (0 until unknown).joinToString(" ") { word("x", it) }

    private fun unit(id: String, vararg unknownCounts: Int) = CourseUnit(
        id = id, level = "LET", title = id, objective = "", grammarFocus = "", remedialUnitIds = emptyList(),
        lessons = unknownCounts.mapIndexed { i, u -> Lesson("$id-l$i", "Testo $i", 8, listOf(Reading(passage = passage(u)))) },
        vocabulary = emptyList(),
    )

    private val course = Course(units = listOf(UnitRef("u1", "LET", 1, "u1"), UnitRef("u2", "LET", 2, "u2")))

    @Test
    fun picksTheTextClosestToThreePercentUnknown() {
        val units = mapOf("u1" to unit("u1", 20, 3), "u2" to unit("u2", 0, 12))
        val s = TextSuggestions.suggest(course, units, "LET", emptySet(), known)!!
        assertEquals("u1-l1", s.lessonId)
        assertEquals(97, s.percent)
    }

    @Test
    fun skipsFinishedLessonsAndFallsBackToTheEasiest() {
        val units = mapOf("u1" to unit("u1", 40, 30), "u2" to unit("u2", 50))
        val s = TextSuggestions.suggest(course, units, "LET", setOf("u1-l1"), known)!!
        assertEquals("u1-l0", s.lessonId)
    }

    @Test
    fun aTextOfTheLearnersLevelBeatsAMuchSimplerOne() {
        val levels = Course(units = listOf(UnitRef("u1", "LET", 1, "u1", module = "let-a1"), UnitRef("u2", "LET", 2, "u2", module = "let-b1")))
        val units = mapOf("u1" to unit("u1", 3), "u2" to unit("u2", 5))
        assertEquals("u1-l0", TextSuggestions.suggest(levels, units, "LET", emptySet(), KnownWords(known))!!.lessonId)
        assertEquals("u2-l0", TextSuggestions.suggest(levels, units, "LET", emptySet(), KnownWords(known), "B1")!!.lessonId)
        assertEquals("u1-l0", TextSuggestions.suggest(levels, units, "LET", emptySet(), KnownWords(known), "A1")!!.lessonId)
    }

    @Test
    fun nullWhenNothingLeft() {
        val units = mapOf("u1" to unit("u1", 3))
        assertNull(TextSuggestions.suggest(course, units, "LET", setOf("u1-l0"), known))
    }

    @Test
    fun theStoryIsNeverAmongTheTexts() {
        val a = "lib-r-storia-a1"
        val b = "lib-r-storia-b1"
        val story = Course(units = listOf(UnitRef(a, "LET", 1, a, module = "storia"), UnitRef(b, "LET", 2, b, module = "storia"), UnitRef("u3", "LET", 3, "u3", module = "let-b1")))
        val units = mapOf(a to unit(a, 9, 3), b to unit(b, 3, 3), "u3" to unit("u3", 5))
        fun next(vararg done: String) = TextSuggestions.suggest(story, units, "LET", done.toSet(), KnownWords(known), "B1")?.lessonId
        assertEquals("u3-l0", next())
        // Whoever joined it at B1 was once sent back to its first episode from here.
        assertEquals("u3-l0", next("$b-l0"))
        assertNull(next("$b-l0", "u3-l0"))
    }

    @Test
    fun whoeverStartsHigherJoinsTheStoryAtTheirLevel() {
        val parts = listOf("A1", "B1").mapIndexed { i, l -> UnitRef("lib-r-storia-${l.lowercase()}", "LET", i, l, module = "storia") }
        val story = Course(units = parts)
        val units = parts.associate { it.id to unit(it.id, 9, 3) }
        fun next(start: StartLevel, vararg done: String) =
            TextSuggestions.nextEpisode(story, units, done.toSet(), KnownWords(known), "B2", start)?.lessonId
        assertEquals("lib-r-storia-b1-l0", next(StartLevel.B1))
        assertEquals("lib-r-storia-a1-l0", next(StartLevel.A2))
        assertEquals("once begun, it goes on", "lib-r-storia-a1-l1", next(StartLevel.B1, "lib-r-storia-a1-l0"))
    }

    @Test
    fun theSecondStoryIsReadFromItsFirstPart() {
        val ids = listOf("lib-r-storia-a1", "lib-r-storia-b1", "lib-r-storia-b2", "lib-r-mossa-b1", "lib-r-mossa-b2")
        val stories = Course(units = ids.mapIndexed { i, id -> UnitRef(id, "LET", i, id, module = "storia") })
        val units = ids.associateWith { unit(it, 9, 3) }
        fun done(vararg parts: String) = parts.flatMap { listOf("$it-l0", "$it-l1") }.toSet()
        fun next(level: String, start: StartLevel, done: Set<String>) =
            TextSuggestions.nextEpisode(stories, units, done, KnownWords(known), level, start)?.lessonId
        // Whoever starts at B2 joins only the first story late.
        assertEquals("lib-r-storia-b2-l0", next("C1", StartLevel.B2, emptySet()))
        assertEquals("lib-r-mossa-b1-l0", next("C1", StartLevel.B2, done(ids[2])))
        // At B1 the first story stops before its B2 part, and the second is there meanwhile.
        val atB1 = done(ids[0], ids[1])
        assertEquals("lib-r-mossa-b1-l0", next("B1", StartLevel.A1, atB1))
        assertEquals("lib-r-mossa-b1-l0", TextSuggestions.episodeWaiting(stories, units, atB1, "B1")?.second?.id)
        // A part once begun is finished first, even when the other story could go on.
        assertEquals("lib-r-mossa-b1-l1", next("C1", StartLevel.A1, atB1 + "lib-r-mossa-b1-l0"))
        assertEquals("lib-r-mossa-b1-l1", TextSuggestions.episodeWaiting(stories, units, atB1 + "lib-r-mossa-b1-l0", "C1")?.second?.id)
        assertNull("nothing begun yet", TextSuggestions.episodeWaiting(stories, units, emptySet(), "B1"))
    }
}
