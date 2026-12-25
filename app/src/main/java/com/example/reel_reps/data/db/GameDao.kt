package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.example.reel_reps.core.game.CastState

/** For the one who writes the game, from within a queued write. */
@Dao
interface GameDao {
    @Insert
    suspend fun insertCast(cast: GameCastEntity): Long

    @Insert
    suspend fun insertCatch(fish: FishCatchEntity): Long

    @Upsert
    suspend fun putStepDay(day: StepDayEntity)

    @Query("SELECT COALESCE(MAX(serial) + 1, 1) FROM game_cast")
    suspend fun nextSerial(): Long

    @Query("SELECT * FROM game_cast WHERE setId = :setId")
    suspend fun castOfSet(setId: Long): GameCastEntity?

    @Query("SELECT * FROM game_cast WHERE workoutId = :workoutId ORDER BY serial")
    suspend fun castsOf(workoutId: Long): List<GameCastEntity>

    @Query("SELECT * FROM game_cast WHERE state = :state ORDER BY serial")
    suspend fun castsIn(state: CastState): List<GameCastEntity>

    @Query("SELECT * FROM game_cast ORDER BY serial")
    suspend fun casts(): List<GameCastEntity>

    @Query("UPDATE game_cast SET state = :state WHERE id = :id")
    suspend fun setState(id: Long, state: CastState)

    /** In the order they were landed. */
    @Query("SELECT * FROM fish_catch ORDER BY id")
    suspend fun catches(): List<FishCatchEntity>

    @Query("UPDATE fish_catch SET seen = 1 WHERE id IN (:ids)")
    suspend fun markSeen(ids: List<Long>)

    @Query("SELECT * FROM step_day ORDER BY epochDay")
    suspend fun stepDays(): List<StepDayEntity>
}
