package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.content.ContentParser
import com.gleaped.italianlearning.content.MinimalPairSay
import com.gleaped.italianlearning.content.Roleplay
import com.gleaped.italianlearning.content.Shadow
import com.gleaped.italianlearning.content.SpeakRepeat
import com.gleaped.italianlearning.content.SpeakRespond
import com.gleaped.italianlearning.content.SpeakingVoices
import com.gleaped.italianlearning.domain.conversation.Scenario
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.SpeakerGender
import kotlinx.serialization.json.Json
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Speaking items alternate between the woman's and the man's voice, about half each over the course. */
class SpeakingVoicesTest {
    private fun manVoice(e: Any): Boolean? = when (e) {
        is SpeakRepeat -> e.manVoice
        is Shadow -> e.manVoice
        is SpeakRespond -> e.manVoice
        is MinimalPairSay -> e.manVoice
        else -> null
    }

    @Test
    fun alternatesThroughTheUnit() {
        val unit = ContentParser.parseUnit(
            """{"id":"u-test","lessons":[
              {"id":"l1","exercises":[
                {"type":"speak_repeat","text":"Ciao"},
                {"type":"translate","source":"Hi","answers":["Ciao"]},
                {"type":"shadow","text":"Buongiorno"}]},
              {"id":"l2","exercises":[
                {"type":"speak_respond","prompt":"Come stai?"},
                {"type":"minimal_pair_say","words":["pala","palla"],"target":0}]}]}""",
        )
        val voices = unit.lessons.flatMap { it.exercises }.mapNotNull { manVoice(it) }
        val first = SpeakingVoices.start("u-test") == 1
        assertEquals(listOf(first, !first, first, !first), voices)
    }

    @Test
    fun courseIsAboutHalfAndHalf() {
        val dir = listOf(File("src/main/assets/course/units"), File("app/src/main/assets/course/units")).first { it.isDirectory }
        val voices = dir.listFiles { f -> f.extension == "json" }.orEmpty()
            .flatMap { f -> ContentParser.parseUnit(f.readText()).lessons.flatMap { it.exercises } }
            .mapNotNull { manVoice(it) }
        assertTrue(voices.size > 100)
        val share = voices.count { it }.toDouble() / voices.size
        assertTrue("man's share $share", share in 0.4..0.6)
    }

    /** "Sono arrivata" in the man's voice would teach the wrong ending. */
    @Test
    fun aGenderedLineIsSaidByThatVoice() {
        val dir = listOf(File("src/main/assets/course/units"), File("app/src/main/assets/course/units")).first { it.isDirectory }
        val wrong = dir.listFiles { f -> f.extension == "json" }.orEmpty().sorted()
            .flatMap { f -> ContentParser.parseUnit(f.readText()).lessons.flatMap { it.exercises } }
            .mapNotNull { e ->
                val said = when (e) {
                    is SpeakRespond -> e.modelAnswer
                    is SpeakRepeat -> e.text
                    is Shadow -> e.text
                    else -> null
                } ?: return@mapNotNull null
                val own = SpeakerGender.ownVoice(said) ?: return@mapNotNull null
                "${e.id}: $said".takeIf { (own == AudioKey.VOICE_SECOND) != manVoice(e) }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun conversationPartnersAreEvenlyWomenAndMen() {
        val dir = listOf(File("src/main/assets/conversations"), File("app/src/main/assets/conversations")).first { it.isDirectory }
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val voices = dir.listFiles { f -> f.extension == "json" }.orEmpty()
            .map { json.decodeFromString(Scenario.serializer(), it.readText()).partnerVoice }
        assertTrue(voices.all { it == "man" || it == "woman" })
        // Richard's rule: scenes stay evenly split between women and men partners (at most one apart).
        val women = voices.count { it == "woman" }
        val men = voices.size - women
        assertTrue("$women women and $men men partners: add or switch a scene to keep them even", kotlin.math.abs(women - men) <= 1)
    }

    @Test
    fun rolePlayPartnersAreEvenlyWomenAndMen() {
        val dir = listOf(File("src/main/assets/course/units"), File("app/src/main/assets/course/units")).first { it.isDirectory }
        val roleplays = dir.listFiles { f -> f.extension == "json" }.orEmpty()
            .flatMap { f -> ContentParser.parseUnit(f.readText()).lessons.flatMap { it.exercises } }
            .filterIsInstance<Roleplay>()
        assertTrue(roleplays.size > 50)
        val voices = roleplays.flatMap { listOf(it.partnerVoice) + it.turns.mapNotNull { t -> t.voice } }
        assertTrue("voices are woman or man: $voices", voices.all { it == "man" || it == "woman" })
        val women = roleplays.count { it.partnerVoice == "woman" }
        val men = roleplays.size - women
        assertTrue("$women women and $men men role-play partners: set partnerVoice to keep them even", kotlin.math.abs(women - men) <= 2)
    }

    @Test
    fun rolePlayTurnCanOverrideTheSceneVoice() {
        val unit = ContentParser.parseUnit(
            """{"id":"u-test","lessons":[{"id":"l1","exercises":[
              {"type":"roleplay","partnerVoice":"woman","turns":[
                {"speaker":"npc","text":"Ciao!"},
                {"speaker":"you","text":"Ciao!"},
                {"speaker":"npc","text":"Eccomi!","voice":"man"}]}]}]}""",
        )
        val rp = unit.lessons.single().exercises.single() as Roleplay
        assertEquals(listOf(false, true), rp.turns.filter { it.isNpc }.map { rp.manVoice(it) })
    }
}
