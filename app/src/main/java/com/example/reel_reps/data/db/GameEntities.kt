package com.example.reel_reps.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.logging.Outcome

/** One row per ticked normal set and per cast from steps. Never deleted, except by a restore. */
@Entity(
    tableName = "game_cast",
    foreignKeys = [
        ForeignKey(
            entity = SetEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["setId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("setId", unique = true),
        Index("workoutId"),
        Index("serial", unique = true),
        Index("epochDay"),
        Index("state"),
    ],
)
data class GameCastEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 1, 2, 3 …: the dice of this cast. */
    val serial: Long,
    val source: CastSource,
    /** The home water. */
    val water: Water,
    val setId: Long?,
    val workoutId: Long?,
    val exerciseId: String?,
    /** The local day of the tick, or the walking day. */
    val epochDay: Long,
    val atMs: Long,
    val outcome: Outcome,
    /** 0 for steps, whose xp is in `step_day`. */
    val xp: Int,
    val state: CastState,
    val result: CastResult,
    val baited: Boolean,
    val landedWater: Water?,
    val speciesId: String?,
    val sizeRoll: Double?,
    val shiny: Boolean,
)

/** One individual fish. Created when its cast lands; never changed afterwards except [seen]. */
@Entity(
    tableName = "fish_catch",
    foreignKeys = [
        ForeignKey(
            entity = GameCastEntity::class,
            parentColumns = ["id"],
            childColumns = ["castId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("castId", unique = true), Index("speciesId"), Index("epochDay"), Index("seen")],
)
data class FishCatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val castId: Long,
    /** The roster's id. One that the roster does not know is skipped by every screen, not deleted. */
    val speciesId: String,
    /** The water it was landed in. */
    val water: Water,
    val source: CastSource,
    val exerciseId: String?,
    val lengthMm: Int,
    val shiny: Boolean,
    val trophy: Boolean,
    val fullRest: Boolean,
    val atMs: Long,
    val epochDay: Long,
    /** Null: the first of its species. */
    val bestBeforeMm: Int?,
    /** Its reveal was closed. */
    val seen: Boolean,
)

@Entity(tableName = "step_day")
data class StepDayEntity(
    @PrimaryKey val epochDay: Long,
    val steps: Int,
    val counts: Boolean,
    val castsMade: Int,
    val baitEarned: Int,
    val xp: Int,
)

/** A favourite in the aquarium. Places count from 0. */
@Entity(
    tableName = "tank_place",
    foreignKeys = [
        ForeignKey(
            entity = FishCatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["catchId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("catchId", unique = true)],
)
data class TankPlaceEntity(@PrimaryKey val place: Int, val catchId: Long)

/** The keys of the game in `meta`. */
object GameMeta {
    /** A random Long, written with the first cast. */
    const val SEED = "game_seed"

    /** The epoch day of the first reading of steps. */
    const val STEPS_SINCE = "steps_since"

    /** Row ids of sets, see `OldTicks`. Of this database only, so it is not in a backup. */
    const val OLD_TICKS = "old_ticks"
}
