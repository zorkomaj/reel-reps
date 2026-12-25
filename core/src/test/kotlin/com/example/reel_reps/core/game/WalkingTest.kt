package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkingTest {
    private val today = 20_000L

    private fun settle(
        read: Map<Long, Int>,
        known: Map<Long, StepDay> = emptyMap(),
        sinceDay: Long = today - 100,
    ): List<StepSettlement> = Walking.settle(read, known, today, sinceDay)

    private fun List<StepSettlement>.on(day: Long) = single { it.day.epochDay == day }

    private fun List<StepSettlement>.rows() = associate { it.day.epochDay to it.day }

    /** [count] days of [steps] each, the last one the day before [before]. */
    private fun history(steps: Int, count: Int, before: Long = today) =
        (1..count).associate { (before - it) to steps }

    @Test
    fun aDayPaysCastsBaitAndXpFromItsSteps() {
        val result = settle(mapOf(today to 9_000)).single()

        assertEquals(StepDay(today, 9_000, counts = true, castsMade = 3, baitEarned = 4, xp = 45), result.day)
        assertEquals(3, result.casts)
    }

    @Test
    fun aCastTakes2500StepsAndABait2000() {
        val below = settle(mapOf(today to 2_499)).single()
        val at = settle(mapOf(today to 2_500)).single()

        assertEquals(0, below.casts)
        assertEquals(1, below.day.baitEarned)
        assertEquals(1, at.casts)
        assertEquals(1, at.day.baitEarned)
    }

    @Test
    fun castsAndBaitAreCappedPerDayAndXpIsNot() {
        val result = settle(mapOf(today to 40_000)).single()

        assertEquals(GameConfig.Default.seaCastsPerDay, result.casts)
        assertEquals(GameConfig.Default.seaCastsPerDay, result.day.castsMade)
        assertEquals(5, result.day.baitEarned)
        assertEquals(200, result.day.xp)
    }

    @Test
    fun aDaySettledTwiceGivesNothingTwice() {
        val read = mapOf(today - 1 to 12_000, today to 9_000)
        val first = settle(read)

        val second = settle(read, first.rows())

        assertEquals(0, second.sumOf { it.casts })
        assertEquals(first.rows(), second.rows())
    }

    @Test
    fun aLaterReadingOfTheSameDayPaysOnlyTheDifference() {
        val morning = settle(mapOf(today to 4_500))

        val evening = settle(mapOf(today to 9_000), morning.rows()).single()

        assertEquals(2, evening.casts)
        assertEquals(3, evening.day.castsMade)
        assertEquals(4, evening.day.baitEarned)
        assertEquals(45, evening.day.xp)
    }

    @Test
    fun stepsCorrectedDownwardsAreStoredButTakeNothingBack() {
        val first = settle(mapOf(today to 9_000))

        val corrected = settle(mapOf(today to 3_000), first.rows()).single()

        assertEquals(StepDay(today, 3_000, counts = true, castsMade = 3, baitEarned = 4, xp = 45), corrected.day)
        assertEquals(0, corrected.casts)

        val again = settle(mapOf(today to 9_000), mapOf(today to corrected.day)).single()
        assertEquals(0, again.casts)
        assertEquals(4, again.day.baitEarned)
    }

    @Test
    fun aWeekAwayIsCaughtUpWithEachDaysOwnCap() {
        val read = (0L..7L).associate { (today - it) to 30_000 }

        val result = settle(read)

        assertEquals(8, result.size)
        assertTrue(result.all { it.day.counts && it.casts == GameConfig.Default.seaCastsPerDay && it.day.baitEarned == 5 })
    }

    @Test
    fun twentyDaysAwayPaysOnlyTheLastWeek() {
        val read = (0L..20L).associate { (today - it) to 10_000 }

        val result = settle(read)

        assertEquals(21, result.size)
        val old = result.filter { it.day.epochDay < today - 7 }
        assertEquals(13, old.size)
        assertTrue(old.none { it.day.counts })
        assertTrue(old.all { it.casts == 0 && it.day.castsMade == 0 && it.day.baitEarned == 0 && it.day.xp == 0 })
        assertTrue(old.all { it.day.steps == 10_000 })
        assertEquals(8 * GameConfig.Default.seaCastsPerDay, result.sumOf { it.casts })
    }

    @Test
    fun onTheFirstDayOnlyThatDayCounts() {
        val read = (0L..5L).associate { (today - it) to 10_000 }

        val result = settle(read, sinceDay = today)

        assertEquals(GameConfig.Default.seaCastsPerDay, result.sumOf { it.casts })
        assertTrue(result.on(today).day.counts)
        assertFalse(result.on(today - 1).day.counts)
        assertEquals(0, result.on(today - 1).day.baitEarned)
    }

    @Test
    fun stepsPaySinceTheFirstReadingButNeverSinceADayToCome() {
        assertEquals(today, Walking.sinceDay(null, today))
        assertEquals(today - 9, Walking.sinceDay(today - 9, today))
        assertEquals(today, Walking.sinceDay(today, today))
        assertEquals(today, Walking.sinceDay(today + 30, today))
    }

    /** What was read while the clock was ahead is stored, but has not been paid. */
    @Test
    fun aClockThatWasAheadPaysTodayOnceAndNoDayBefore() {
        val read = mapOf(today - 1 to 10_000, today to 10_000)
        val ahead = Walking.settle(read, emptyMap(), today + 30, Walking.sinceDay(null, today + 30))
        assertEquals(0, ahead.sumOf { it.casts })

        val since = Walking.sinceDay(today + 30, today)
        val first = settle(read, ahead.rows(), since)
        assertEquals(listOf(0, GameConfig.Default.seaCastsPerDay), first.map { it.casts })
        assertEquals(0, settle(read, first.rows(), since).sumOf { it.casts })
    }

    @Test
    fun aDayStoredAsCountingKeepsCounting() {
        val day = today - 10
        val stored = StepDay(day, 4_000, counts = true, castsMade = 1, baitEarned = 2, xp = 20)

        val result = settle(mapOf(day to 8_000), mapOf(day to stored)).single()

        assertEquals(StepDay(day, 8_000, counts = true, castsMade = 3, baitEarned = 4, xp = 40), result.day)
        assertEquals(2, result.casts)
    }

    @Test
    fun aDayStoredForTheAverageAloneNeverStartsToPayOnceItIsTooOld() {
        val day = today - 10
        val stored = StepDay(day, 4_000, counts = false, castsMade = 0, baitEarned = 0, xp = 0)

        val result = settle(mapOf(day to 8_000), mapOf(day to stored)).single()

        assertFalse(result.day.counts)
        assertEquals(0, result.casts)
    }

    @Test
    fun baitDoesNotCarryStepsFromOneDayToTheNext() {
        // 1,999 + 1,999 steps: more than one bait's worth, on two days of which each is short of one
        val result = settle(mapOf(today - 1 to 1_999, today to 1_999))

        assertEquals(0, result.sumOf { it.day.baitEarned })
        assertEquals(1, Walking.stepsToNextBait(1_999))
    }

    @Test
    fun stepsBeforeAccessWasGivenNeverCountTowardsBait() {
        val result = settle(mapOf(today - 1 to 10_000, today to 1_999), sinceDay = today)

        assertEquals(0, result.sumOf { it.day.baitEarned })
    }

    @Test
    fun daysComeBackOldestFirstWhateverOrderTheyWereReadIn() {
        val days = listOf(today, today - 3, today - 1, today - 2)
        val read = LinkedHashMap<Long, Int>().apply { days.forEach { put(it, 5_000) } }
        val ordered = settle(read.toSortedMap())

        val result = settle(read)

        assertEquals(days.sorted(), result.map { it.day.epochDay })
        assertEquals(ordered, result)
    }

    @Test
    fun aDayAfterTodayIsLeftAlone() {
        val result = settle(mapOf(today + 1 to 10_000, today to 4_000))

        assertEquals(listOf(today), result.map { it.day.epochDay })
    }

    @Test
    fun noReadingSettlesNothing() {
        val stored = StepDay(today, 9_000, counts = true, castsMade = 2, baitEarned = 4, xp = 45)

        assertTrue(settle(emptyMap(), mapOf(today to stored)).isEmpty())
    }

    @Test
    fun zeroAndNegativeStepsPayNothing() {
        val result = settle(mapOf(today - 1 to 0, today to -500))

        assertEquals(StepDay(today - 1, 0, counts = true, castsMade = 0, baitEarned = 0, xp = 0), result[0].day)
        assertEquals(StepDay(today, 0, counts = true, castsMade = 0, baitEarned = 0, xp = 0), result[1].day)
        assertEquals(0, result.sumOf { it.casts })
    }

    @Test
    fun aFinishedDayIsComparedWithTheAverageOfTheDaysBeforeIt() {
        val day = today - 1
        fun outcome(steps: Int) = settle(history(10_000, 10, before = day) + (day to steps)).on(day).outcome

        assertEquals(Outcome.BEAT, outcome(11_001))
        assertEquals(Outcome.MATCHED, outcome(11_000))
        assertEquals(Outcome.MATCHED, outcome(9_000))
        assertEquals(Outcome.BELOW, outcome(8_999))
    }

    @Test
    fun todayIsNeverBelow() {
        val before = history(10_000, 10)

        assertEquals(Outcome.MATCHED, settle(before + (today to 100)).on(today).outcome)
        assertEquals(Outcome.BEAT, settle(before + (today to 11_001)).on(today).outcome)
    }

    @Test
    fun fewerThanSevenKnownDaysGivesMatched() {
        val day = today - 1

        val six = settle(history(1_000, 6, before = day) + (day to 20_000)).on(day)
        val seven = settle(history(1_000, 7, before = day) + (day to 20_000)).on(day)

        assertEquals(Outcome.MATCHED, six.outcome)
        assertEquals(Outcome.BEAT, seven.outcome)
    }

    @Test
    fun theAverageLooksBackTwentyEightDaysAndOverKnownDaysOnly() {
        val day = today - 1
        // seven days at 10,000 spread over the window, the rest unknown; a huge day just outside it
        val window = (1L..7L).associate { (day - it * 4) to 10_000 }
        val read = window + ((day - 29) to 1_000_000) + (day to 11_001)

        assertEquals(Outcome.BEAT, settle(read).on(day).outcome)
    }

    @Test
    fun theAverageUsesStoredDaysAndANewReadingReplacesThem() {
        val day = today - 1
        val stored = history(10_000, 10, before = day).mapValues { (d, s) -> StepDay(d, s, false, 0, 0, 0) }

        assertEquals(Outcome.BEAT, settle(mapOf(day to 11_001), stored).single().outcome)

        val corrected = history(20_000, 10, before = day) + (day to 11_001)
        assertEquals(Outcome.BELOW, settle(corrected, stored).on(day).outcome)
    }

    @Test
    fun walkingIsNeverARecord() {
        val read = history(100, 27) + (today to 100_000)

        val result = settle(read)

        result.forEach { assertNotEquals(Outcome.RECORD, it.outcome) }
        assertEquals(Outcome.BEAT, result.on(today).outcome)
    }

    @Test
    fun stepsToNextBaitCountsWithinTheDay() {
        assertEquals(2_000, Walking.stepsToNextBait(0))
        assertEquals(70, Walking.stepsToNextBait(1_930))
        assertEquals(2_000, Walking.stepsToNextBait(2_000))
        assertEquals(1, Walking.stepsToNextBait(9_999))
        assertEquals(2_000, Walking.stepsToNextBait(-10))
    }

    @Test
    fun thereIsNoNextBaitOnceTheDaysBaitIsAllEarned() {
        assertEquals(0, Walking.stepsToNextBait(10_000))
        assertEquals(0, Walking.stepsToNextBait(25_000))
    }
}
