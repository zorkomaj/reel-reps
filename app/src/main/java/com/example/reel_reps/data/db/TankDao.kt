package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A favourite with the place it has in the tank. */
data class PlacedCatch(val place: Int, @Embedded val fish: FishCatchEntity)

@Dao
interface TankDao {
    @Query("SELECT * FROM tank_place ORDER BY place")
    fun observe(): Flow<List<TankPlaceEntity>>

    @Query("SELECT f.*, t.place AS place FROM tank_place t JOIN fish_catch f ON f.id = t.catchId ORDER BY t.place")
    fun observePlaced(): Flow<List<PlacedCatch>>

    /** Newest first. */
    @Query(
        "SELECT f.*, e.name AS exerciseName FROM fish_catch f LEFT JOIN exercise e ON e.id = f.exerciseId " +
            "WHERE f.id NOT IN (SELECT catchId FROM tank_place) ORDER BY f.id DESC",
    )
    fun observeCandidates(): Flow<List<CaughtFish>>

    /** The id of every species caught so far, once. */
    @Query("SELECT DISTINCT speciesId FROM fish_catch")
    fun observeCaughtSpecies(): Flow<List<String>>

    /** Takes the fish out of the place it was in, and out of the tank the one that was in this place. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(place: TankPlaceEntity)

    @Query("DELETE FROM tank_place WHERE place = :place")
    suspend fun remove(place: Int)
}
