package com.example.reel_reps.ui.today

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.RoutineEntity
import com.example.reel_reps.data.db.RoutineExerciseEntity
import com.example.reel_reps.data.db.RoutineExerciseWithExercise
import com.example.reel_reps.data.db.RoutineWithExercises
import com.example.reel_reps.ui.pixel.Icon
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayUiStateTest {
    private fun routine(id: Long, name: String, vararg groups: MuscleGroup) = RoutineWithExercises(
        RoutineEntity(id, name, position = id.toInt()),
        groups.mapIndexed { index, group ->
            RoutineExerciseWithExercise(
                RoutineExerciseEntity(routineId = id, exerciseId = "$index", position = index, targetSets = 3),
                ExerciseEntity("$index", "Exercise", group, equipment = null, SetKind.WEIGHT_REPS),
            )
        },
    )

    private val push = routine(1, "Push", MuscleGroup.CHEST, MuscleGroup.ARMS, MuscleGroup.SHOULDERS)
    private val legs = routine(2, "Legs", MuscleGroup.LEGS)

    private fun selectedFor(choice: Choice, vararg routines: RoutineWithExercises) =
        todayUiState(routines.toList(), choice, workoutTitle = null).selectedId

    @Test
    fun theFirstRoutineIsSelectedUntilOneIsChosen() {
        assertEquals(1L, selectedFor(Choice.None, push, legs))
        assertEquals(2L, selectedFor(Choice.Routine(2), push, legs))
        assertNull(selectedFor(Choice.Empty, push, legs))
    }

    @Test
    fun aDeletedChoiceFallsBack() {
        assertEquals(1L, selectedFor(Choice.Routine(9), push, legs))
        assertNull(selectedFor(Choice.Routine(9)))
        assertNull(selectedFor(Choice.None))
    }

    @Test
    fun tilesCarryNameCountAndIcon() {
        val back = routine(3, "Pull", MuscleGroup.BACK, MuscleGroup.ARMS)
        val new = routine(4, "New")
        val state = todayUiState(listOf(push, legs, back, new), Choice.None, "Push")
        assertEquals(
            listOf(
                RoutineTile(1, "Push", 3, Icon.push),
                RoutineTile(2, "Legs", 1, Icon.legs),
                RoutineTile(3, "Pull", 2, Icon.pull),
                RoutineTile(4, "New", 0, Icon.bell),
            ),
            state.routines,
        )
        assertEquals("Push", state.workoutTitle)
    }

    @Test
    fun startLabelFollowsTheRoutine() {
        fun label(name: String) = startLabels(RoutineTile(1, name, 1, Icon.push)).first()
        assertEquals("Start Push day", label("Push"))
        assertEquals("Start Leg day", label("Leg day"))
        assertEquals("Start empty workout", startLabels(null).single())
    }

    @Test
    fun dateReadsLikeTheMockups() = assertEquals("Thu 24 Dec", dateText(LocalDate.of(2026, 12, 24)))
}
