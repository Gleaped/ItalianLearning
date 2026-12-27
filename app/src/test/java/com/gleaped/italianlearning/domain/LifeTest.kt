package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.CourseLoader
import com.gleaped.italianlearning.domain.life.Life
import com.gleaped.italianlearning.domain.life.LifeLog
import com.gleaped.italianlearning.domain.life.LifeStage
import com.gleaped.italianlearning.domain.life.Lived
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LifeTest {
    private val assets = File("src/main/assets")
    private val book = Life.parse(File(assets, "life/moments.json").readText())
    private val content = runBlocking { CourseLoader(readText = { File(assets, it).readText() }).all() }

    private fun steps(
        done: Set<String> = emptySet(),
        played: Set<String> = emptySet(),
        lived: List<Lived> = emptyList(),
        start: StartLevel = StartLevel.A1,
    ) = Life.steps(book, content.units, { u -> content.units[u]!!.lessons.all { it.id in done } }, { it in done }, played, lived, start)

    @Test fun everyMomentLeadsSomewhere() {
        assertEquals(28, book.moments.map { it.id }.toSet().size)
        val shown = steps()
        book.moments.zip(shown).forEach { (m, step) ->
            assertEquals("${m.id}: a need that is not in the course", m.needs.size, step.needs.size)
            assertTrue("${m.id}: no scene ${m.scene}", File(assets, "conversations/${m.scene}.json").isFile)
            assertEquals(m.id, 3, m.phrases.size)
            assertTrue(m.id, m.english.isNotBlank() && m.inItaly.en.isNotBlank() && m.anywhere.en.isNotBlank())
        }
        assertEquals("each scene rehearses one moment", 28, book.moments.map { it.scene }.toSet().size)
    }

    /** Nothing a moment needs comes from a later level than the moment itself. */
    @Test fun needsFitTheLevel() = book.moments.forEach { m ->
        val top = StartLevel.LEVEL_ORDER.indexOf(m.level)
        m.needs.forEach { id ->
            val unit = content.units[id] ?: content.units.getValue(id.substringBeforeLast("-l"))
            assertTrue("${m.id}: $id is ${unit.level}", StartLevel.LEVEL_ORDER.indexOf(unit.level) <= top)
        }
    }

    /** The learner is whoever reads it, so no story or line may show a man or a woman. */
    @Test fun nobodyIsTold() = book.moments.forEach { m ->
        (m.phrases.map { it.it } + m.story + m.letter!!.it).forEach { text ->
            val own = Regex("\\b(sono|ero|sarei|fossi|mi sento|mi sono)( già| appena| molto| davvero)? \\p{L}+(ato|uto|ito|ata|uta|ita|anco|anca|ento|enta)\\b", RegexOption.IGNORE_CASE).find(text)
            assertEquals("${m.id}: $text", null, own?.value)
        }
    }

    @Test fun theLetterTurnsIntoItalian() {
        fun open(start: StartLevel) = Life.letter(book, steps(start = start)).count { it.open }
        assertEquals(30, Life.letter(book, steps()).size)
        assertEquals("only its first and last lines for a beginner", 2, open(StartLevel.A1))
        assertEquals(12, open(StartLevel.B1))
        assertEquals("what has been lived is always open", true, Life.letter(book, steps(lived = listOf(Lived("ironia", 1)))).first { it.moment?.id == "ironia" }.open)
    }

    @Test fun stagesFollowWhatWasDone() {
        val first = book.moments.first()
        assertEquals(LifeStage.AHEAD, steps().first().stage)
        val lessons = first.needs.flatMap { id -> content.units[id]?.lessons?.map { it.id } ?: listOf(id) }.toSet()
        assertEquals(LifeStage.READY, steps(done = lessons).first().stage)
        assertEquals(LifeStage.REHEARSED, steps(played = setOf(first.scene)).first().stage)
        assertEquals(LifeStage.LIVED, steps(lived = listOf(Lived(first.id, 1))).first().stage)
    }

    @Test fun whoStartsAtB1IsNotSentBackToTheBar() {
        val all = steps(start = StartLevel.B1)
        assertTrue(all.filter { it.moment.level in setOf("A1", "A2") }.all { it.stage == LifeStage.READY })
        assertEquals("B1", Life.next(all, StartLevel.B1)?.moment?.level)
        assertEquals("bar", Life.next(steps(), StartLevel.A1)?.moment?.id)
    }

    @Test fun livedMomentsAreKept() {
        val once = LifeLog.add(emptyList(), Lived("bar", 10, "  Ho ordinato! "))
        assertEquals("Ho ordinato!", once.single().note)
        val twice = LifeLog.add(once, Lived("bar", 20, "Di nuovo"))
        assertEquals(listOf(Lived("bar", 10, "Di nuovo")), LifeLog.decode(LifeLog.encode(twice)))
        assertTrue(LifeLog.remove(twice, "bar").isEmpty())
        assertTrue(LifeLog.decode("{broken").isEmpty())
    }
}
