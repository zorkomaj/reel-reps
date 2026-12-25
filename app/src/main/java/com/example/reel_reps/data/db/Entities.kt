package com.example.reel_reps.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType

enum class WorkoutStatus { IN_PROGRESS, FINISHED }

enum class WorkoutSource { APP, HEVY }

const val DEFAULT_REST_SEC = 180

/** Exercises are archived, never deleted, because past workouts point at them. */
@Entity(tableName = "exercise")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val grp: MuscleGroup,
    val equipment: String?,
    val kind: SetKind,
    val instructions: List<String> = emptyList(),
    val isCustom: Boolean = false,
    val settingsNote: String = "",
    /** 0 turns the rest timer off for this exercise. */
    @ColumnInfo(defaultValue = "$DEFAULT_REST_SEC") val restSec: Int = DEFAULT_REST_SEC,
    val archived: Boolean = false,
)

@Entity(tableName = "routine")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val position: Int,
)

@Entity(
    tableName = "routine_exercise",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(entity = ExerciseEntity::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("routineId"), Index("exerciseId")],
)
data class RoutineExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: String,
    val position: Int,
    val targetSets: Int,
)

@Entity(
    tableName = "workout",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("routineId"), Index("importKey", unique = true)],
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val note: String = "",
    val status: WorkoutStatus = WorkoutStatus.IN_PROGRESS,
    val routineId: Long? = null,
    val source: WorkoutSource = WorkoutSource.APP,
    /** Identifies an imported workout, so that importing it again adds nothing. */
    val importKey: String? = null,
)

@Entity(
    tableName = "workout_exercise",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(entity = ExerciseEntity::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class WorkoutExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: String,
    val position: Int,
    val note: String = "",
)

@Entity(
    tableName = "set_entry",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutExerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutExerciseId")],
)
data class SetEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutExerciseId: Long,
    val position: Int,
    val type: SetType = SetType.NORMAL,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    /** When the set was ticked. Null means not done. */
    val doneAtMs: Long? = null,
)

@Entity(tableName = "measurement", indices = [Index("atMs", "metric", unique = true)])
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMs: Long,
    val metric: String,
    val value: Double,
)

@Entity(tableName = "meta")
data class MetaEntity(@PrimaryKey val key: String, val value: String)

/**
 * A workout with its exercises and their sets. Room loads related rows in no promised order; the
 * repositories hand this out sorted by position.
 */
data class WorkoutWithExercises(
    @Embedded val workout: WorkoutEntity,
    @Relation(entity = WorkoutExerciseEntity::class, parentColumn = "id", entityColumn = "workoutId")
    val exercises: List<WorkoutExerciseWithSets>,
)

data class WorkoutExerciseWithSets(
    @Embedded val entry: WorkoutExerciseEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: ExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId") val sets: List<SetEntryEntity>,
)

/** A routine with its exercises, sorted by the repositories like [WorkoutWithExercises]. */
data class RoutineWithExercises(
    @Embedded val routine: RoutineEntity,
    @Relation(entity = RoutineExerciseEntity::class, parentColumn = "id", entityColumn = "routineId")
    val exercises: List<RoutineExerciseWithExercise>,
)

data class RoutineExerciseWithExercise(
    @Embedded val entry: RoutineExerciseEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: ExerciseEntity,
)

/**
 * One finished workout in the history list. Warm-ups count in neither [doneSets] nor [volumeKg],
 * which covers weight × reps exercises only.
 */
data class WorkoutSummary(
    val id: Long,
    val title: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val volumeKg: Double,
    val doneSets: Int,
    val exerciseCount: Int,
    val source: String,
)

/** When a workout took place, to recognise it in an import. */
data class WorkoutSpan(val title: String, val startedAtMs: Long, val endedAtMs: Long?, val importKey: String?)

/** One done set of a finished workout. */
data class DoneSetRow(
    val workoutId: Long,
    val endedAtMs: Long,
    val doneAtMs: Long,
    val type: SetType,
    val kind: SetKind,
    val weightKg: Double?,
    val reps: Int?,
    val durationSec: Int?,
)

/** One exercise in the list to choose from. [lastDoneAtMs] is null if no set of it was ever ticked. */
data class ExerciseChoice(
    val id: String,
    val name: String,
    val grp: MuscleGroup,
    val kind: SetKind,
    val lastDoneAtMs: Long?,
)
