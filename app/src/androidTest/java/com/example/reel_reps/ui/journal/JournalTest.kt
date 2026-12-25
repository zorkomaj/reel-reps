package com.example.reel_reps.ui.journal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.sprite.Fin
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Tone
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.game.RoomGameReads
import com.example.reel_reps.ui.PageTest
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import com.example.reel_reps.ui.shell.FishPage
import com.example.reel_reps.ui.shell.JournalRoute
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private const val BENCH = "bench"

/** The journal and the fish page in the real shell, with the bundled roster and invented catches. */
class JournalTest : PageTest() {
    private val today = LocalDate.now()
    private val roster by lazy { runBlocking { container.rosterAssets.roster() } }

    private fun species(water: Water, no: Int) = roster.of(water).single { it.no == no }

    /** The first ones that are common and measured in total length, whatever the roster has them called. */
    private val common by lazy {
        roster.of(Water.COAST).sortedBy { it.no }.filter { it.rarity == Rarity.COMMON && it.measure == "TL" }
    }

    private fun cast(water: Water, xp: Int = 15, daysAgo: Long = 0, speciesId: String? = null): GameCastEntity = runBlocking {
        val dao = container.database.gameDao()
        val day = today.toEpochDay() - daysAgo
        val cast = GameCastEntity(
            serial = dao.nextSerial(), source = CastSource.SET, water = water, setId = null, workoutId = null,
            exerciseId = BENCH, epochDay = day, atMs = day * DAY_MS, outcome = Outcome.MATCHED, xp = xp,
            state = CastState.LANDED, result = if (speciesId == null) CastResult.NO_BITE else CastResult.FISH,
            baited = false, landedWater = water.takeIf { speciesId != null }, speciesId = speciesId,
            sizeRoll = if (speciesId == null) null else .5, shiny = false,
        )
        cast.copy(id = dao.insertCast(cast))
    }

    private fun catch(
        id: String,
        water: Water,
        mm: Int = 300,
        daysAgo: Long = 0,
        shiny: Boolean = false,
        trophy: Boolean = false,
    ) = runBlocking {
        container.database.exerciseDao().insertOrIgnore(
            listOf(ExerciseEntity(BENCH, "Bench Press", MuscleGroup.CHEST, null, SetKind.WEIGHT_REPS)),
        )
        val cast = cast(water, daysAgo = daysAgo, speciesId = id)
        container.database.gameDao().insertCatch(
            FishCatchEntity(
                castId = cast.id, speciesId = id, water = water, source = cast.source, exerciseId = BENCH,
                lengthMm = mm, shiny = shiny, trophy = trophy, fullRest = false, atMs = cast.atMs,
                epochDay = cast.epochDay, bestBeforeMm = null, seen = true,
            ),
        )
    }

    private fun catch(species: Species, mm: Int = 300, daysAgo: Long = 0, shiny: Boolean = false, trophy: Boolean = false) =
        catch(species.id, species.water, mm, daysAgo, shiny, trophy)

    /** All seven home waters at skill 10, which starts at 5400 xp. */
    private fun openTheHiddenWater() {
        for (water in Water.home - Water.OPEN_SEA) cast(water, xp = 5_400)
        runBlocking {
            container.database.gameDao()
                .putStepDay(StepDayEntity(today.toEpochDay(), 0, counts = true, castsMade = 0, baitEarned = 0, xp = 5_400))
        }
    }

    private fun showJournal() {
        show(null, openAt = Dest.JOURNAL)
        waitForWater("The Coast")
    }

    private fun waitForWater(title: String) = waitFor(isHeading() and hasText(title))

    private fun waterTab(name: String, feeder: String) =
        compose.onNode(isSelectable() and hasText(name) and hasText(feeder))

    private fun tile(description: String) = hasContentDescription(description) and hasClickAction()

    private fun uncaught(no: Int, rarity: String = "Common") = tile("Slot $no, not caught, $rarity")

