package com.example.reel_reps.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Everything the app knows. A new version needs a real migration: never fall back to a destructive
 * one, which would delete logged sets.
 */
@Database(
    entities = [
        ExerciseEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutExerciseEntity::class,
        SetEntryEntity::class,
        MeasurementEntity::class,
        MetaEntity::class,
        GameCastEntity::class,
        FishCatchEntity::class,
        StepDayEntity::class,
        TankPlaceEntity::class,
    ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun metaDao(): MetaDao
    abstract fun gameDao(): GameDao
    abstract fun gameReadDao(): GameReadDao
    abstract fun tankDao(): TankDao
    abstract fun gameBackupDao(): GameBackupDao
}
