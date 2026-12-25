package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TankDao {
    @Query("SELECT * FROM tank_place ORDER BY place")
    fun observe(): Flow<List<TankPlaceEntity>>

    /** Newest first. */
    @Query("SELECT * FROM fish_catch WHERE id NOT IN (SELECT catchId FROM tank_place) ORDER BY id DESC")
    fun observeCandidates(): Flow<List<FishCatchEntity>>

    /** Takes the fish out of the place it was in, and out of the tank the one that was in this place. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(place: TankPlaceEntity)

    @Query("DELETE FROM tank_place WHERE place = :place")
    suspend fun remove(place: Int)
}
