package com.example.reel_reps.data.db

import androidx.room.TypeConverter
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import kotlinx.serialization.json.Json

/** The stored form of every non-primitive column: enums by name, text lists as a JSON array. */
object Converters {
    @TypeConverter
    fun fromMuscleGroup(value: MuscleGroup): String = value.name

    @TypeConverter
    fun toMuscleGroup(value: String): MuscleGroup = MuscleGroup.valueOf(value)

    @TypeConverter
    fun fromSetKind(value: SetKind): String = value.name

    @TypeConverter
    fun toSetKind(value: String): SetKind = SetKind.valueOf(value)

    @TypeConverter
    fun fromSetType(value: SetType): String = value.name

    @TypeConverter
    fun toSetType(value: String): SetType = SetType.valueOf(value)

    @TypeConverter
    fun fromWorkoutStatus(value: WorkoutStatus): String = value.name

    @TypeConverter
    fun toWorkoutStatus(value: String): WorkoutStatus = WorkoutStatus.valueOf(value)

    @TypeConverter
    fun fromWorkoutSource(value: WorkoutSource): String = value.name

    @TypeConverter
    fun toWorkoutSource(value: String): WorkoutSource = WorkoutSource.valueOf(value)

    @TypeConverter
    fun fromTextList(value: List<String>): String = Json.encodeToString(value)

    @TypeConverter
    fun toTextList(value: String): List<String> = Json.decodeFromString(value)
}
