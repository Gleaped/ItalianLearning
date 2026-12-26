package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.life.Gap
import com.gleaped.italianlearning.domain.life.Gaps
import com.gleaped.italianlearning.domain.life.SentenceBank
import com.gleaped.italianlearning.domain.srs.CardKind
import com.gleaped.italianlearning.domain.srs.Cards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class SentenceBankTest {
    private fun first(query: String) = bank.find(query).joinToString(" / ") { it.italian.joinToString(" | ") }

    /** The things a visitor really wants to say, however they put them. */
    @Test fun findsWhatPeopleNeedToSay() {
        mapOf(
            "I'm running late" to "tardi",
            "it's not worth it" to "vale la pena",
            "I can't stand him" to "sopport",
            "do you want to grab a coffee?" to "Vuoi",
            "how long does it take to get there" to "ci vuole",
            "I'm looking forward to seeing you" to "Non vedo l'ora",
            "my phone is out of battery" to "batteria",
            "never mind" to "Non importa",
            "I feel like going out" to "va di uscire",
            "i was about to call you" to "chiam",
        ).forEach { (en, it) -> assertTrue("$en: ${first(en)}", it in first(en)) }
    }

    @Test fun saysNothingWhenItKnowsNothing() {
        assertTrue(bank.find("xyzzy plugh").isEmpty())
        assertTrue(bank.find("  ").isEmpty())
    }

    @Test fun shortFormsAreWrittenOut() {
        assertEquals(SentenceBank.words("I cannot do it"), SentenceBank.words("I can't do it"))
        assertEquals(SentenceBank.words("It is late"), SentenceBank.words("It’s late"))
    }

    @Test fun gapsAreKeptAndSolved() {
        val open = Gaps.put(emptyList(), Gap(1, " It's not my fault ", "", 5))
        assertTrue(open.single().open)
        val solved = Gaps.put(open, Gap(1, "It's not my fault", "Non è colpa mia.", 6))
        assertEquals("Non è colpa mia.", solved.single().italian)
        // Writing the same English down again does not lose the answer.
        assertEquals("Non è colpa mia.", Gaps.put(solved, Gap(9, "it's not my fault", "", 7)).single().italian)
        assertEquals(solved, Gaps.decode(Gaps.encode(solved)))
        assertEquals(CardKind.PRODUCE, Cards.kindOf(Gaps.cardId(solved.single())))
    }

    private companion object {
        val bank = SentenceBank(GZIPInputStream(File("src/main/assets/life/sentences.bin").inputStream()).readBytes().toString(Charsets.UTF_8))
    }
}
