package com.example.reel_reps.ui.tank

import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.data.NOW
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.ui.backroom.shortDateText
import java.time.LocalDate
import kotlinx.coroutines.flow.first

internal const val BASS = "dicentrarchus_labrax"
internal const val BREAM = "sparus_aurata"
internal const val CLOWNFISH = "amphiprion_ocellaris"
internal const val UNKNOWN = "no_such_species"

private const val DAY = 1_000L

/** How the picker ends the line of every catch here. */
internal val CAUGHT_ON: String = shortDateText(LocalDate.ofEpochDay(DAY))

/** A fish whose reveal is over, so that nothing lies over the screen. */
internal suspend fun AppContainer.catchFish(
    speciesId: String,
    lengthMm: Int = 350,
    shiny: Boolean = false,
    trophy: Boolean = false,
    water: Water = Water.COAST,
): Long {
    val game = database.gameDao()
    val castId = game.insertCast(
        GameCastEntity(
            serial = game.nextSerial(), source = CastSource.SET, water = water, setId = null, workoutId = null,
            exerciseId = null, epochDay = DAY, atMs = NOW, outcome = Outcome.MATCHED, xp = 20,
            state = CastState.LANDED, result = CastResult.FISH, baited = false, landedWater = water,
            speciesId = speciesId, sizeRoll = .5, shiny = shiny,
        ),
    )
    return game.insertCatch(
        FishCatchEntity(
            castId = castId, speciesId = speciesId, water = water, source = CastSource.SET, exerciseId = null,
            lengthMm = lengthMm, shiny = shiny, trophy = trophy, fullRest = false, atMs = NOW, epochDay = DAY,
            bestBeforeMm = null, seen = true,
        ),
    )
}

/** What is stored, as place to catch. */
internal suspend fun AppContainer.placed(): List<Pair<Int, Long>> =
    database.tankDao().observe().first().map { it.place to it.catchId }
