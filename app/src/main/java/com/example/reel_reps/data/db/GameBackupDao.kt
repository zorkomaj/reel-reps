package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

/** For writing a backup and putting one back. */
@Dao
interface GameBackupDao {
    @Query("SELECT * FROM game_cast ORDER BY serial")
    suspend fun casts(): List<GameCastEntity>

    @Query("SELECT * FROM fish_catch ORDER BY id")
    suspend fun catches(): List<FishCatchEntity>

    @Query("SELECT * FROM step_day ORDER BY epochDay")
    suspend fun stepDays(): List<StepDayEntity>

    @Query("SELECT * FROM tank_place ORDER BY place")
    suspend fun tank(): List<TankPlaceEntity>

    @Insert
    suspend fun insertCast(cast: GameCastEntity): Long

    @Insert
    suspend fun insertCatch(fish: FishCatchEntity): Long

    @Insert
    suspend fun insertStepDays(days: List<StepDayEntity>)

    @Insert
    suspend fun insertTank(places: List<TankPlaceEntity>)

    /** Their catches and the places of those in the tank go with them. */
    @Query("DELETE FROM game_cast")
    suspend fun deleteCasts()

    @Query("DELETE FROM step_day")
    suspend fun deleteStepDays()
}
