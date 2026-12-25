package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species

object Casting {
    fun roll(
        request: CastRequest,
        state: GameState,
        roster: Roster,
        dice: Dice,
        config: GameConfig = GameConfig.Default,
    ): CastRoll = CastRoll(CastResult.NO_BITE)

    fun isOpen(
        rarity: Rarity,
        home: WaterProgress,
        source: CastSource,
        outcome: Outcome,
        config: GameConfig = GameConfig.Default,
    ): Boolean = false

    fun hiddenIsOpen(waters: Map<Water, WaterProgress>, config: GameConfig = GameConfig.Default): Boolean = false

    fun land(
        roll: CastRoll,
        species: Species,
        fullRest: Boolean,
        config: GameConfig = GameConfig.Default,
    ): Landed = Landed(species.typicalMm, trophy = false)
}
