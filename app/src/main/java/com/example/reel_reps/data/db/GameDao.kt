package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind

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

    /** The waiting casts whose set is no longer a done normal set. Those of a finished workout are left as they are. */
    @Query(
        """
        UPDATE game_cast SET state = 'WITHDRAWN'
        WHERE state = 'WAITING' AND source = 'SET'
            AND NOT EXISTS (
                SELECT 1 FROM set_entry s
                WHERE s.id = game_cast.setId AND s.doneAtMs IS NOT NULL AND s.type = 'NORMAL'
            )
            AND NOT EXISTS (SELECT 1 FROM workout w WHERE w.id = game_cast.workoutId AND w.status = 'FINISHED')
        """,
    )
    suspend fun withdrawUndone()

    /** The withdrawn casts whose set is a done normal set of the workout in progress again. */
    @Query(
        """
        UPDATE game_cast SET state = 'WAITING'
        WHERE state = 'WITHDRAWN' AND source = 'SET'
            AND EXISTS (
                SELECT 1 FROM set_entry s
                JOIN workout_exercise we ON we.id = s.workoutExerciseId
                JOIN workout w ON w.id = we.workoutId
                WHERE s.id = game_cast.setId AND s.doneAtMs IS NOT NULL AND s.type = 'NORMAL'
                    AND w.status = 'IN_PROGRESS'
            )
        """,
    )
    suspend fun bringBackRedone()

    /** The done normal sets of the workout in progress without a cast, in the order they were ticked. */
    @Query(
        """
        SELECT s.id AS setId, s.doneAtMs, we.workoutId, w.startedAtMs, we.exerciseId, e.grp, e.kind,
            s.weightKg, s.reps, s.durationSec,
            (SELECT COUNT(*) FROM set_entry n
                WHERE n.workoutExerciseId = s.workoutExerciseId AND n.type = 'NORMAL'
                    AND (n.position < s.position OR (n.position = s.position AND n.id <= s.id))) AS setNumber
        FROM set_entry s
        JOIN workout_exercise we ON we.id = s.workoutExerciseId
        JOIN workout w ON w.id = we.workoutId
        JOIN exercise e ON e.id = we.exerciseId
        WHERE w.status = 'IN_PROGRESS' AND s.type = 'NORMAL' AND s.doneAtMs IS NOT NULL
            AND NOT EXISTS (SELECT 1 FROM game_cast c WHERE c.setId = s.id)
        ORDER BY s.doneAtMs, we.position, we.id, s.position, s.id
        """,
    )
    suspend fun setsToRoll(): List<SetToRoll>

    /** Of the workout in progress, warm-ups included. */
    @Query(
        """
        SELECT s.id FROM set_entry s
        JOIN workout_exercise we ON we.id = s.workoutExerciseId
        JOIN workout w ON w.id = we.workoutId
        WHERE w.status = 'IN_PROGRESS' AND s.doneAtMs IS NOT NULL
            AND NOT EXISTS (SELECT 1 FROM game_cast c WHERE c.setId = s.id)
        ORDER BY s.id
        """,
    )
    suspend fun tickedWithoutCast(): List<Long>

    /** The rest of the set's exercise in seconds, null if there is no such set. */
    @Query(
        "SELECT e.restSec FROM set_entry s JOIN workout_exercise we ON we.id = s.workoutExerciseId " +
            "JOIN exercise e ON e.id = we.exerciseId WHERE s.id = :setId",
    )
    suspend fun restSecOf(setId: Long): Int?

    @Query("SELECT EXISTS(SELECT 1 FROM set_entry WHERE id = :setId AND doneAtMs IS NOT NULL)")
    suspend fun isTicked(setId: Long): Boolean

    // What a roll depends on. Withdrawn casts count for the limits, but give no xp and no mark for the week.

    @Query("SELECT COUNT(*) FROM game_cast WHERE workoutId = :workoutId AND exerciseId = :exerciseId AND source = 'SET'")
    suspend fun castsOfExercise(workoutId: Long, exerciseId: String): Int

    /** Without the sets past the casting sets of their exercise, which were never cast. */
    @Query("SELECT COUNT(*) FROM game_cast WHERE epochDay = :epochDay AND source = 'SET' AND result != 'NOT_CAST'")
    suspend fun setCastsOn(epochDay: Long): Int

    @Query("SELECT COUNT(*) FROM game_cast WHERE epochDay = :epochDay AND source = 'SET' AND result = 'FISH'")
    suspend fun setCatchesOn(epochDay: Long): Int

    @Query("SELECT water, SUM(xp) AS xp FROM game_cast WHERE state != 'WITHDRAWN' GROUP BY water")
    suspend fun xpByWater(): List<WaterXp>

    @Query(
        "SELECT water, epochDay, COUNT(*) AS sets FROM game_cast " +
            "WHERE state != 'WITHDRAWN' AND source = 'SET' GROUP BY water, epochDay",
    )
    suspend fun setsByWaterAndDay(): List<WaterDay>

    @Query("SELECT COALESCE(SUM(xp), 0) FROM step_day")
    suspend fun walkingXp(): Int

    @Query("SELECT epochDay FROM step_day WHERE epochDay >= :sinceDay AND steps >= :activeSteps")
    suspend fun activeDays(sinceDay: Long, activeSteps: Int): List<Long>

    @Query(
        "SELECT (SELECT COALESCE(SUM(baitEarned), 0) FROM step_day) - " +
            "(SELECT COUNT(*) FROM game_cast WHERE baited = 1)",
    )
    suspend fun bait(): Int

    @Query(
        "SELECT speciesId, COUNT(*) AS caught, SUM(shiny) AS shinies, SUM(trophy) AS trophies, " +
            "MAX(lengthMm) AS bestMm FROM fish_catch GROUP BY speciesId",
    )
    suspend fun catchesBySpecies(): List<SpeciesCatches>

    /** Null if none was caught yet. */
    @Query("SELECT MAX(lengthMm) FROM fish_catch WHERE speciesId = :speciesId")
    suspend fun bestLength(speciesId: String): Int?

    /** In the order they were landed. */
    @Query("SELECT * FROM fish_catch ORDER BY id")
    suspend fun catches(): List<FishCatchEntity>

    @Query("UPDATE fish_catch SET seen = 1 WHERE id IN (:ids)")
    suspend fun markSeen(ids: List<Long>)

    @Query("SELECT * FROM step_day ORDER BY epochDay")
    suspend fun stepDays(): List<StepDayEntity>
}

/** A done set whose cast is still to be rolled. [setNumber] counts from 1 among the normal sets of its exercise. */
data class SetToRoll(
    val setId: Long,
    val doneAtMs: Long,
    val workoutId: Long,
    val startedAtMs: Long,
    val exerciseId: String,
    val grp: MuscleGroup,
    val kind: SetKind,
    val weightKg: Double?,
    val reps: Int?,
    val durationSec: Int?,
    val setNumber: Int,
)

data class WaterXp(val water: Water, val xp: Int)

data class WaterDay(val water: Water, val epochDay: Long, val sets: Int)

data class SpeciesCatches(val speciesId: String, val caught: Int, val shinies: Int, val trophies: Int, val bestMm: Int)
