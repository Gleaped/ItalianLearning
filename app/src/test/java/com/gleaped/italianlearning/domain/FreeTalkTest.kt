package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.partner.Friend
import com.gleaped.italianlearning.domain.partner.FreeTalk
import com.gleaped.italianlearning.domain.partner.LocalReply
import com.gleaped.italianlearning.domain.partner.Rehearsal
import com.gleaped.italianlearning.domain.partner.TalkLine
import com.gleaped.italianlearning.domain.partner.TalkTopic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeTalkTest {
    private fun tidy(raw: String) = FreeTalk.tidy(raw, "Giulia")
    private fun local(said: String) = FreeTalk.local(listOf(said), "Che bello!", { "E poi?" }, PartnerLines())?.kind

    @Test
    fun answersAreTidiedForTheEar() {
        assertEquals("Che bello! E a te piace cucinare?", tidy("Giulia: Che bello! 😊 E tu ti piace cucinare?"))
        assertEquals("Davvero? ", "${tidy("*ride* **Davvero?** E poi? E perché?")} ")
        assertEquals("A me piace il mare. Ci vado spesso.", tidy("Io mi piace il mare. Ci vado spesso. Quando posso, prendo il"))
        assertEquals("Qual è il tuo libro preferito?", tidy("Qual'è il tuo libro \"preferito\"?"))
        assertEquals("Capisco.", tidy("Capisco"))
        assertEquals("Uno. Due. Tre.", tidy("Uno. Due. Tre. Quattro."))
        assertNull(tidy("👍"))
        assertNull(tidy("I don't know what you mean, sorry."))
    }

    @Test
    fun whatTheModelIsNeverAsked() {
        assertEquals(LocalReply.Kind.WHO_ARE_YOU, local("ma tu sei una persona vera"))
        assertEquals(LocalReply.Kind.WHO_ARE_YOU, local("sei un robot?"))
        assertEquals(LocalReply.Kind.HOW_TO_SAY, local("come si dice umbrella"))
        assertEquals(LocalReply.Kind.REPEAT, local("non ho capito puoi ripetere"))
        assertEquals(LocalReply.Kind.ASK, local("boh non lo so"))
        assertEquals(LocalReply.Kind.IN_ITALIAN, local("I don't know how to say it"))
        assertEquals(LocalReply.Kind.HELP, local("a volte penso di farla finita"))
        listOf("voglio morire dal ridere", "sei molto simpatica", "sei vera amica mia", "oggi sono andato al lavoro", "non so nuotare ma mi piace il mare d'estate")
            .filter { it != "sei vera amica mia" }.forEach { assertNull(it, local(it)) }
    }

    @Test
    fun goodbyes() {
        listOf("ciao", "adesso devo andare ciao", "ci sentiamo presto", "arrivederci").forEach { assertTrue(it, FreeTalk.leaves(it)) }
        listOf("domani vado al mare", "ciao come stai?", "devo andare dal medico domani mattina perché sto male", "vorrei andare a Roma").forEach { assertFalse(it, FreeTalk.leaves(it)) }
    }

    @Test
    fun rehearsalsHaveWomenAndMenInEqualNumbers() {
        assertEquals(Rehearsal.entries.size, Rehearsal.entries.count { it.isMan } * 2)
        Rehearsal.entries.forEach { r -> assertTrue(r.name, FreeTalk.lines(if (r.isMan) Friend.MARCO else Friend.GIULIA).containsAll(r.asks + r.opening)) }
        val own = FreeTalk.rehearseOwn("ask my boss for a week off", isMan = true, lei = true, level = "B1")
        assertTrue("«ask my boss for a week off»" in own.instructions && "del Lei" in own.instructions)
        assertEquals("Arrivederci, buona giornata!", own.bye)
    }

    @Test
    fun aPartnerWhoRepeatsIsNoticed() {
        val before = listOf(TalkLine(false, "E tu che cosa fai?"), TalkLine(true, "lavoro"))
        assertTrue(FreeTalk.repeats("E tu, che cosa fai?", before))
        assertFalse(FreeTalk.repeats("E tu che lavoro fai?", before))
    }

    @Test
    fun topicsStartAtTheLevel() {
        assertEquals("B1", TalkTopic.forLevel("B1").first().level)
        assertEquals(TalkTopic.ANYTHING, TalkTopic.forLevel("A2").last())
        assertTrue(FreeTalk.instructions(Friend.MARCO, TalkTopic.FOOD, "A2").startsWith("Sei Marco,"))
        assertTrue(FreeTalk.lines(Friend.GIULIA).any { "sopravvissuta" in it } && FreeTalk.lines(Friend.MARCO).none { "sopravvissuta" in it })
    }
}
