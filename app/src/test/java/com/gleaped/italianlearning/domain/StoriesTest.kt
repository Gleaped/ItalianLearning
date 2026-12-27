package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.life.MyStory
import com.gleaped.italianlearning.domain.life.Stories
import com.gleaped.italianlearning.domain.life.StoryHelp
import com.gleaped.italianlearning.domain.life.StoryLog
import com.gleaped.italianlearning.domain.life.Told
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.SpeakerGender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StoriesTest {
    private val book = Stories.parse(File("src/main/assets/life/stories.json").readText())
    private val story = MyStory("x", "X", "Ieri ho incontrato Marta alla stazione di Bologna. Pioveva. Abbiamo bevuto un caffè e parlato di vecchi amici.", dueDay = 10)

    @Test fun promptsAreComplete() {
        assertEquals(book.prompts.size, book.prompts.map { it.id }.toSet().size)
        StartLevel.LEVEL_ORDER.forEach { l -> assertTrue(l, book.prompts.count { it.level == l } >= 2) }
        book.prompts.forEach { p ->
            assertEquals(p.id, 4, p.points.size)
            assertTrue(p.id, p.example.split(" ").size in 35..150)
        }
    }

    /** Half the examples that show who is talking are a woman's and half a man's. */
    @Test fun bothVoicesTell() {
        val voices = book.prompts.mapNotNull { SpeakerGender.ownVoice(it.example) }.groupingBy { it }.eachCount().values
        assertTrue("$voices", voices.size == 2 && voices.max() - voices.min() <= 1)
    }

    @Test fun helpGoesAwayAndComesBack() {
        val once = Stories.told(story, Told.WELL, 10)
        assertEquals(StoryHelp.WORDS, Stories.help(once.stage))
        assertEquals(11, once.dueDay)
        assertEquals(once.stage, Stories.told(once, Told.NEARLY, 11).stage)
        assertEquals(StoryHelp.TEXT, Stories.help(Stories.told(once, Told.LOOKED, 11).stage))
        var s = story
        var day = 10L
        repeat(Stories.OWNED) { s = Stories.told(s, Told.WELL, day); day = s.dueDay }
        assertTrue(s.stage >= Stories.OWNED && Stories.help(s.stage) == StoryHelp.NONE)
        repeat(10) { s = Stories.told(s, Told.WELL, s.dueDay) }
        assertEquals("never more than two months", 60, Stories.told(s, Told.WELL, 0).dueDay)
    }

    @Test fun aNewTextIsLearnedAgain() {
        val known = story.copy(stage = 5, dueDay = 90)
        assertEquals(known, Stories.edited(known, known.text + " ", 20))
        assertEquals(StoryHelp.WORDS, Stories.help(Stories.edited(known, "Un altro testo.", 20).stage))
        assertEquals(20, Stories.edited(known, "Un altro testo.", 20).dueDay)
    }

    @Test fun cuesKeepTheOrderOfTheSentence() {
        val first = Stories.cues(story.text, StoryHelp.WORDS).first()
        assertTrue(first, "Marta" in first && "Bologna" in first)
        assertEquals("one word for each sentence", 3, Stories.cues(story.text, StoryHelp.THREAD).size)
        assertTrue(Stories.cues(story.text, StoryHelp.NONE).isEmpty())
    }

    @Test fun storiesAreKept() {
        val list = StoryLog.put(listOf(story), story.copy(id = "y"))
        assertEquals(list, StoryLog.decode(StoryLog.encode(list)))
        assertEquals(2, StoryLog.put(list, story.copy(text = "Nuovo")).size)
        assertTrue(StoryLog.decode("no").isEmpty())
    }
}
