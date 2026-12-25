package com.example.reel_reps.ui.reveal

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.RosterJson
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Sprites
import com.example.reel_reps.core.sprite.Tail
import com.example.reel_reps.core.sprite.TailKind
import com.example.reel_reps.core.sprite.Tone
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A width of less than nothing. */
private val undrawable = SpriteSpec(SpriteForm.seabass, tail = Tail(TailKind.fork, len = -9.0, h = .2))

/** The drawings themselves are made on the phone's bitmaps too, so what is tested here is the art behind them. */
class CatchDrawingsTest {
    private val shipped = Water.entries.flatMap {
        RosterJson.decode(File("src/main/assets/roster/${it.name.lowercase()}.json").readText())
    }

    private fun fit(spec: SpriteSpec, width: Int, height: Int, look: SpriteLook) =
        Sprites.fit(spec, width, height, look).let { PixelMap(it.width, it.height, it.argb) }

    /** The boxes and looks of `CatchDrawings.of` and of the haul. */
    @Test
    fun everyAnimalOfTheRosterCanBeRevealed() {
        assertEquals(600, shipped.size)
        val failed = shipped.mapNotNull { species ->
            runCatching {
                val silhouettes = listOf(26, 46, 64, 80).map {
                    fit(species.sprite, it, FishBox.CATCH.h, SpriteLook(silhouette = Tone.white, edge = Tone.ink))
                }
                for (shiny in listOf(false, true)) {
                    val fish = fit(species.sprite, FishBox.CATCH.w, FishBox.CATCH.h, SpriteLook(shiny = shiny))
                    val drawings = CatchDrawings(fish, silhouettes)
                    val steps = List(4) { StageStep.Silhouette(it) } + StageStep.Flash + StageStep.Fish(20.0) + StageStep.Fish(null)
                    for (step in steps) CatchStageArt.paint(step, drawings, shiny, Pal.aqua, Pal.white, 1.3)
                    for (box in listOf(FishBox.FAVOURITE, FishBox.CREEL)) {
                        fit(species.sprite, box.w, box.h, SpriteLook(shiny = shiny))
                    }
                }
            }.exceptionOrNull()?.let { "${species.id}: $it" }
        }
        assertEquals(emptyList<String>(), failed)
    }

    @Test
    fun withoutAPictureTheStageStillHasItsRays() {
        for (step in listOf(StageStep.Silhouette(3), StageStep.Fish(20.0), StageStep.Fish(null))) {
            val stage = CatchStageArt.paint(step, null, true, Pal.aqua, Pal.white, 1.3)
            assertEquals(2, stage.argb.distinct().size)
        }
    }

    /** What the emulator tests rely on. */
    @Test
    fun aBrokenRecipeFails() {
        val failure = runCatching { fit(undrawable, FishBox.CATCH.w, FishBox.CATCH.h, SpriteLook()) }.exceptionOrNull()
        assertTrue("$failure", failure is Exception)
    }
}
