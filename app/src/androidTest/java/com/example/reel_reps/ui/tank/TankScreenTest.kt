package com.example.reel_reps.ui.tank

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.reel_reps.core.game.TankRules
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.sprite.Fin
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Tone
import com.example.reel_reps.data.game.TankRepository
import com.example.reel_reps.ui.PageTest
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.shell.TankPickerPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BASS_IN_TANK = "European seabass, 35 cm"
private const val BREAM_IN_TANK = "Gilthead seabream, 35 cm"

/** The aquarium and its picker in the real shell, with catches written straight to the tables. */
class TankScreenTest : PageTest() {
    private fun openTank() {
        show(null, Dest.AQUARIUM)
        waitForSign("Aquarium")
        waitFor(hasContentDescription("Empty place", substring = true) or hasText("Change favourites"))
    }

    private fun openPicker(place: Int) {
        show(TankPickerPage(place), Dest.AQUARIUM)
        waitForSign("Pick a fish")
    }

    private fun placed() = runBlocking { container.placed() }

    /** The catches the picker offers, from the top. */
    private fun offered(): List<String> {
        val row = SemanticsMatcher("puts a fish in") {
            it.config.getOrNull(SemanticsActions.OnClick)?.label == "Put in the tank"
        }
        return compose.onAllNodes(row).fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.top }
            .map { it.config[SemanticsProperties.ContentDescription].single() }
    }

    private fun inPicker(description: String) = "$description, $CAUGHT_ON"

    @Test
    fun anEmptyTankInvitesToFillItsFourPlaces() {
        openTank()
        waitFor(hasText("0 of 4 places"))
        for (place in 1..4) assertAtLeast48dp(button("Empty place $place"))
        assertEquals("nothing to change yet", 0, count(hasText("Change favourites")))

        tap("Empty place 1")
        waitForSign("Pick a fish")
        waitFor(hasText("No fish yet. Every finished set is a cast."))
        goBack()
        waitForSign("Aquarium")
        assertEquals(emptyList<Pair<Int, Long>>(), placed())
    }

    @Test
    fun aCaughtFishGoesIntoTheChosenPlace() {
        val bass = runBlocking { container.catchFish(BASS) }
        openTank()
        tap("Empty place 2")
        waitFor(hasContentDescription(inPicker(BASS_IN_TANK)))
        tap(inPicker(BASS_IN_TANK))

        waitForSign("Aquarium")
        waitFor(hasText("1 of 4 places"))
        assertEquals(1, count(hasContentDescription(BASS_IN_TANK) and hasClickAction()))
        assertEquals(0, count(hasContentDescription("Empty place 2")))
        assertEquals(3, count(hasContentDescription("Empty place", substring = true)))
        assertEquals(listOf(1 to bass), placed())
    }

    @Test
    fun aDoubleTapOnAFishLeavesOnlyThePicker() {
        val bass = runBlocking { container.catchFish(BASS) }
        openTank()
        tap("Empty place 1")
        waitFor(hasContentDescription(inPicker(BASS_IN_TANK)))
        doubleTap(inPicker(BASS_IN_TANK))
        waitForSign("Aquarium")
        waitFor(hasText("1 of 4 places"))
        assertEquals(listOf(0 to bass), placed())
    }

    /** Single catches are chosen, not species: another one of the same species is still offered. */
    @Test
    fun thePickerOffersTheCatchesOutsideTheTankNewestFirst() {
        runBlocking {
            container.tank.put(0, container.catchFish(BASS))
            container.catchFish(BASS, lengthMm = 420)
            container.catchFish(BREAM, shiny = true, trophy = true)
            container.catchFish(UNKNOWN)
        }
        openPicker(place = 1)
        waitUntil { offered().isNotEmpty() }
        assertEquals(
            listOf(inPicker("$BREAM_IN_TANK, shiny, trophy"), inPicker("European seabass, 42 cm")),
            offered(),
        )
    }

    /** The star stands at the right end of the row, where a plain catch has nothing. */
    @Test
    fun onlyAShinyCatchHasAStar() {
        runBlocking {
            container.catchFish(BASS)
            container.catchFish(BREAM, shiny = true)
        }
        openPicker(place = 0)
        waitUntil { offered().size == 2 }

        fun yellowAtTheEnd(description: String): Int {
            val image = button(inPicker(description)).captureToImage()
            val pixels = IntArray(image.width * image.height).also { image.readPixels(it) }
            return pixels.filterIndexed { i, argb ->
                i % image.width > image.width * 7 / 8 && argb == Pal.yellow.toArgb()
            }.size
        }
        assertTrue("no star", yellowAtTheEnd("$BREAM_IN_TANK, shiny") > 0)
        assertEquals("a star on a plain one", 0, yellowAtTheEnd(BASS_IN_TANK))
    }

    @Test
    fun thePickerCanShowOneWaterOnly() {
        runBlocking {
            container.catchFish(BASS)
            container.catchFish(CLOWNFISH, lengthMm = 80, water = Water.REEF)
        }
        openPicker(place = 0)
        waitUntil { offered().size == 2 }
        assertEquals("a water without a catch", 0, count(hasText("Lake")))
        tap("Reef")
        waitUntil { offered() == listOf(inPicker("Clown anemonefish, 8 cm")) }
        tap("All")
        waitUntil { offered().size == 2 }
    }

    @Test
    fun saysWhenAllFishAreInTheTank() {
        runBlocking { container.tank.put(0, container.catchFish(BASS)) }
        openPicker(place = 1)
        waitFor(hasText("All your fish are in the tank already."))
    }

    @Test
    fun changeFavouritesLeadsToSwappingAFish() {
        val (bass, bream) = runBlocking {
            (container.catchFish(BASS) to container.catchFish(BREAM)).also { container.tank.put(0, it.first) }
        }
        openTank()
        waitFor(hasText("drawn to scale"))
        button("Change favourites").performScrollTo().performClick()
        waitFor(hasText("tap one to change"))
        tap(BASS_IN_TANK)

        waitForSign("Pick a fish")
        waitFor(hasContentDescription(inPicker(BASS_IN_TANK)))
        assertEquals("the list comes after Swap", emptyList<String>(), offered())
        tap("Swap")
        waitUntil { offered() == listOf(inPicker(BREAM_IN_TANK)) }
        tap(inPicker(BREAM_IN_TANK))

        waitForSign("Aquarium")
        waitFor(hasContentDescription(BREAM_IN_TANK))
        assertEquals(0, count(hasContentDescription(BASS_IN_TANK)))
        assertEquals(1, count(hasText("1 of 4 places")))
        assertEquals("changing is over", 1, count(hasText("drawn to scale")))
        assertEquals(listOf(0 to bream), placed())

        tap("Empty place 2")
        waitUntil { offered() == listOf(inPicker(BASS_IN_TANK)) }
        tap(inPicker(BASS_IN_TANK))
        waitFor(hasText("2 of 4 places"))
        assertEquals("the one swapped out can come back", listOf(0 to bream, 1 to bass), placed())
    }

    @Test
    fun aFishTakenOutLeavesAnEmptyPlaceAndIsStillCaught() {
        runBlocking { container.tank.put(0, container.catchFish(BASS)) }
        openTank()
        button("Change favourites").performScrollTo().performClick()
        waitFor(hasText("tap one to change"))
        tap(BASS_IN_TANK)
        waitFor(hasText("Take out"))
        tap("Take out")

        waitForSign("Aquarium")
        waitFor(hasText("0 of 4 places"))
        assertEquals(0, count(hasText("Change favourites")))
        assertEquals(emptyList<Pair<Int, Long>>(), placed())

        tap("Empty place 1")
        waitUntil { offered() == listOf(inPicker(BASS_IN_TANK)) }
    }

    @Test
    fun doneEndsChangingWithoutAChange() {
        val bass = runBlocking { container.catchFish(BASS).also { container.tank.put(0, it) } }
        openTank()
        button("Change favourites").performScrollTo().performClick()
        waitFor(hasText("tap one to change"))
        tap("Done")
        waitFor(hasText("drawn to scale"))
        assertEquals(listOf(0 to bass), placed())
    }

    /** Only the water is limited to twelve at once: the places go on, up to the 24 of the rules. */
    @Test
    fun aThirteenthFishGetsItsPlace() {
        val species = runBlocking { container.rosterAssets.roster() }.species
        val count = generateSequence(1) { it + 1 }.first { TankRules.places(it) == 13 }
        runBlocking {
            val catches = species.take(count).map { container.catchFish(it.id, water = it.water) }
            catches.take(12).forEachIndexed { place, id -> container.tank.put(place, id) }
            container.catchFish(BASS, lengthMm = 777)
        }
        openTank()
        waitFor(hasText("12 of 13 places"))
        button("Empty place 13").performScrollTo().performClick()
        waitUntil { offered().firstOrNull() == inPicker("European seabass, 78 cm") }
        tap(inPicker("European seabass, 78 cm"))

        waitFor(hasText("13 of 13 places"))
        assertEquals("no place is left", 0, count(hasContentDescription("Empty place", substring = true)))
        button("European seabass, 78 cm").performScrollTo().assertExists()
        assertEquals((0..12).toList(), placed().map { it.first })
    }

    @Test
    fun theTankIsTheSameAfterLeavingIt() {
        runBlocking { container.tank.put(2, container.catchFish(BASS)) }
        openTank()
        waitFor(hasContentDescription(BASS_IN_TANK))
        compose.onNode(hasText("Records") and hasClickAction()).performClick()
        waitForSign("Records")
        assertEquals(0, count(hasContentDescription(BASS_IN_TANK)))
        compose.onNode(hasText("Aquarium") and hasClickAction()).performClick()
        waitForSign("Aquarium")
        waitFor(hasContentDescription(BASS_IN_TANK))
        assertEquals(1, count(hasText("1 of 4 places")))
        assertEquals(0, count(hasContentDescription("Empty place 3")))
    }

    @Test
    fun aFishTheRosterDoesNotKnowLeavesItsPlaceEmpty() {
        val bream = runBlocking {
            container.tank.put(0, container.catchFish(UNKNOWN))
            container.tank.put(1, container.catchFish(BASS))
            container.catchFish(BREAM)
        }
        openTank()
        waitFor(hasText("1 of 4 places"))
        assertEquals(1, count(hasContentDescription(BASS_IN_TANK)))
        tap("Empty place 1")
        waitUntil { offered() == listOf(inPicker(BREAM_IN_TANK)) }
        tap(inPicker(BREAM_IN_TANK))
        waitFor(hasText("2 of 4 places"))
        assertEquals(0 to bream, placed().first())
    }

    /** A roster entry that the generator cannot draw costs its picture, and no screen. */
    @Test
    fun aFishThatCannotBeDrawnKeepsItsPlaceAndTheOthersTheirs() {
        val roster = runBlocking { container.rosterAssets.roster() }
        val fin = Fin(a = .3, b = .5, h = listOf(.1, .1), c = listOf(Tone.red))
        val broken = roster.byId(BASS)!!.copy(sprite = SpriteSpec(SpriteForm.seabass, fins = listOf(fin)))
        val tank = TankRepository(container.database, { Roster(listOf(broken, roster.byId(BREAM)!!)) }, container.workoutWrites)
        runBlocking {
            tank.put(0, container.catchFish(BASS))
            tank.put(1, container.catchFish(BREAM))
        }
        val opened = mutableListOf<String>()
        val vm = TankViewModel(tank)
        compose.setContent { PixelGridProvider { TankScreen(vm, onOpenFish = { opened += it }, onPick = {}) } }
        waitUntil { vm.swimmers.value != null }
        assertEquals("only one can swim", 1, vm.swimmers.value!!.size)
        waitFor(hasText("2 of 4 places"))

        tap(BREAM_IN_TANK)
        tap(BASS_IN_TANK)
        compose.runOnIdle { assertEquals(listOf(BREAM, BASS), opened) }
    }

    @Test
    fun aFavouriteOpensItsPageUnlessItIsBeingChanged() {
        runBlocking { container.tank.put(2, container.catchFish(BASS)) }
        val opened = mutableListOf<String>()
        val picked = mutableListOf<Int>()
        val vm = TankViewModel(container.tank)
        compose.setContent { PixelGridProvider { TankScreen(vm, onOpenFish = { opened += it }, onPick = { picked += it }) } }
        waitFor(hasContentDescription(BASS_IN_TANK))

        tap(BASS_IN_TANK)
        compose.runOnIdle {
            assertEquals(listOf(BASS), opened)
            assertEquals(emptyList<Int>(), picked)
        }
        button("Change favourites").performScrollTo().performClick()
        waitFor(hasText("tap one to change"))
        tap(BASS_IN_TANK)
        compose.runOnIdle {
            assertEquals(listOf(BASS), opened)
            assertEquals(listOf(2), picked)
        }
    }
}
