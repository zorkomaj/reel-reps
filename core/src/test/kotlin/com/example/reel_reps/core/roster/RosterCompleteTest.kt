package com.example.reel_reps.core.roster

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.sprite.Sprite
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.core.sprite.Sprites
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every animal can be drawn and told apart wherever the app shows it. [RosterTest] checks that all are there. */
class RosterCompleteTest {
    private val files: Map<Water, List<Species>> by lazy {
        Water.entries.associateWith { water ->
            RosterJson.decode(File("../app/src/main/assets/roster/${water.name.lowercase()}.json").readText())
        }
    }

    /** Width and height of every box the app fits an animal into. */
    private val boxes = listOf(22 to 14, 40 to 21, JOURNAL, 80 to 46, 82 to 46)
    private val looks = listOf(SpriteLook(), SpriteLook(shiny = true))

    private fun assertNone(problems: List<String>) = assertEquals("", problems.joinToString("\n"))

    private fun journal(species: Species, look: SpriteLook) =
        Sprites.fit(species.sprite, JOURNAL.first, JOURNAL.second, look).picture()

    private fun Sprite.picture() = Triple(width, height, argb.toList())

    @Test
    fun everySpeciesDrawsAndFitsEveryBox() = assertNone(
        files.values.flatten().flatMap { species ->
            boxes.flatMap { (width, height) ->
                looks.mapNotNull { look ->
                    val sprite = Sprites.fit(species.sprite, width, height, look)
                    "${species.id} in $width x $height is ${sprite.width} x ${sprite.height}".takeIf {
                        sprite.width > width || sprite.height > height || sprite.argb.all { it == 0 }
                    }
                }
            }
        },
    )

    @Test
    fun noTwoOfOneWaterGiveTheSamePicture() = assertNone(
        files.flatMap { (water, species) ->
            looks.flatMap { look ->
                species.groupBy { journal(it, look) }.values.filter { it.size > 1 }
                    .map { same -> "$water, shiny ${look.shiny}: ${same.map { it.id }}" }
            }
        },
    )

    @Test
    fun everyShinyDiffersFromTheNormalLook() = assertNone(
        files.values.flatten().filter { journal(it, looks[0]) == journal(it, looks[1]) }.map { it.id },
    )

    private companion object {
        val JOURNAL = 52 to 31
    }
}
