package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import com.example.reel_reps.core.game.Water
import kotlinx.coroutines.flow.Flow

/**
 * For the screens. A flow runs again when one of its tables is written to, whether or not that changes
 * its answer. None of them reads `set_entry`, which is written to while a set is being typed in.
 */
@Dao
interface GameReadDao {
    /** What the sets of each day brought each water. */
    @Query(
        "SELECT water, epochDay, COUNT(*) AS sets, SUM(xp) AS xp FROM game_cast " +
            "WHERE source = 'SET' AND state != 'WITHDRAWN' GROUP BY water, epochDay ORDER BY epochDay, water",
    )
    fun observeTraining(): Flow<List<TrainingDay>>

    /** Withdrawn casts included: their bait stays spent. */
    @Query("SELECT COUNT(*) FROM game_cast WHERE baited = 1")
    fun observeBaitSpent(): Flow<Int>

    @Query("SELECT * FROM step_day ORDER BY epochDay")
    fun observeStepDays(): Flow<List<StepDayEntity>>

    @Query("SELECT value FROM meta WHERE `key` = '${GameMeta.STEPS_SINCE}'")
    fun observeStepsSince(): Flow<String?>

    /** One row for each species ever caught. */
    @Query(
        "SELECT speciesId, MAX(shiny) AS shiny, MAX(trophy) AS trophy FROM fish_catch " +
            "GROUP BY speciesId ORDER BY speciesId",
    )
    fun observeStamps(): Flow<List<SpeciesStamps>>

    /** From the sets of that day, in the order they were landed. The daily cap counts by the same day. */
    @Query(
        "SELECT f.speciesId, f.shiny FROM fish_catch f JOIN game_cast c ON c.id = f.castId " +
            "WHERE c.source = 'SET' AND c.epochDay = :epochDay ORDER BY f.id",
    )
    fun observeCreel(epochDay: Long): Flow<List<CreelRow>>

    /** In the order they were landed, like the two below. */
    @Query(
        "SELECT f.*, e.name AS exerciseName FROM fish_catch f LEFT JOIN exercise e ON e.id = f.exerciseId " +
            "WHERE f.speciesId = :speciesId ORDER BY f.id",
    )
    fun observeCatchesOfSpecies(speciesId: String): Flow<List<CaughtFish>>

    @Query(
        "SELECT f.*, e.name AS exerciseName FROM fish_catch f LEFT JOIN exercise e ON e.id = f.exerciseId " +
            "WHERE f.seen = 0 ORDER BY f.id",
    )
    fun observeUnseen(): Flow<List<CaughtFish>>

    @Query(
        "SELECT f.*, e.name AS exerciseName FROM fish_catch f JOIN game_cast c ON c.id = f.castId " +
            "LEFT JOIN exercise e ON e.id = f.exerciseId WHERE c.workoutId = :workoutId ORDER BY f.id",
    )
    fun observeCatchesOfWorkout(workoutId: Long): Flow<List<CaughtFish>>

    @Query("SELECT * FROM game_cast WHERE workoutId = :workoutId ORDER BY serial")
    fun observeCastsOf(workoutId: Long): Flow<List<GameCastEntity>>
}

data class TrainingDay(val water: Water, val epochDay: Long, val sets: Int, val xp: Int)

data class SpeciesStamps(val speciesId: String, val shiny: Boolean, val trophy: Boolean)

data class CreelRow(val speciesId: String, val shiny: Boolean)

/** [exerciseName] is null for a catch from steps. */
data class CaughtFish(@Embedded val fish: FishCatchEntity, val exerciseName: String?)
