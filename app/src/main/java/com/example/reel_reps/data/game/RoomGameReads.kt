package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.GameCastEntity
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class RoomGameReads(
    private val db: AppDatabase,
    private val roster: suspend () -> Roster,
    private val clock: () -> Long,
    private val zone: () -> ZoneId,
) : GameReads {
    override val overview: Flow<GameOverview> = flowOf(
        GameOverview(
            waters = Water.entries.map {
                WaterOverview(it, skill = 1, progress = 0f, weeksKeptUp = 0, caught = 0, total = 0, open = it != Water.HIDDEN)
            },
            caughtSpecies = 0,
            totalSpecies = 0,
            bait = 0,
            creel = emptyList(),
            dailyCatches = GameConfig.Default.dailyCatches,
            stepsToday = null,
            stepsToNextBait = GameConfig.Default.stepsPerBait,
        ),
    )

    override fun journal(water: Water): Flow<List<JournalSlot>> = flowOf(emptyList())

    override fun fish(speciesId: String): Flow<FishDetail?> = flowOf(null)

    override val unseen: Flow<List<RevealedFish>> = flowOf(emptyList())

    override fun castsOf(workoutId: Long): Flow<List<GameCastEntity>> = flowOf(emptyList())

    override fun catchesOf(workoutId: Long): Flow<List<RevealedFish>> = flowOf(emptyList())
}
