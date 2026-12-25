package com.example.reel_reps.ui.reveal

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.NOW
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.ui.PageTest
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

internal const val KEEP_LIFTING = "Keep lifting"
internal const val TAKE_THEM_IN = "Take them in"
internal const val FROM_THE_SEA = "From the sea"

/** Longer than new buttons are deaf, on the clock of the frames. */
private const val DEAF_MS = 400L

/** The app's roster over the test's own database. */
abstract class RevealTestBase : PageTest() {
    /** Animals of the Coast, each another one. */
    internal val coast: List<Species> by lazy { runBlocking { container.rosterAssets.roster().of(Water.COAST) } }

    /** Whatever the emulator's own setting is, the reveal moves here. */
    protected fun showShell(openAt: Dest = Dest.TODAY) = compose.setContent {
        CompositionLocalProvider(LocalReducedMotion provides false) {
            PixelGridProvider { PixelOverlayHost { AppShell(container, openAt) } }
        }
    }

    /** Stores a fish that has just landed, past the queue of writes. Returns its id. */
    internal fun land(
        speciesId: String,
        source: CastSource = CastSource.SET,
        shiny: Boolean = false,
        trophy: Boolean = false,
        fullRest: Boolean = false,
        bestBeforeMm: Int? = null,
    ): Long = runBlocking {
        val dao = container.database.gameDao()
        val water = if (source == CastSource.SET) Water.COAST else Water.OPEN_SEA
        val castId = dao.insertCast(
            GameCastEntity(
                serial = dao.nextSerial(), source = source, water = water, setId = null, workoutId = null,
                exerciseId = null, epochDay = NOW / DAY_MS, atMs = NOW, outcome = Outcome.MATCHED, xp = 0,
                state = CastState.LANDED, result = CastResult.FISH, baited = false, landedWater = water,
                speciesId = speciesId, sizeRoll = .5, shiny = shiny,
            ),
        )
        dao.insertCatch(
            FishCatchEntity(
                castId = castId, speciesId = speciesId, water = water, source = source, exerciseId = null,
                lengthMm = 310, shiny = shiny, trophy = trophy, fullRest = fullRest, atMs = NOW,
                epochDay = NOW / DAY_MS, bestBeforeMm = bestBeforeMm, seen = false,
            ),
        )
    }

    /** The ids that the database has not marked as seen, oldest first. */
    protected fun unseen(): List<Long> = runBlocking {
        container.database.gameReadDao().observeUnseen().first().map { it.fish.id }
    }

    /** What a screen reader calls the overlay. */
    protected fun reveal(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    protected val anyReveal =
        SemanticsMatcher("is a reveal") { node ->
            val title = node.config.getOrElse(SemanticsProperties.PaneTitle) { "" }
            title == FROM_THE_SEA || listOf("New fish! ", "Shiny! ", "Caught! ").any(title::startsWith)
        }

    /** Waits for the end of the reveal and taps its button once. */
    protected fun close(button: String = KEEP_LIFTING) {
        waitFor(hasText(button) and hasClickAction())
        compose.mainClock.advanceTimeBy(DEAF_MS)
        compose.onNode(hasText(button) and hasClickAction()).performClick()
    }

    protected fun waitUntilNoReveal() {
        waitUntil { count(anyReveal) == 0 }
        // The screen behind is deaf for a moment too.
        compose.mainClock.advanceTimeBy(DEAF_MS)
    }

    /** Gives what must not happen a second of real time to happen in. */
    protected fun letSettle() {
        repeat(10) {
            Thread.sleep(100)
            compose.mainClock.advanceTimeByFrame()
        }
        compose.waitForIdle()
    }
}
