package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.srs.Fsrs
import com.gleaped.italianlearning.domain.srs.Rating
import com.gleaped.italianlearning.domain.srs.SrsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsTest {
    private val today = 20_000L

    @Test
    fun firstReviewsFollowDefaultStability() {
        val good = Fsrs.review(SrsState(dueEpochDay = today), Rating.GOOD, today)
        assertEquals(4, good.intervalDays)
        assertEquals(1, good.repetitions)
        assertTrue(good.easiness < 0)
        val easy = Fsrs.review(SrsState(dueEpochDay = today), Rating.EASY, today)
        assertEquals(14, easy.intervalDays)
        val again = Fsrs.review(SrsState(dueEpochDay = today), Rating.AGAIN, today)
        assertEquals(1, again.intervalDays)
        assertEquals("nothing to forget yet", 0, again.lapses)
        assertEquals("missed again the same evening", again, Fsrs.review(again, Rating.GOOD, today))
        assertTrue(Fsrs.review(again, Rating.GOOD, today + 1).repetitions == 1)
    }

    @Test
    fun whatIsMostLikelyStillKnownComesFirst() {
        fun card(interval: Int, late: Int) = SrsState(easiness = -5.0, repetitions = 3, intervalDays = interval, dueEpochDay = today - late, lapses = 0)
        assertTrue(Fsrs.recallOn(card(60, 10), today) > Fsrs.recallOn(card(5, 10), today))
        assertEquals(1.0, Fsrs.recallOn(card(5, -5), today), 0.0001)
    }

    @Test
    fun intervalsGrowOnTimeGoodReviews() {
        var s = Fsrs.review(SrsState(dueEpochDay = today), Rating.GOOD, today)
        var day = today
        var previous = s.intervalDays
        repeat(3) {
            day = s.dueEpochDay
            s = Fsrs.review(s, Rating.GOOD, day)
            assertTrue("${s.intervalDays} > $previous", s.intervalDays > previous)
            previous = s.intervalDays
        }
    }

    @Test
    fun easyBeatsGoodBeatsHard() {
        val base = Fsrs.review(SrsState(dueEpochDay = today), Rating.GOOD, today)
        val due = base.dueEpochDay
        val hard = Fsrs.review(base, Rating.HARD, due).intervalDays
        val good = Fsrs.review(base, Rating.GOOD, due).intervalDays
        val easy = Fsrs.review(base, Rating.EASY, due).intervalDays
        assertTrue("$hard < $good", hard < good)
        assertTrue("$good < $easy", good < easy)
    }

    @Test
    fun forgettingComesBackTomorrowAndKeepsHistory() {
        var s = Fsrs.review(SrsState(dueEpochDay = today), Rating.GOOD, today)
        s = Fsrs.review(s, Rating.GOOD, s.dueEpochDay)
        val lapsed = Fsrs.review(s, Rating.AGAIN, s.dueEpochDay)
        assertEquals(0, lapsed.repetitions)
        assertEquals(s.dueEpochDay + 1, lapsed.dueEpochDay)
        assertTrue(lapsed.intervalDays < s.intervalDays)
        assertEquals(1, lapsed.lapses)
    }

    @Test
    fun aWordKnownForMonthsDoesNotStartFromZero() {
        val known = SrsState(easiness = -5.0, repetitions = 6, intervalDays = 120, dueEpochDay = today, lapses = 0)
        val lapsed = Fsrs.review(known, Rating.AGAIN, today)
        assertEquals(today + 1, lapsed.dueEpochDay)
        val back = Fsrs.review(lapsed, Rating.GOOD, today + 1)
        assertTrue("${back.intervalDays}", back.intervalDays in 7..30)
        // A word only just learned still starts close to the beginning.
        val young = Fsrs.review(known.copy(repetitions = 1, intervalDays = 3), Rating.AGAIN, today)
        assertTrue(Fsrs.review(young, Rating.GOOD, today + 1).intervalDays < back.intervalDays)
    }

    @Test
    fun passingAgainMinutesLaterStillComesBackTomorrow() {
        val known = SrsState(easiness = -5.0, repetitions = 6, intervalDays = 120, dueEpochDay = today, lapses = 0)
        val lapsed = Fsrs.review(known, Rating.AGAIN, today)
        assertEquals(today + 1, Fsrs.review(lapsed, Rating.EASY, today).dueEpochDay)
    }

    @Test
    fun lapsesRaiseDifficulty() {
        var s = Fsrs.review(SrsState(dueEpochDay = today), Rating.GOOD, today)
        val before = Fsrs.difficultyOf(s)
        repeat(3) { s = Fsrs.review(s, Rating.AGAIN, s.dueEpochDay) }
        assertTrue(Fsrs.difficultyOf(s) > before)
    }

    @Test
    fun legacyCardsCarryOver() {
        val legacy = SrsState(easiness = 2.5, repetitions = 4, intervalDays = 20, dueEpochDay = today)
        val next = Fsrs.review(legacy, Rating.GOOD, today)
        assertTrue(next.intervalDays > 20)
        assertTrue(next.easiness < 0)
    }

    @Test
    fun missingACardTwiceInOneEveningIsOneLapse() {
        val known = SrsState(easiness = -5.0, repetitions = 4, intervalDays = 30, dueEpochDay = today, lapses = 0)
        val once = Fsrs.review(known, Rating.AGAIN, today)
        val twice = Fsrs.review(once, Rating.AGAIN, today)
        assertEquals(once, twice)
        assertEquals(Fsrs.review(once, Rating.GOOD, today), Fsrs.review(twice, Rating.GOOD, today))
    }

    @Test
    fun intervalsAreCapped() {
        val s = Fsrs.review(SrsState(easiness = -3.0, repetitions = 9, intervalDays = 300, dueEpochDay = today), Rating.EASY, today)
        assertEquals(365, s.intervalDays)
    }

    @Test
    fun retrievabilityIsNinetyPercentAtStability() {
        assertEquals(0.9, Fsrs.retrievability(10.0, 10.0), 1e-9)
    }
}

class FsrsRetentionTest {
    @Test
    fun higherRetentionGivesShorterFirstIntervalsAndLowerGivesLonger() {
        val fresh = SrsState(dueEpochDay = 20_000L)
        val base = Fsrs.review(fresh, Rating.EASY, 20_000L, 0.9).intervalDays
        val high = Fsrs.review(fresh, Rating.EASY, 20_000L, 0.95).intervalDays
        val low = Fsrs.review(fresh, Rating.EASY, 20_000L, 0.8).intervalDays
        assertTrue("95% $high should be shorter than 90% $base", high < base)
        assertTrue("80% $low should be longer than 90% $base", low > base)
    }

    @Test
    fun scaleIsOneAtTheDefault() {
        assertEquals(1.0, Fsrs.intervalScale(0.9), 1e-9)
    }
}
