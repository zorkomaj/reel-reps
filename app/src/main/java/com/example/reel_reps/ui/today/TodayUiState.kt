package com.example.reel_reps.ui.today

import androidx.compose.runtime.Immutable
import com.example.reel_reps.data.db.RoutineWithExercises
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.workout.icon

@Immutable
data class RoutineTile(val id: Long, val name: String, val exerciseCount: Int, val icon: Icon)

@Immutable
data class TodayUiState(
    val routines: List<RoutineTile>,
    /** Null for the empty workout. */
    val selectedId: Long?,
    /** Null if no workout is in progress. */
    val workoutTitle: String?,
) {
    val selected: RoutineTile? get() = routines.find { it.id == selectedId }
}

/** What the owner chose last. Nothing yet, or a routine that is gone, means the first routine. */
internal sealed interface Choice {
    data object None : Choice
    data object Empty : Choice
    data class Routine(val id: Long) : Choice
}

internal fun todayUiState(
    routines: List<RoutineWithExercises>,
    choice: Choice,
    workoutTitle: String?,
): TodayUiState {
    val tiles = routines.map { RoutineTile(it.routine.id, it.routine.name, it.exercises.size, iconFor(it)) }
    val selected = when (choice) {
        Choice.Empty -> null
        Choice.None -> tiles.firstOrNull()
        is Choice.Routine -> tiles.find { it.id == choice.id } ?: tiles.firstOrNull()
    }
    return TodayUiState(tiles, selected?.id, workoutTitle)
}

/** The icon that fits the most of its exercises; the first of them decides a tie. */
private fun iconFor(routine: RoutineWithExercises): Icon =
    routine.exercises.groupingBy { it.exercise.grp.icon }.eachCount().maxByOrNull { it.value }?.key ?: Icon.bell

/**
 * What the start button says about [routine], best first: the mockup's `Start Push day`, then shorter
 * ones for a long name. A name that already ends in "day" does not get another.
 */
internal fun startLabels(routine: RoutineTile?): List<String> {
    if (routine == null) return listOf("Start empty workout")
    val short = "Start ${routine.name}"
    val full = if (routine.name.trimEnd().endsWith("day", ignoreCase = true)) short else "$short day"
    return listOf(full, short, "Start this routine").distinct()
}

internal fun exerciseCountText(count: Int): String = if (count == 1) "1 exercise" else "$count exercises"
