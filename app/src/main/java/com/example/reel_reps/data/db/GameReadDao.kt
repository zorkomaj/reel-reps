package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** For the screens. */
@Dao
interface GameReadDao {
    @Query("SELECT * FROM game_cast ORDER BY serial")
    fun observeCasts(): Flow<List<GameCastEntity>>

    @Query("SELECT * FROM game_cast WHERE workoutId = :workoutId ORDER BY serial")
    fun observeCastsOf(workoutId: Long): Flow<List<GameCastEntity>>

    /** In the order they were landed. */
    @Query("SELECT * FROM fish_catch ORDER BY id")
    fun observeCatches(): Flow<List<FishCatchEntity>>

    @Query("SELECT * FROM fish_catch WHERE speciesId = :speciesId ORDER BY id")
    fun observeCatchesOfSpecies(speciesId: String): Flow<List<FishCatchEntity>>

    @Query("SELECT * FROM fish_catch WHERE seen = 0 ORDER BY id")
    fun observeUnseen(): Flow<List<FishCatchEntity>>

    @Query(
        "SELECT f.* FROM fish_catch f JOIN game_cast c ON c.id = f.castId WHERE c.workoutId = :workoutId ORDER BY f.id",
    )
    fun observeCatchesOfWorkout(workoutId: Long): Flow<List<FishCatchEntity>>

    @Query("SELECT * FROM step_day ORDER BY epochDay")
    fun observeStepDays(): Flow<List<StepDayEntity>>
}
