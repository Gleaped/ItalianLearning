package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.life.ADue
import com.gleaped.italianlearning.domain.profile.StartLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ADueTest {
    private val book = ADue.parse(File("src/main/assets/life/adue.json").readText())

    @Test fun everyGameHasCardsForEverybody() {
        assertTrue(book.guest.isNotBlank())
        book.games.forEach { g ->
            assertEquals(g.id, g.cards.size, g.cards.map { it.text }.toSet().size)
            assertTrue(g.id, g.cards.all { it.level in StartLevel.LEVEL_ORDER })
            // The one who may not see the card has three words to listen for.
            assertTrue(g.id, g.cards.all { it.never.size == if (g.hidden) 3 else 0 })
        }
    }

    @Test fun theLearnersOwnLevelComesFirst() {
        val game = book.games.first()
        for (level in StartLevel.LEVEL_ORDER) {
            val dealt = ADue.deal(game, level, Random(1))
            assertEquals(game.cards.toSet(), dealt.toSet())
            assertEquals(level, dealt.first().level)
        }
        assertTrue(ADue.deal(game, "B1", Random(1)) != ADue.deal(game, "B1", Random(2)))
    }
}
