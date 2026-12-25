package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.RosterJson
import com.example.reel_reps.core.sprite.Fin
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Tone
import java.io.File
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailTest {
    private val roster = Roster(
        Water.entries.flatMap { RosterJson.decode(File("src/main/assets/roster/${it.name.lowercase()}.json").readText()) },
    )

    @Test
    fun everyGroupShowsTheFirstAnimalOfItsWater() {
        val names = MuscleGroup.entries.associateWith { thumbnailSpecies(it, roster)?.name }
        assertEquals(
            mapOf(
                MuscleGroup.LEGS to "Common carp",
                MuscleGroup.BACK to "European perch",
                MuscleGroup.CHEST to "European seabass",
                MuscleGroup.SHOULDERS to "Clown anemonefish",
                MuscleGroup.ARMS to "Brown trout",
                MuscleGroup.CORE to "Flathead grey mullet",
            ),
            names,
        )
    }

    @Test
    fun everyAnimalFitsTheBox() {
        val art = runBlocking { thumbnailArt(roster) }
        assertEquals(MuscleGroup.entries.toSet(), art.keys)
        for ((group, pixels) in art) assertTrue("$group: ${pixels.width} × ${pixels.height}", pixels.width in 10..20 && pixels.height <= 14)
    }

    @Test
    fun anAnimalThatCannotBeDrawnLeavesOnlyItsOwnBoxEmpty() {
        val fin = Fin(a = .3, b = .5, h = listOf(.1, .1), c = listOf(Tone.red))
        val broken = Roster(
            roster.species.map {
                if (it.water == Water.COAST && it.no == 1) it.copy(sprite = SpriteSpec(SpriteForm.seabass, fins = listOf(fin))) else it
            },
        )
        val warnings = mutableListOf<String>()
        val art = runBlocking { thumbnailArt(broken) { message, _ -> warnings += message } }
        assertEquals(MuscleGroup.entries.toSet() - MuscleGroup.CHEST, art.keys)
        assertEquals(1, warnings.size)
    }

    @Test
    fun withoutAnimalsThereIsNothingToShow() {
        assertEquals(emptyMap<Any, Any>(), runBlocking { drawnThumbnails { Roster(emptyList()) }.single() })
    }

    @Test
    fun theRestBarEndsOnTheArtGrid() {
        assertEquals(444, filledPx(576, 445.0 / 576, artPx = 4))
        assertEquals(0, filledPx(576, 0.0, artPx = 4))
        assertEquals(576, filledPx(576, 1.0, artPx = 4))
        for (percent in 0..100) assertEquals(0, filledPx(720, percent / 100.0, artPx = 5) % 5)
    }
}
