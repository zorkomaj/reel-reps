package com.example.reel_reps.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query(
        "SELECT * FROM exercise WHERE archived = 0 AND (:group IS NULL OR grp = :group) " +
            "ORDER BY name COLLATE NOCASE, id",
    )
    fun observeActive(group: MuscleGroup?): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise ORDER BY id")
    suspend fun all(): List<ExerciseEntity>

    /** Without the archived ones. First those with a ticked set, latest first, then the rest by name. */
    @Query(
        """
        SELECT e.id, e.name, e.grp, e.kind, MAX(s.doneAtMs) AS lastDoneAtMs
        FROM exercise e
        LEFT JOIN workout_exercise we ON we.exerciseId = e.id
        LEFT JOIN set_entry s ON s.workoutExerciseId = we.id
        WHERE e.archived = 0
        GROUP BY e.id
        ORDER BY lastDoneAtMs DESC, e.name COLLATE NOCASE, e.id
        """,
    )
    fun observeByLastUse(): Flow<List<ExerciseChoice>>

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun get(id: String): ExerciseEntity?

    /** Returns -1 for each row that was already there and is left as it was. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(exercises: List<ExerciseEntity>): List<Long>

    @Query(
        "UPDATE exercise SET name = :name, grp = :group, equipment = :equipment, kind = :kind, " +
            "instructions = :instructions WHERE id = :id AND isCustom = 0",
    )
    suspend fun updateLibraryFields(
        id: String,
        name: String,
        group: MuscleGroup,
        equipment: String?,
        kind: SetKind,
        instructions: List<String>,
    )

    @Query("UPDATE exercise SET restSec = :restSec, settingsNote = :note WHERE id = :id")
    suspend fun setSettings(id: String, restSec: Int, note: String)

    @Query("UPDATE exercise SET settingsNote = :note WHERE id = :id")
    suspend fun setSettingsNote(id: String, note: String)

    @Query("UPDATE exercise SET restSec = :seconds WHERE id = :id")
    suspend fun setRestSec(id: String, seconds: Int)

    @Query("UPDATE exercise SET settingsNote = :note, restSec = :restSec, archived = :archived WHERE id = :id")
    suspend fun setSettings(id: String, note: String, restSec: Int, archived: Boolean)

    @Query("UPDATE exercise SET settingsNote = '', restSec = $DEFAULT_REST_SEC, archived = 0")
    suspend fun resetSettings()

    @Query("DELETE FROM exercise WHERE isCustom = 1")
    suspend fun deleteCustom()
}

@Dao
interface RoutineDao {
    @Transaction
    @Query("SELECT * FROM routine ORDER BY position, id")
    fun observeAll(): Flow<List<RoutineWithExercises>>

    @Query("SELECT * FROM routine ORDER BY position, id")
    suspend fun all(): List<RoutineEntity>

    @Query("SELECT name FROM routine")
    suspend fun names(): List<String>

    @Query("SELECT * FROM routine WHERE id = :id")
    suspend fun get(id: Long): RoutineEntity?

    @Query("SELECT * FROM routine_exercise WHERE routineId = :routineId ORDER BY position, id")
    suspend fun exercises(routineId: Long): List<RoutineExerciseEntity>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM routine")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(routine: RoutineEntity): Long

    @Insert
    suspend fun insertExercises(exercises: List<RoutineExerciseEntity>)

    @Query("UPDATE routine SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE routine SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Query("DELETE FROM routine WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM routine")
    suspend fun deleteAll()

    @Query("DELETE FROM routine_exercise WHERE routineId = :routineId")
    suspend fun deleteExercises(routineId: Long)
}

@Dao
interface WorkoutDao {
    @Transaction
    @Query("SELECT * FROM workout WHERE status = 'IN_PROGRESS' ORDER BY id LIMIT 1")
    fun observeInProgress(): Flow<WorkoutWithExercises?>

    @Query(
        """
        SELECT w.id, w.title, w.startedAtMs, w.endedAtMs, w.source,
            COALESCE(SUM(CASE WHEN s.doneAtMs IS NOT NULL AND s.type = 'NORMAL' AND e.kind = 'WEIGHT_REPS'
                THEN s.weightKg * s.reps END), 0.0) AS volumeKg,
            COUNT(CASE WHEN s.type = 'NORMAL' THEN s.doneAtMs END) AS doneSets,
            COUNT(DISTINCT we.id) AS exerciseCount
        FROM workout w
        LEFT JOIN workout_exercise we ON we.workoutId = w.id
        LEFT JOIN exercise e ON e.id = we.exerciseId
        LEFT JOIN set_entry s ON s.workoutExerciseId = we.id
        WHERE w.status = 'FINISHED'
        GROUP BY w.id
        ORDER BY w.startedAtMs DESC, w.id DESC
        """,
    )
    fun observeFinished(): Flow<List<WorkoutSummary>>

    @Transaction
    @Query("SELECT * FROM workout WHERE id = :id")
    suspend fun get(id: Long): WorkoutWithExercises?

    @Transaction
    @Query("SELECT * FROM workout WHERE id = :id")
    fun observe(id: Long): Flow<WorkoutWithExercises?>

    /** Oldest row first. */
    @Transaction
    @Query("SELECT * FROM workout ORDER BY id")
    suspend fun all(): List<WorkoutWithExercises>

    @Query("SELECT title, startedAtMs, endedAtMs, importKey FROM workout ORDER BY startedAtMs, id")
    suspend fun spans(): List<WorkoutSpan>

    @Query("SELECT EXISTS(SELECT 1 FROM workout WHERE status = 'IN_PROGRESS')")
    suspend fun hasInProgress(): Boolean

    @Insert
    suspend fun insert(workout: WorkoutEntity): Long

    @Query("UPDATE workout SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String)

    @Query("UPDATE workout SET status = 'FINISHED', endedAtMs = :endedAtMs WHERE id = :id")
    suspend fun markFinished(id: Long, endedAtMs: Long)

    @Query("DELETE FROM workout WHERE id = :id AND status = 'IN_PROGRESS'")
    suspend fun deleteInProgress(id: Long)

    @Query("DELETE FROM workout WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM workout")
    suspend fun deleteAll()

    @Query("SELECT * FROM workout_exercise WHERE id = :id")
    suspend fun getExercise(id: Long): WorkoutExerciseEntity?

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM workout_exercise WHERE workoutId = :workoutId")
    suspend fun nextExercisePosition(workoutId: Long): Int

    @Insert
    suspend fun insertExercise(exercise: WorkoutExerciseEntity): Long

    @Query("UPDATE workout_exercise SET exerciseId = :exerciseId WHERE id = :id")
    suspend fun setExerciseId(id: Long, exerciseId: String)

    @Query("UPDATE workout_exercise SET note = :note WHERE id = :id")
    suspend fun setExerciseNote(id: Long, note: String)

    @Query("UPDATE workout_exercise SET position = :position WHERE id = :id")
    suspend fun setExercisePosition(id: Long, position: Int)

    @Query(
        "UPDATE workout_exercise SET position = position + 1 " +
            "WHERE workoutId = :workoutId AND position >= :from",
    )
    suspend fun shiftExercises(workoutId: Long, from: Int)

    @Query("DELETE FROM workout_exercise WHERE id = :id")
    suspend fun deleteExercise(id: Long)

    @Query(
        "DELETE FROM workout_exercise WHERE workoutId = :workoutId " +
            "AND NOT EXISTS (SELECT 1 FROM set_entry s WHERE s.workoutExerciseId = workout_exercise.id)",
    )
    suspend fun deleteEmptyExercises(workoutId: Long)

    @Query("SELECT * FROM set_entry WHERE workoutExerciseId = :workoutExerciseId ORDER BY position, id")
    suspend fun sets(workoutExerciseId: Long): List<SetEntryEntity>

    @Query(
        "SELECT COUNT(s.doneAtMs) FROM set_entry s " +
            "JOIN workout_exercise we ON we.id = s.workoutExerciseId WHERE we.workoutId = :workoutId",
    )
    suspend fun doneSetCount(workoutId: Long): Int

    @Insert
    suspend fun insertSets(sets: List<SetEntryEntity>): List<Long>

    @Query(
        "UPDATE set_entry SET weightKg = :weightKg, reps = :reps, durationSec = :durationSec WHERE id = :id",
    )
    suspend fun setValues(id: Long, weightKg: Double?, reps: Int?, durationSec: Int?): Int

    @Query("UPDATE set_entry SET type = :type WHERE id = :id")
    suspend fun setType(id: Long, type: SetType)

    @Query("UPDATE set_entry SET doneAtMs = :doneAtMs WHERE id = :id")
    suspend fun setDone(id: Long, doneAtMs: Long?): Int

    @Query("UPDATE set_entry SET position = :position WHERE id = :id")
    suspend fun setSetPosition(id: Long, position: Int)

    @Query(
        "UPDATE set_entry SET position = position + 1 " +
            "WHERE workoutExerciseId = :workoutExerciseId AND position >= :from",
    )
    suspend fun shiftSets(workoutExerciseId: Long, from: Int)

    @Query("DELETE FROM set_entry WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("DELETE FROM set_entry WHERE workoutExerciseId = :workoutExerciseId AND doneAtMs IS NULL")
    suspend fun deleteUntickedSets(workoutExerciseId: Long)

    @Query(
        "DELETE FROM set_entry WHERE doneAtMs IS NULL AND workoutExerciseId IN " +
            "(SELECT id FROM workout_exercise WHERE workoutId = :workoutId)",
    )
    suspend fun deleteUntickedSetsOfWorkout(workoutId: Long)

    /** Newest workout first, and each workout's sets in logged order. */
    @Query(
        """
        SELECT w.id AS workoutId, w.endedAtMs, s.doneAtMs, s.type, e.kind, s.weightKg, s.reps, s.durationSec
        FROM set_entry s
        JOIN workout_exercise we ON we.id = s.workoutExerciseId
        JOIN workout w ON w.id = we.workoutId
        JOIN exercise e ON e.id = we.exerciseId
        WHERE we.exerciseId = :exerciseId AND w.status = 'FINISHED' AND s.doneAtMs IS NOT NULL
            AND (:excludingWorkoutId IS NULL OR w.id != :excludingWorkoutId)
        ORDER BY w.endedAtMs DESC, w.id DESC, we.position, we.id, s.position, s.id
        """,
    )
    suspend fun doneSets(exerciseId: String, excludingWorkoutId: Long?): List<DoneSetRow>

    @Query(
        """
        SELECT DISTINCT we.exerciseId FROM workout_exercise we
        JOIN workout w ON w.id = we.workoutId
        JOIN set_entry s ON s.workoutExerciseId = we.id
        WHERE w.status = 'FINISHED' AND s.doneAtMs IS NOT NULL
        ORDER BY we.exerciseId
        """,
    )
    suspend fun exercisesWithHistory(): List<String>
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurement WHERE metric = :metric ORDER BY atMs DESC")
    fun observe(metric: String): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurement ORDER BY atMs DESC, metric DESC")
    fun observeAll(): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurement ORDER BY atMs, metric")
    suspend fun all(): List<MeasurementEntity>

    // Not @Upsert, which would look for the existing row by id instead of by time and metric.
    @Query(
        "INSERT INTO measurement (atMs, metric, value) VALUES (:atMs, :metric, :value) " +
            "ON CONFLICT (atMs, metric) DO UPDATE SET value = excluded.value",
    )
    suspend fun upsert(atMs: Long, metric: String, value: Double)

    @Query("DELETE FROM measurement WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM measurement")
    suspend fun deleteAll()
}

@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM meta ORDER BY `key`")
    suspend fun all(): List<MetaEntity>

    @Upsert
    suspend fun put(meta: MetaEntity)

    @Query("DELETE FROM meta WHERE `key` = :key")
    suspend fun delete(key: String)
}
