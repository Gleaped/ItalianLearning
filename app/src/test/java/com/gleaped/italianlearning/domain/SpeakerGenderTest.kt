package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.domain.speech.SpeakableText
import com.gleaped.italianlearning.domain.speech.SpeakerGender
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerGenderTest {
    private val woman = AudioKey.VOICE_MAIN
    private val man = AudioKey.VOICE_SECOND

    @Test
    fun aNameTellsWhoIsTalking() {
        assertEquals(woman, SpeakerGender.ownVoice("Buongiorno, mi chiamo Elisa."))
        assertEquals(man, SpeakerGender.ownVoice("Ciao, sono Luca!"))
        assertEquals(man, SpeakerGender.ownVoice("Mi chiamo Davide Rossi."))
        assertEquals(woman, SpeakerGender.ownVoice("Sono Irene, piacere."))
        assertNull(SpeakerGender.ownVoice("Sono Rossi, come il colore."))
        assertNull(SpeakerGender.ownVoice("I miei amici sono Anna e Paolo."))
    }

    @Test
    fun aParticipleTellsWhoIsTalkingUnlessBothAppear() {
        assertEquals(woman, SpeakerGender.ownVoice("Ieri sono andata al mare."))
        assertEquals(man, SpeakerGender.ownVoice("Non sono mai stato a Roma."))
        assertEquals(man, SpeakerGender.ownVoice("Ero così stanco che dormivo in piedi."))
        assertNull(SpeakerGender.ownVoice("Sono andati via."))
        assertNull(SpeakerGender.ownVoice("Il treno è partito."))
        assertNull(SpeakerGender.ownVoice("Sono stata io, sono stato io."))
    }

    @Test
    fun aLineThatShowsTheSpeakerGetsThatVoice() {
        assertEquals(woman, AudioKey.autoVoice("Mi  chiamo Elisa."))
        assertEquals(man, AudioKey.autoVoice("Sono arrivato in ritardo."))
    }

    @Test
    fun theFirstCueDecidesWhoStartsADialogue() {
        fun manStarts(text: String) = SpeakerGender.startsSecond(SpeakableText.dialogueTurns(text))
        assertTrue(manStarts("Signora Bruni, com'è la sua giornata? — Comincia presto."))
        assertTrue(manStarts("Oggi parliamo con la dottoressa Ferri. — Buonasera."))
        assertFalse(manStarts("Buongiorno, dottore. — Capisco. Ha tosse?"))
        assertTrue(manStarts("Una camera, per favore. — Sì, signor Verdi: la duecentodieci."))
        assertFalse(manStarts("Il cortile piace alla signora del secondo piano. — Va bene."))
        assertFalse(manStarts("Come va? — Bene, grazie."))
    }

    /** In every recording with two people, no turn is read by a voice its own words rule out. */
    @Test
    fun courseDialoguesGiveEachSpeakerTheirVoice() {
        val units = listOf(File("src/main/assets/course/units"), File("app/src/main/assets/course/units")).first { it.isDirectory }
        val wrong = units.listFiles { f -> f.extension == "json" }.orEmpty().flatMap { recordings(Json.parseToJsonElement(it.readText())) }
            .distinct().flatMap { text ->
                val turns = SpeakableText.dialogueTurns(text)
                val second = SpeakerGender.startsSecond(turns)
                if (turns.size < 2) emptyList() else turns.filterIndexed { i, turn ->
                    SpeakerGender.ownVoice(turn)?.let { it != AudioKey.voiceForTurn(i, second) } ?: false
                }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    private fun recordings(e: JsonElement): List<String> = when (e) {
        is JsonObject -> listOfNotNull((e["audioText"] as? JsonPrimitive)?.content) + e.values.flatMap(::recordings)
        is JsonArray -> e.flatMap(::recordings)
        else -> emptyList()
    }
}
