package com.example.reel_reps.ui.reveal

import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.game.RevealedFish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal val wrasse = Species(
    id = "labrus_mixtus",
    no = 17,
    name = "Cuckoo wrasse",
    scientific = "Labrus mixtus",
    water = Water.COAST,
    rarity = Rarity.RARE,
    typicalMm = 290,
    maxMm = 400,
    typicalBasis = TypicalBasis.PUBLISHED,
    habitat = Habitat.MARINE,
    about = "",
    sources = emptyList(),
    sprite = SpriteSpec(SpriteForm.cuckoo),
)

internal fun caught(
    id: Long = 1,
    source: CastSource = CastSource.SET,
    lengthMm: Int = 310,
    bestBeforeMm: Int? = null,
    shiny: Boolean = false,
    trophy: Boolean = false,
    fullRest: Boolean = false,
    water: Water = Water.COAST,
    species: Species = wrasse,
) = RevealedFish(
    FishCatchEntity(
        id = id, castId = id, speciesId = species.id, water = water, source = source, exerciseId = null,
        lengthMm = lengthMm, shiny = shiny, trophy = trophy, fullRest = fullRest, atMs = id, epochDay = 0,
        bestBeforeMm = bestBeforeMm, seen = false,
    ),
    species,
    caughtOn = null,
)

class RevealQueueTest {
    private val first = caught(1)
    private val walked = caught(2, CastSource.STEPS)
    private val second = caught(3)
    private val walkedToo = caught(4, CastSource.STEPS)
    private val all = RevealQueue().told(listOf(first, walked, second, walkedToo))

    @Test
    fun nothingUnseenShowsNothing() = assertNull(RevealQueue().next(workoutInProgress = false))

    @Test
    fun setCatchesComeOneByOneAndThenTheWholeHaul() {
        assertEquals(Reveal.OfCatch(first), all.next(false))
        val afterFirst = all.close(listOf(1))
        assertEquals(Reveal.OfCatch(second), afterFirst.next(false))
        val afterSecond = afterFirst.close(listOf(3))
        assertEquals(Reveal.OfHaul(listOf(walked, walkedToo)), afterSecond.next(false))
        assertNull(afterSecond.close(listOf(2, 4)).next(false))
    }

    @Test
    fun theHaulWaitsForTheEndOfAWorkoutAndACatchDoesNot() {
        assertEquals(Reveal.OfCatch(first), all.next(true))
        assertNull(all.close(listOf(1, 3)).next(true))
    }

    @Test
    fun aClosedOneStaysAwayUntilTheDatabaseHasMarkedIt() {
        val closed = all.close(listOf(1))
        // Another catch lands before the write had its turn.
        assertEquals(Reveal.OfCatch(second), closed.told(all.unseen + caught(5)).next(false))
        // It is marked, and so forgotten here.
        assertEquals(emptySet<Long>(), closed.told(listOf(walked, second, walkedToo)).closed)
    }
}

class RevealTextTest {
    @Test
    fun theBannerSaysTheBestNews() {
        assertEquals("New fish!", bannerText(caught()))
        assertEquals("Shiny!", bannerText(caught(shiny = true)))
        assertEquals("Caught!", bannerText(caught(bestBeforeMm = 350)))
    }

    @Test
    fun theResultIsOneOfThree() {
        assertEquals(ChipText("Journal No. 17", news = true), resultChip(caught()))
        assertEquals(ChipText("Your longest yet", news = true), resultChip(caught(bestBeforeMm = 309)))
        assertEquals(ChipText("Best is 31 cm"), resultChip(caught(bestBeforeMm = 310)))
        assertEquals(ChipText("Best is 35 cm"), resultChip(caught(bestBeforeMm = 350)))
    }

    @Test
    fun theChipsTellWhereAndWhat() {
        assertEquals(listOf("The Coast"), chips(caught()).map { it.text })
        assertEquals(
            listOf("The Open sea", "Full rest bonus", "Shiny stamp", "Trophy stamp"),
            chips(caught(water = Water.OPEN_SEA, fullRest = true, shiny = true, trophy = true)).map { it.text },
        )
        assertEquals(listOf("Blue Hollow"), chips(caught(water = Water.HIDDEN)).map { it.text })
    }

    @Test
    fun lengthsAreInCentimetres() {
        assertEquals(listOf("31", "32", "480", "7.4", "8", "0.6"), listOf(314, 315, 4_800, 74, 80, 6).map(::lengthNumber))
    }

    @Test
    fun anInventedOneSaysSo() {
        assertEquals("Labrus mixtus", secondName(wrasse))
        assertEquals("Invented creature", secondName(wrasse.copy(scientific = "invented", habitat = Habitat.INVENTED)))
    }

    @Test
    fun aFishOfTheHaulIsReadOut() {
        assertEquals("Cuckoo wrasse, 31 cm, new, shiny", haulFishText(caught(shiny = true)))
        assertEquals("Cuckoo wrasse, 31 cm", haulFishText(caught(bestBeforeMm = 350)))
    }
}