    private fun assertCount(caught: Int, total: Int) {
        waitFor(hasText("$caught") and hasText(" / $total"))
    }

    private fun assertFact(label: String, value: String) = assertEquals("$label: $value", 1, count(hasText(label) and hasText(value)))

    private fun assertStamp(title: String, detail: String) = assertFact(title, detail)

    private fun day(daysAgo: Long) = today.minusDays(daysAgo).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))

    private fun top(matcher: SemanticsMatcher) = compose.onNode(matcher).fetchSemanticsNode().positionInRoot.y

    /** The colours of a tile between its number and its stamps, and that of its ground. */
    private fun coloursOf(matcher: SemanticsMatcher): Pair<Set<Color>, Color> {
        val pixels = compose.onNode(matcher).captureToImage().toPixelMap()
        val unit = pixels.width / 120f
        val fish = buildSet {
            for (y in (20 * unit).toInt() until (82 * unit).toInt()) {
                for (x in (10 * unit).toInt() until (110 * unit).toInt()) add(pixels[x, y])
            }
        }
        return fish to pixels[(60 * unit).toInt(), (14 * unit).toInt()]
    }

    /** With nothing chosen, the route's own argument is null: this once ended the app. */
    @Test
    fun theBottomBarOpensTheJournalAtTheCoast() {
        show(null)
        waitForSign("Today")
        compose.onNode(isSelectable() and hasText("Journal")).performClick()
        waitForSign("Journal")
        waitForWater("The Coast")
        waterTab("Coast", "Chest").assertIsSelected()
        waitFor(hasText("Chest · skill 1"))
        waitFor(hasText("0 of ${roster.species.size}"))
        assertCount(0, 80)
    }

    @Test
    fun theGridTellsCaughtUncaughtAndShinyApart() {
        val (plain, shiny, both, missing) = common
        catch(plain)
        catch(plain)
        catch(shiny, shiny = true)
        catch(shiny)
        catch(both, shiny = true, trophy = true)
        showJournal()

        assertCount(3, 80)
        waitFor(hasText("3 of ${roster.species.size}"))
        for (tile in listOf(
            tile("${plain.name}, Common"),
            tile("${shiny.name}, Common, shiny stamp"),
            tile("${both.name}, Common, shiny stamp, trophy stamp"),
            uncaught(missing.no),
        )) {
            scrollTo(tile)
            compose.onNode(tile).assertIsDisplayed()
        }
        assertEquals("the name of an animal that was never caught", 0, count(hasText(missing.name, substring = true)))
        assertEquals(0, count(hasContentDescription(missing.name, substring = true)))
    }

    @Test
    fun anUncaughtAnimalIsAFlatShadow() {
        val (caught, missing) = common
        catch(caught)
        showJournal()

        val shadow = uncaught(missing.no)
        scrollTo(shadow)
        waitUntil { coloursOf(shadow).first.size > 1 }
        assertEquals(setOf(Pal.peach, Pal.wood) to Pal.peach, coloursOf(shadow))

        val fish = tile("${caught.name}, Common")
        scrollTo(fish)
        waitUntil { coloursOf(fish).first.size > 2 }
        assertEquals(Pal.white, coloursOf(fish).second)
    }

    @Test
    fun aTabShowsItsWater() {
        val perch = species(Water.LAKE, 1)
        catch(perch)
        showJournal()
        assertCount(0, 80)
        assertAtLeast48dp(waterTab("Lake", "Back"))

        waterTab("Lake", "Back").performClick()
        waitForWater("The Lake")
        waterTab("Lake", "Back").assertIsSelected()
        waterTab("Coast", "Chest").assertIsNotSelected()
        assertCount(1, 80)
        waitFor(hasText("Back · skill 1"))
        waitFor(hasContentDescription(perch.name, substring = true))

        waterTab("Coast", "Chest").performClick()
        waitForWater("The Coast")
        assertCount(0, 80)
        assertEquals(0, count(hasContentDescription(perch.name, substring = true)))
    }

    /** Steps were never read here, so nothing can be caught in the Open sea. Its slots are shown all the same. */
    @Test
    fun aClosedWaterShowsItsSlots() {
        showJournal()
        waterTab("Open sea", "Walking").performClick()
        waitForWater("The Open sea")
        waitFor(hasText("Walking · skill 1"))
        assertCount(0, 80)
        waitFor(hasContentDescription("Slot 1, not caught", substring = true))
    }

    @Test
    fun theHiddenWaterKeepsItsNameUntilItOpens() {
        showJournal()
        waterTab("???", "Hidden").performClick()
        waitForWater("???")
        waitFor(hasText("Nobody has charted this one"))
        assertCount(0, 40)

        val first = species(Water.HIDDEN, 1)
        compose.onNode(hasContentDescription("Slot 1, not caught", substring = true)).performClick()
        waitForSign("Fish page")
        waitFor(hasText("Only its shadow has been seen"))
        assertFact("Water", "???")
        assertFact("Bites on", "skill 10 in all 7 home waters")
        for (secret in listOf(Water.HIDDEN.title, first.name, first.about)) {
            assertEquals(secret, 0, count(hasText(secret, substring = true)))
        }
    }

    @Test
    fun theHiddenWaterHasItsNameOnceItIsOpen() {
        openTheHiddenWater()
        val first = species(Water.HIDDEN, 1)
        catch(first)
        compose.setContent {
            PixelGridProvider {
                PixelOverlayHost { AppShell(container, openPage = { JournalRoute(Water.HIDDEN.name) }) }
            }
        }
        waitForWater("The ${Water.HIDDEN.title}")
        waterTab(Water.HIDDEN.title, "Hidden").assertIsSelected()
        waitFor(hasText("Any cast may land here"))
        assertEquals(0, count(hasText("???")))
        assertCount(1, 40)

        waitFor(hasContentDescription(first.name, substring = true))
        compose.onNode(hasContentDescription(first.name, substring = true)).performClick()
        waitForSign(first.name)
        waitFor(hasText("Invented creature"))
        assertFact("Water", "The ${Water.HIDDEN.title}")
    }

    @Test
    fun aCaughtFishHasAllItsFacts() {
        val fish = common[2]
        catch(fish, mm = 310, daysAgo = 9, shiny = true)
        catch(fish, mm = 352, daysAgo = 6)
        catch(fish, mm = 300, daysAgo = 3, trophy = true)
        catch(fish, mm = 290, daysAgo = 1)
        showJournal()
        val tile = tile("${fish.name}, Common, shiny stamp, trophy stamp")
        scrollTo(tile)
        compose.onNode(tile).performClick()

        waitForSign("Fish page")
        waitForSign(fish.name)
        for (text in listOf("No. ${"%02d".format(fish.no)}", "Common", fish.scientific, fish.about)) waitFor(hasText(text))
        assertStamp("Caught", "× 4")
        assertStamp("Shiny", day(9))
        assertStamp("Trophy", "top 5% size")
        assertFact("Best length", "35 cm")
        assertFact("Caught on", "Bench Press")
        assertFact("Date", day(6))
        assertFact("Water", "The Coast")
        assertEquals(0, count(hasText("not yet")))
    }

    @Test
    fun stampsThatAreNotEarnedSaySo() {
        catch(common[0])
        show(FishPage(common[0].id))
        waitForSign(common[0].name)
        assertStamp("Caught", "× 1")
        assertStamp("Shiny", "not yet")
        assertStamp("Trophy", "not yet")
    }

    @Test
    fun anUncaughtFishShowsOnlyItsShadow() {
        val fish = common[1]
        showJournal()
        scrollTo(uncaught(fish.no))
        compose.onNode(uncaught(fish.no)).performClick()

        waitForSign("Not caught yet")
        waitFor(hasText("Only its shadow has been seen in the Coast"))
        for (stamp in listOf("Caught", "Shiny", "Trophy")) assertStamp(stamp, "not yet")
        assertFact("Water", "The Coast")
        assertFact("Bites on", "any chest set")
        assertFact("Typical length", typicalText(fish))
        for (secret in listOf(fish.name, fish.scientific, fish.about, "Best length")) {
            assertEquals(secret, 0, count(hasText(secret, substring = true)))
        }
    }

    @Test
    fun backFromAFishKeepsTheWaterAndThePlace() {
        val fish = species(Water.LAKE, 50)
        catch(fish)
        showJournal()
        waterTab("Lake", "Back").performClick()
        waitForWater("The Lake")
        val tile = hasContentDescription(fish.name, substring = true) and hasClickAction()
        scrollTo(tile)
        val before = top(tile)

        for (back in listOf(::goBack, ::pressBack)) {
            compose.onNode(tile).performClick()
            waitForSign(fish.name)
            back()
            waitForSign("Journal")
            waitFor(tile)
            assertEquals(before, top(tile), .5f)
        }
        // The place is far below the tabs, so the water's name is only seen after scrolling up again.
        assertEquals(0, count(hasText("The Lake")))
        scrollTo(hasText("The Lake"))
        compose.onNode(isHeading() and hasText("The Lake")).assertIsDisplayed()
    }

    /** As after a backup from a version of the app with another roster. */
    @Test
    fun catchesOfUnknownAnimalsAreLeftOut() {
        catch("nobody_knows_it", Water.COAST, shiny = true, trophy = true)
        catch(common[0])
        showJournal()
        assertCount(1, 80)
        waitFor(hasText("1 of ${roster.species.size}"))
        scrollTo(tile("${common[0].name}, Common"))
        // An animal of the roster without a row in the database is an empty slot.
        scrollTo(uncaught(common[1].no))
        assertEquals(0, count(hasContentDescription("nobody_knows_it", substring = true)))
    }

    @Test
    fun anUnknownAnimalHasAPageThatSaysSo() {
        catch("nobody_knows_it", Water.COAST)
        show(FishPage("nobody_knows_it"))
        waitForSign("Fish page")
        waitFor(hasText("The journal does not know this animal"))
        goBack()
        waitForSign("Today")
    }

    /** A roster entry that the generator cannot draw costs its picture, and no screen. */
    @Test
    fun anAnimalThatCannotBeDrawnLeavesItsPlaceEmpty() {
        val fin = Fin(a = .3, b = .5, h = listOf(.1, .1), c = listOf(Tone.red))
        val broken = common[0].copy(sprite = SpriteSpec(SpriteForm.seabass, fins = listOf(fin)))
        val reads = RoomGameReads(
            container.database, { Roster(listOf(broken, common[1])) }, System::currentTimeMillis, ZoneId::systemDefault,
        )
        catch(broken)
        val journal = JournalViewModel(reads, Water.COAST)
        val page = FishPageViewModel(reads, broken.id)
        var open by mutableStateOf(false)
        compose.setContent {
            PixelGridProvider {
                if (open) FishPageScreen(page, AwningStripe.Journal, onBack = {}) else JournalScreen(journal) { open = true }
            }
        }
        val tile = tile("${broken.name}, Common")
        waitFor(tile)
        // Its neighbour is drawn after it, so by then it has failed.
        waitUntil { coloursOf(uncaught(common[1].no)).first.size > 1 }
        assertEquals(setOf(Pal.white), coloursOf(tile).first)

        compose.onNode(tile).performClick()
        waitForSign(broken.name)
        assertStamp("Caught", "× 1")
        compose.waitForIdle()
        compose.onNode(isHeading() and hasText(broken.name)).assertIsDisplayed()
    }
}
